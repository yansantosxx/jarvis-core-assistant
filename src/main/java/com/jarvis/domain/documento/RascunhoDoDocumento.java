package com.jarvis.domain.documento;

import com.jarvis.domain.financa.Dinheiro;
import com.jarvis.domain.texto.Textos;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * O orçamento ou a proposta que está sendo montado numa conversa. É o código, e não o modelo pequeno, quem sabe o que já foi
 * respondido e o que ainda falta perguntar: a cada chamada devolve a PRÓXIMA PERGUNTA, em blocos curtos, até tudo estar tratado.
 * Depois de gerar, o rascunho continua guardado por um tempo para "refazer com outra cor ou outro layout".
 */
public class RascunhoDoDocumento {

    public enum Campo {
        CLIENTE("cliente", "o nome do cliente", true, true, true, "cliente"),
        CONTATO("contato", "o contato ou documento do cliente (e-mail, telefone, CNPJ ou CPF; pode pular)", false, true, true,
                "contato", "contato do cliente", "documento", "documento do cliente"),
        TITULO("titulo", "o título: o que está sendo orçado ou proposto, em poucas palavras", true, true, true, "titulo", "assunto", "projeto"),
        APRESENTACAO("apresentacao", "a apresentação: o problema do cliente e a solução, em 2 a 4 frases (se o usuário contar, você redige)", false, false, true,
                "apresentacao", "introducao", "resumo", "contexto"),
        ESCOPO("escopo", "o escopo: o que está incluído, em pontos (pode pular)", false, false, true, "escopo", "inclui", "incluso", "entregaveis"),
        ITENS("itens", "os itens, um por linha: descrição | quantidade | valor unitário", true, true, true,
                "itens", "item", "servicos", "produtos", "mais itens", "novos itens", "acrescentar itens"),
        DESCONTO("desconto", "algum desconto em reais (pode pular)", false, true, true, "desconto"),
        ETAPAS("etapas", "as etapas do cronograma, uma por linha: nome | prazo | o que será feito (pode pular)", false, false, true, "etapas", "cronograma"),
        PRAZO("prazo", "o prazo de entrega", false, true, true, "prazo", "prazo de entrega", "entrega"),
        PAGAMENTO("pagamento", "a forma de pagamento", false, true, true, "pagamento", "forma de pagamento", "condicoes de pagamento"),
        VALIDADE("validade", "por quantos dias o documento vale (se não disser, 15)", false, true, true, "validade", "validade em dias"),
        OBSERVACOES("observacoes", "observações ou avisos, um por linha (pode pular)", false, true, true, "observacoes", "observacao", "obs", "notas"),
        LAYOUT("layout", "o layout", false, true, true, "layout", "modelo"),
        COR("cor", "a cor principal (nome, como verde ou roxo, ou um código como #0E7490; se não disser, azul-petróleo)", false, true, true,
                "cor", "cor principal", "cor do documento"),
        COR_DOS_CAMPOS("corDosCampos", "a cor dos campos, isto é, do cabeçalho das tabelas e do total (se não disser, um tom escuro da cor principal)", false, true, true,
                "cor dos campos", "cor secundaria", "cor da tabela", "cordoscampos");

        private final String chave;
        private final String pergunta;
        private final boolean obrigatorio;
        private final boolean noOrcamento;
        private final boolean naProposta;
        private final List<String> apelidos;

        Campo(String chave, String pergunta, boolean obrigatorio, boolean noOrcamento, boolean naProposta, String... apelidos) {
            this.chave = chave;
            this.pergunta = pergunta;
            this.obrigatorio = obrigatorio;
            this.noOrcamento = noOrcamento;
            this.naProposta = naProposta;
            this.apelidos = List.of(apelidos);
        }

        public String chave() {
            return chave;
        }

        boolean vale(Proposta.Tipo tipo) {
            return tipo == Proposta.Tipo.ORCAMENTO ? noOrcamento : naProposta;
        }
    }

    private static final List<List<Campo>> BLOCOS = List.of(
            List.of(Campo.CLIENTE, Campo.CONTATO, Campo.TITULO),
            List.of(Campo.APRESENTACAO, Campo.ESCOPO),
            List.of(Campo.ITENS, Campo.DESCONTO),
            List.of(Campo.ETAPAS),
            List.of(Campo.PRAZO, Campo.PAGAMENTO, Campo.VALIDADE, Campo.OBSERVACOES),
            List.of(Campo.LAYOUT, Campo.COR, Campo.COR_DOS_CAMPOS));

    private static final Set<String> PULAR = Set.of("pular", "pula", "-", "nao", "nenhum", "nenhuma", "sem", "nada", "n a", "nao tem", "nao precisa", "depois");
    private static final Pattern LINHA_COM_CAMPO = Pattern.compile("^\\s*(?:[-*•]\\s*)?([\\p{L} ]{2,28}?)\\s*[:=]\\s*(.*)$");
    private static final Duration VALIDADE_DO_RASCUNHO = Duration.ofMinutes(25);
    private static final Duration DEPOIS_DE_GERAR = Duration.ofMinutes(10);
    private static final int VALIDADE_PADRAO_EM_DIAS = 15;

    private final Clock relogio;
    private Proposta.Tipo tipo;
    private final Map<Campo, String> valores = new EnumMap<>(Campo.class);
    private final Set<Campo> tratados = EnumSet.noneOf(Campo.class);
    private boolean gerado;
    private Instant ultimaAtividade = Instant.EPOCH;

    public RascunhoDoDocumento(Clock relogio) {
        this.relogio = relogio;
    }

    public synchronized void iniciar(Proposta.Tipo novoTipo) {
        tipo = novoTipo;
        valores.clear();
        tratados.clear();
        gerado = false;
        tocar();
    }

    public synchronized void cancelar() {
        tipo = null;
        valores.clear();
        tratados.clear();
        gerado = false;
        ultimaAtividade = Instant.EPOCH;
    }

    /** Há um documento em andamento (ou recém-gerado, que ainda pode ser refeito com outro visual). */
    public synchronized boolean ativo() {
        return tipo != null && Duration.between(ultimaAtividade, Instant.now(relogio)).compareTo(gerado ? DEPOIS_DE_GERAR : VALIDADE_DO_RASCUNHO) < 0;
    }

    public synchronized boolean foiGerado() {
        return gerado;
    }

    public synchronized Proposta.Tipo tipo() {
        return tipo;
    }

    public synchronized void marcarComoGerado() {
        gerado = true;
        tocar();
    }

    // --- Preenchimento ------------------------------------------------------------------

    /** Lê "campo: valor" (um por linha; o valor pode continuar nas linhas seguintes) e devolve o que entendeu, o que recusou e a próxima pergunta. */
    public synchronized String preencher(String texto) {
        exigirRascunho();
        tocar();
        List<String> aceitos = new ArrayList<>();
        List<String> erros = new ArrayList<>();
        for (Map.Entry<String, StringBuilder> par : separar(texto, erros).entrySet()) {
            Campo campo = campoDe(par.getKey());
            boolean acrescentar = Textos.normalizar(par.getKey()).matches("(mais|novos|acrescentar) itens");
            String valor = par.getValue().toString().strip();
            try {
                if (!campo.vale(tipo)) {
                    aceitos.add(campo.chave + " (não se usa em " + tipo.rotulo().toLowerCase(Locale.ROOT) + ", ignorado)");
                    continue;
                }
                aplicar(campo, valor, acrescentar);
                aceitos.add(campo.chave);
            } catch (IllegalArgumentException e) {
                erros.add(campo.chave + ": " + e.getMessage());
            }
        }
        StringBuilder r = new StringBuilder();
        if (!aceitos.isEmpty()) {
            r.append("Anotado: ").append(String.join(", ", aceitos)).append(".\n");
        }
        if (!erros.isEmpty()) {
            r.append("NÃO ANOTADO (diga ao usuário o que corrigir): ").append(String.join(" | ", erros)).append("\n");
        }
        if (aceitos.isEmpty() && erros.isEmpty()) {
            r.append("Nada foi anotado: escreva cada resposta como \"campo: valor\" (campos: ").append(chavesDisponiveis()).append(").\n");
        }
        return r.append(proximaPergunta()).toString();
    }

    private void aplicar(Campo campo, String valor, boolean acrescentar) {
        if (PULAR.contains(Textos.normalizar(valor)) && !campo.obrigatorio) {
            valores.remove(campo);
            tratados.add(campo);
            return;
        }
        if (valor.isBlank()) {
            throw new IllegalArgumentException("sem valor");
        }
        switch (campo) {
            case ITENS -> {
                String completo = acrescentar && valores.containsKey(Campo.ITENS) ? valores.get(Campo.ITENS) + "\n" + valor : valor;
                LeitorDeCampos.itens(completo);
                valores.put(campo, completo);
            }
            case DESCONTO -> {
                LeitorDeCampos.dinheiroOpcional(valor);
                valores.put(campo, valor);
            }
            case ETAPAS -> {
                LeitorDeCampos.etapas(valor);
                valores.put(campo, valor);
            }
            case VALIDADE -> valores.put(campo, String.valueOf(validade(valor)));
            case LAYOUT -> valores.put(campo, Estilo.Layout.de(valor).name());
            case COR, COR_DOS_CAMPOS -> valores.put(campo, Cores.hex(valor));
            default -> valores.put(campo, valor);
        }
        tratados.add(campo);
    }

    private static int validade(String texto) {
        String numeros = texto.replaceAll("\\D", "");
        if (numeros.isEmpty() || numeros.length() > 3 || Integer.parseInt(numeros) < 1 || Integer.parseInt(numeros) > 365) {
            throw new IllegalArgumentException("a validade precisa ser um número de dias entre 1 e 365");
        }
        return Integer.parseInt(numeros);
    }

    private Map<String, StringBuilder> separar(String texto, List<String> erros) {
        Map<String, StringBuilder> campos = new LinkedHashMap<>();
        StringBuilder atual = null;
        if (texto == null) {
            return campos;
        }
        for (String linha : texto.split("\\R")) {
            Matcher m = LINHA_COM_CAMPO.matcher(linha);
            if (m.matches() && conhecido(m.group(1))) {
                atual = new StringBuilder(m.group(2));
                String chave = m.group(1).strip();
                if (campos.containsKey(chave)) {
                    campos.get(chave).append('\n').append(m.group(2));
                    atual = campos.get(chave);
                } else {
                    campos.put(chave, atual);
                }
            } else if (atual != null && !linha.isBlank()) {
                atual.append('\n').append(linha.strip());
            }
        }
        return campos;
    }

    private static boolean conhecido(String chave) {
        try {
            campoDe(chave);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static Campo campoDe(String chave) {
        String n = Textos.normalizar(chave);
        for (Campo c : Campo.values()) {
            if (Textos.normalizar(c.chave).equals(n) || c.apelidos.stream().anyMatch(a -> Textos.normalizar(a).equals(n))) {
                return c;
            }
        }
        throw new IllegalArgumentException("Campo desconhecido: " + chave);
    }

    private static String chavesDisponiveis() {
        return java.util.Arrays.stream(Campo.values()).map(Campo::chave).collect(java.util.stream.Collectors.joining(", "));
    }

    // --- Perguntas e situação -----------------------------------------------------------

    public synchronized String proximaPergunta() {
        exigirRascunho();
        int numero = 0;
        for (List<Campo> bloco : BLOCOS) {
            List<Campo> aplicaveis = bloco.stream().filter(c -> c.vale(tipo)).toList();
            if (aplicaveis.isEmpty()) {
                continue;
            }
            numero++;
            List<Campo> faltam = aplicaveis.stream().filter(c -> !tratados.contains(c)).toList();
            if (faltam.isEmpty()) {
                continue;
            }
            StringBuilder p = new StringBuilder("PRÓXIMA PERGUNTA (bloco ").append(numero).append(" de ").append(totalDeBlocos())
                    .append("): numa só mensagem curta, pergunte ao usuário ");
            for (int i = 0; i < faltam.size(); i++) {
                p.append(i > 0 ? (i == faltam.size() - 1 ? "; e " : "; ") : "").append(enunciado(faltam.get(i)));
            }
            return p.append(". Quando ele responder, chame preencherDocumento com uma linha \"campo: valor\" para cada resposta (campos: ")
                    .append(faltam.stream().map(Campo::chave).collect(java.util.stream.Collectors.joining(", ")))
                    .append("). Se ele disser que não quer informar algo, use o valor \"pular\".").toString();
        }
        return "PRONTO: todos os campos foram tratados. Resuma ao usuário (cliente, itens, total, layout e cor), pergunte se pode gerar e, se ele disser sim, chame gerarDocumento.";
    }

    private String enunciado(Campo c) {
        if (c == Campo.LAYOUT) {
            StringBuilder p = new StringBuilder("o layout, A, B ou C (");
            for (Estilo.Layout l : Estilo.Layout.values()) {
                p.append(l == Estilo.Layout.A ? "" : "; ").append(Estilo.descricao(tipo, l));
            }
            return p.append(")").toString();
        }
        return c.pergunta;
    }

    private int totalDeBlocos() {
        return (int) BLOCOS.stream().filter(b -> b.stream().anyMatch(c -> c.vale(tipo))).count();
    }

    public synchronized String situacao() {
        exigirRascunho();
        StringBuilder r = new StringBuilder(tipo.rotulo()).append(gerado ? " (já gerado; ainda dá para refazer com outras escolhas)" : " em andamento").append(":\n");
        for (Campo c : Campo.values()) {
            if (!c.vale(tipo)) {
                continue;
            }
            String v = valores.get(c);
            r.append("- ").append(c.chave).append(": ").append(v != null ? resumido(v) : tratados.contains(c) ? "(pulado)" : "(ainda não respondido)").append('\n');
        }
        List<Campo> faltantes = obrigatoriosFaltantes();
        if (!faltantes.isEmpty()) {
            r.append("FALTA OBRIGATÓRIO: ").append(faltantes.stream().map(Campo::chave).collect(java.util.stream.Collectors.joining(", "))).append('\n');
        }
        return r.append(proximaPergunta()).toString();
    }

    private static String resumido(String v) {
        String t = v.replaceAll("\\s*\\R\\s*", " / ");
        return t.length() > 110 ? t.substring(0, 107) + "..." : t;
    }

    private List<Campo> obrigatoriosFaltantes() {
        return java.util.Arrays.stream(Campo.values()).filter(c -> c.obrigatorio && !valores.containsKey(c)).toList();
    }

    // --- Montagem -----------------------------------------------------------------------

    public record Montagem(Proposta proposta, Estilo estilo) {
    }

    public synchronized Montagem montar(String numero, LocalDate hoje, Proposta.Parte emissor) {
        exigirRascunho();
        List<Campo> faltantes = obrigatoriosFaltantes();
        if (!faltantes.isEmpty()) {
            throw new IllegalArgumentException("Ainda falta informar: " + faltantes.stream().map(Campo::chave).collect(java.util.stream.Collectors.joining(", "))
                    + ". " + proximaPergunta());
        }
        int validade = valores.containsKey(Campo.VALIDADE) ? Integer.parseInt(valores.get(Campo.VALIDADE)) : VALIDADE_PADRAO_EM_DIAS;
        Proposta p = new Proposta(tipo, numero, hoje, validade, emissor,
                new Proposta.Parte(valores.get(Campo.CLIENTE), "", valores.getOrDefault(Campo.CONTATO, ""), ""),
                valores.get(Campo.TITULO), valores.getOrDefault(Campo.APRESENTACAO, ""), LeitorDeCampos.lista(valores.get(Campo.ESCOPO)),
                LeitorDeCampos.itens(valores.get(Campo.ITENS)), LeitorDeCampos.dinheiroOpcional(valores.get(Campo.DESCONTO)),
                LeitorDeCampos.etapas(valores.get(Campo.ETAPAS)), valores.getOrDefault(Campo.PRAZO, ""), valores.getOrDefault(Campo.PAGAMENTO, ""),
                LeitorDeCampos.lista(valores.get(Campo.OBSERVACOES)));
        Estilo estilo = new Estilo(valores.containsKey(Campo.LAYOUT) ? Estilo.Layout.de(valores.get(Campo.LAYOUT)) : Estilo.Layout.A,
                valores.get(Campo.COR), valores.get(Campo.COR_DOS_CAMPOS));
        return new Montagem(p, estilo);
    }

    /** Uma frase com o que foi montado, para confirmar com o usuário. */
    public static String apresentar(Proposta p, Estilo e) {
        return p.tipo().rotulo() + " para " + p.cliente().nome() + ", total " + Dinheiro.formatar(p.totalEmCentavos()) + ", layout " + e.layout()
                + ", cor " + e.corPrincipal();
    }

    private void exigirRascunho() {
        if (tipo == null) {
            throw new IllegalArgumentException("Nenhum documento em andamento. Chame iniciarDocumento primeiro.");
        }
    }

    private void tocar() {
        ultimaAtividade = Instant.now(relogio);
    }
}
