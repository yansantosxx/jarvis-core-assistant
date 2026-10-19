package com.jarvis.application.service;

import com.jarvis.domain.avaliacao.BancoDeQuestoes;
import com.jarvis.domain.avaliacao.CasoDeRota;
import com.jarvis.domain.avaliacao.Categoria;
import com.jarvis.domain.avaliacao.Criterio;
import com.jarvis.domain.avaliacao.Questao;
import com.jarvis.domain.avaliacao.Respondedor;
import com.jarvis.domain.avaliacao.Resultado;
import com.jarvis.domain.general.Grupo;
import com.jarvis.domain.general.RoteadorDeIntencao;
import com.jarvis.domain.impedimento.ExplicadorDeFalhas;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Mede o Jarvis com perguntas fixas e correção automática: raciocínio, conhecimento, instruções, honestidade,
 * português e contexto, mais o roteamento de ferramentas. Cada pergunta vai ao modelo sozinha, com as instruções
 * do Jarvis e sem memória de conversa, então o teste não mexe em nada do que você guardou.
 *
 * <p>É uma régua de tarefas, não uma medida de "inteligência" em geral: as perguntas são poucas e fixas, então
 * uma diferença menor que uns 10 pontos entre duas rodadas é ruído.
 */
public class Avaliador {

    private static final Logger log = LoggerFactory.getLogger(Avaliador.class);
    private static final int FALHAS_SEGUIDAS_PARA_PARAR = 3;
    private static final double MARGEM_DE_RUIDO = 10;

    private final Respondedor respondedor;
    private final Supplier<String> instrucoes;
    private final Supplier<String> nomeDoModelo;
    private final HistoricoDeAvaliacoes historico;
    private final Clock relogio;
    private final AtomicBoolean rodando = new AtomicBoolean();

    public Avaliador(Respondedor respondedor, Supplier<String> instrucoes, Supplier<String> nomeDoModelo,
                     HistoricoDeAvaliacoes historico, Clock relogio) {
        this.respondedor = respondedor;
        this.instrucoes = instrucoes;
        this.nomeDoModelo = nomeDoModelo;
        this.historico = historico;
        this.relogio = relogio;
    }

    /** Roda o teste inteiro (de alguns minutos num modelo local) e devolve o relatório em tabelas. */
    public String executarERelatar(Consumer<String> progresso) {
        if (!rodando.compareAndSet(false, true)) {
            return "O teste já está rodando. Espere ele terminar.";
        }
        try {
            String modelo = nomeDoModelo.get();
            List<HistoricoDeAvaliacoes.Linha> anteriores = historico.todas().stream()
                    .filter(l -> l.versao() == BancoDeQuestoes.VERSAO && l.modelo().equals(modelo)).toList();
            Resultado r = executar(progresso);
            if (!r.interrompido()) {
                try {
                    historico.guardar(r);
                } catch (RuntimeException e) {
                    log.warn("Não guardei o resultado do teste: {}", e.getMessage());
                }
            }
            return relatorio(r, anteriores);
        } finally {
            rodando.set(false);
        }
    }

    /**
     * A rodada automática: só roda se a última rodada deste modelo tem mais de {@code intervalo} (ou se nunca rodou).
     * Guarda a nota no histórico e devolve um aviso só quando ela caiu mais que o ruído em relação à rodada anterior
     * da mesma versão do teste; nos outros casos fica em silêncio.
     */
    public Optional<String> rodarSeVenceu(Duration intervalo) {
        String modelo = nomeDoModelo.get();
        List<HistoricoDeAvaliacoes.Linha> todas = historico.todas();
        Optional<Instant> ultima = todas.stream().filter(l -> l.modelo().equals(modelo)).map(l -> instante(l.quando()))
                .filter(i -> i != null).max(Instant::compareTo);
        if (ultima.isPresent() && ultima.get().isAfter(Instant.now(relogio).minus(intervalo))) {
            return Optional.empty();
        }
        if (!rodando.compareAndSet(false, true)) {
            return Optional.empty();
        }
        try {
            List<HistoricoDeAvaliacoes.Linha> anteriores = todas.stream()
                    .filter(l -> l.versao() == BancoDeQuestoes.VERSAO && l.modelo().equals(modelo)).toList();
            log.info("Teste de inteligência automático começando ({})", modelo);
            Resultado r = executar(passo -> { });
            if (r.interrompido()) {
                log.warn("O teste automático parou no meio: {}", ultimoMotivo);
                return Optional.empty();
            }
            historico.guardar(r);
            log.info("Teste automático: nota {} ({} de {})", Math.round(r.nota()), r.acertos(), r.total());
            if (anteriores.isEmpty()) {
                return Optional.empty();
            }
            double anterior = anteriores.get(anteriores.size() - 1).nota();
            if (anterior - r.nota() < MARGEM_DE_RUIDO) {
                return Optional.empty();
            }
            String erros = r.falhas().stream().filter(f -> !f.id().equals("rota")).limit(4).map(Resultado.Falha::id).collect(Collectors.joining(", "));
            return Optional.of("Aviso do teste semanal: a minha nota caiu de " + Math.round(anterior) + " para " + Math.round(r.nota())
                    + " (modelo " + modelo + ")" + (erros.isEmpty() ? "" : ", errei " + erros) + ". Se você mudou algo no Jarvis ou no modelo, "
                    + "foi isso que piorou. Diga \"teste de inteligência\" para ver o relatório completo.");
        } catch (RuntimeException e) {
            log.warn("O teste automático falhou: {}", e.getMessage());
            return Optional.empty();
        } finally {
            rodando.set(false);
        }
    }

    private static Instant instante(String texto) {
        try {
            return Instant.parse(texto);
        } catch (RuntimeException e) {
            return null;
        }
    }

    Resultado executar(Consumer<String> progresso) {
        List<Questao> questoes = BancoDeQuestoes.todas(relogio);
        String sistema = instrucoes.get();
        Map<Categoria, Integer> acertosPorCategoria = new EnumMap<>(Categoria.class);
        for (Categoria c : Categoria.values()) {
            acertosPorCategoria.put(c, 0);
        }
        List<Resultado.Falha> falhas = new ArrayList<>();
        int respondidas = 0;
        int seguidas = 0;
        boolean interrompido = false;
        String motivo = null;
        for (int i = 0; i < questoes.size(); i++) {
            Questao q = questoes.get(i);
            progresso.accept("Teste de inteligência: " + (i + 1) + " de " + questoes.size() + "...");
            String resposta;
            try {
                resposta = respondedor.responder(sistema, q.pergunta());
                seguidas = 0;
            } catch (Exception e) {
                seguidas++;
                log.warn("Questão {} sem resposta: {}", q.id(), e.getMessage());
                falhas.add(new Resultado.Falha(q.id(), q.pergunta(), "(sem resposta: " + e.getClass().getSimpleName() + ")"));
                if (seguidas >= FALHAS_SEGUIDAS_PARA_PARAR) {
                    interrompido = true;
                    motivo = ExplicadorDeFalhas.explicar(e).texto();
                    break;
                }
                continue;
            }
            respondidas++;
            if (q.criterio().aprova(resposta)) {
                acertosPorCategoria.merge(q.categoria(), 1, Integer::sum);
            } else {
                falhas.add(new Resultado.Falha(q.id(), q.pergunta(), Criterio.limpar(resposta)));
            }
        }
        int acertos = acertosPorCategoria.values().stream().mapToInt(Integer::intValue).sum();
        double nota = 0;
        for (Categoria c : Categoria.values()) {
            long naCategoria = questoes.stream().filter(q -> q.categoria() == c).count();
            nota += c.peso() * (acertosPorCategoria.get(c) / (double) naCategoria);
        }
        double[] ic = wilson(acertos, questoes.size());

        int rotasCertas = 0;
        List<CasoDeRota> rotas = BancoDeQuestoes.rotas();
        for (CasoDeRota c : rotas) {
            // um roteador novo por caso: respostas curtas herdam os grupos da mensagem anterior, o que não é o que o caso mede
            Set<Grupo> grupos = new RoteadorDeIntencao(List::of).rotear(c.mensagem());
            if (c.aprova(grupos)) {
                rotasCertas++;
            } else {
                falhas.add(new Resultado.Falha("rota", c.mensagem(), "grupos: " + grupos));
            }
        }
        Resultado r = new Resultado(Instant.now(relogio), nomeDoModelo.get(), BancoDeQuestoes.VERSAO, nota, acertosPorCategoria,
                acertos, questoes.size(), ic[0] * 100, ic[1] * 100, rotasCertas, rotas.size(), interrompido, falhas);
        this.ultimoMotivo = motivo;
        return r;
    }

    private volatile String ultimoMotivo;

    /** Intervalo de confiança de Wilson (95%) para uma proporção. */
    static double[] wilson(int acertos, int total) {
        if (total == 0) {
            return new double[]{0, 0};
        }
        double z = 1.96;
        double p = acertos / (double) total;
        double denominador = 1 + z * z / total;
        double centro = (p + z * z / (2.0 * total)) / denominador;
        double margem = z * Math.sqrt(p * (1 - p) / total + z * z / (4.0 * total * total)) / denominador;
        return new double[]{Math.max(0, centro - margem), Math.min(1, centro + margem)};
    }

    String relatorio(Resultado r, List<HistoricoDeAvaliacoes.Linha> anteriores) {
        StringBuilder t = new StringBuilder();
        t.append("Teste de inteligência do Jarvis (modelo ").append(r.modelo()).append(", ").append(r.total()).append(" questões e ")
                .append(r.rotasTotal()).append(" casos de roteamento):\n");
        if (r.interrompido()) {
            t.append("O teste parou no meio: ").append(ultimoMotivo == null ? "o modelo não respondeu" : ultimoMotivo)
                    .append(" Nada foi guardado no histórico; as notas abaixo são parciais e não valem.\n");
        }
        Double anterior = anteriores.isEmpty() ? null : anteriores.get(anteriores.size() - 1).nota();
        t.append("| Área | Acertos | Nota |\n|---|---|---|\n");
        for (Categoria c : Categoria.values()) {
            int acertos = r.porCategoria().get(c);
            t.append("| ").append(c.rotulo()).append(" | ").append(acertos).append("/8 | ").append(Math.round(acertos / 8.0 * 100)).append(" |\n");
        }
        t.append("| Roteamento (sem modelo) | ").append(r.rotasAcertadas()).append('/').append(r.rotasTotal()).append(" | ")
                .append(r.rotasTotal() == 0 ? 0 : Math.round(r.rotasAcertadas() * 100.0 / r.rotasTotal())).append(" |\n");
        t.append("| NOTA | ").append(Math.round(r.nota())).append("/100 | de ").append(Math.round(r.intervaloBaixo())).append(" a ")
                .append(Math.round(r.intervaloAlto())).append(" |\n");
        if (anterior != null) {
            double dif = r.nota() - anterior;
            t.append("| Rodada anterior | ").append(Math.round(anterior)).append("/100 | ")
                    .append(dif >= 0 ? "+" : "").append(Math.round(dif)).append(" pontos |\n");
        }
        if (!r.falhas().isEmpty()) {
            t.append("\n| Errou | Respondeu |\n|---|---|\n");
            r.falhas().stream().limit(10).forEach(f -> t.append("| ").append(f.id()).append(": ").append(celula(f.pergunta(), 60))
                    .append(" | ").append(celula(f.resposta(), 70)).append(" |\n"));
        }
        t.append('\n').append(veredito(r, anterior)).append('\n');
        t.append("Como ler: a nota é a média ponderada das seis áreas (raciocínio 25, instruções 20, honestidade 20, conhecimento 15, ")
                .append("português 10, contexto 10). São ").append(r.total()).append(" perguntas fixas corrigidas por regra, sem opinião; o intervalo mostra a ")
                .append("incerteza do acerto simples. Perguntas de texto e de conta usam as ferramentas exatas, como no uso real. ")
                .append("Isso mede se o Jarvis resolve este tipo de tarefa, não inteligência em geral. ")
                .append("Para saber se um treino ajudou, rode o teste antes e depois com o mesmo modelo.\n");
        return t.toString();
    }

    private static String veredito(Resultado r, Double anterior) {
        if (r.interrompido()) {
            return "Veredito: sem veredito, o teste não terminou.";
        }
        String nivel = r.nota() >= 80 ? "forte para um assistente pessoal" : r.nota() >= 60 ? "razoável, com falhas claras" : r.nota() >= 40 ? "fraco: erra muita coisa básica" : "muito fraco para uso real";
        StringBuilder v = new StringBuilder("Veredito: ").append(nivel).append('.');
        if (anterior != null) {
            double dif = r.nota() - anterior;
            v.append(Math.abs(dif) < MARGEM_DE_RUIDO ? " Diferença para a rodada anterior dentro do ruído (menos de " + (int) MARGEM_DE_RUIDO + " pontos): não dá para dizer que mudou."
                    : dif > 0 ? " Subiu mais de " + (int) MARGEM_DE_RUIDO + " pontos: a melhora provavelmente é real."
                    : " Caiu mais de " + (int) MARGEM_DE_RUIDO + " pontos: algo piorou de verdade.");
        } else {
            v.append(" É a primeira rodada deste modelo; a comparação começa na próxima.");
        }
        return v.toString();
    }

    private static String celula(String texto, int limite) {
        String t = texto == null ? "" : texto.replace('|', '/').replaceAll("\\s+", " ").strip();
        return t.length() <= limite ? t : t.substring(0, limite - 1).strip() + "…";
    }

}
