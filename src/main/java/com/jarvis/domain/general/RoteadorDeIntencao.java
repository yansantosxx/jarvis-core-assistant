package com.jarvis.domain.general;

import com.jarvis.domain.texto.Textos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Decide, SEM usar o modelo, de quais Tenentes uma mensagem precisa. Quem escolhe é uma pontuação
 * por palavras (exatas e começos de palavra), ids como {@code DEM-001} e os nomes das pessoas que
 * o Jarvis conhece. Sem nenhum sinal, o General recebe zero ferramentas e só conversa; respostas
 * curtas ("sim", "privado") continuam com os grupos da mensagem anterior.
 *
 * <p>Por que existe: o llama3.1:8b acerta bem com poucas ferramentas e erra com muitas. Quem
 * erra aqui erra de forma previsível e testável; o modelo pequeno não precisa escolher entre 24.
 */
public class RoteadorDeIntencao {

    public static final int MAXIMO_DE_GRUPOS = 3;
    private static final int MAXIMO_DE_PALAVRAS_DA_RESPOSTA_CURTA = 6;
    private static final int MAXIMO_DE_RESPOSTAS_CURTAS_SEGUIDAS = 3;
    private static final int TAMANHO_MINIMO_DE_NOME = 3;

    private record Sinais(Map<String, Integer> exatas, Map<String, Integer> comecos) {
    }

    private static final Map<Grupo, Sinais> SINAIS = new EnumMap<>(Grupo.class);

    private static void sinais(Grupo g, Map<String, Integer> exatas, Map<String, Integer> comecos) {
        SINAIS.put(g, new Sinais(exatas, comecos));
    }

    /** Pares palavra, peso, palavra, peso... (Map.of aceita no máximo 10 pares). */
    private static Map<String, Integer> mapa(Object... pares) {
        Map<String, Integer> m = new HashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            m.put((String) pares[i], (Integer) pares[i + 1]);
        }
        return m;
    }

    static {
        sinais(Grupo.AGENDA,
                mapa("agenda", 3, "calendario", 3, "reuniao", 2, "reunioes", 2, "evento", 2, "eventos", 2, "hoje", 1, "amanha", 1, "semana", 1,
                        "horas", 1, "agd", 3),
                mapa("compromiss", 3, "agend", 3, "marc", 1, "desmarc", 2, "remarc", 2));
        sinais(Grupo.DEMANDAS,
                mapa("demandas", 3, "demanda", 3, "tarefa", 1, "tarefas", 1, "backlog", 3, "pendente", 1, "pendentes", 1,
                        "andamento", 1, "dem", 3, "status", 1, "urgentes", 1, "urgente", 1),
                mapa("prioridade", 3, "prioritari", 3, "concluid", 1, "pendenci", 1));
        sinais(Grupo.GITHUB,
                mapa("github", 4, "repo", 3, "repositorio", 4, "repositorios", 4, "git", 2, "commit", 1),
                mapa());
        sinais(Grupo.MEMORIA,
                mapa("memoria", 3, "memorias", 3, "lembra", 2, "lembre", 2, "lembrar", 2, "mem", 3, "prefiro", 2,
                        "guarde", 1, "guarda", 1, "esqueca", 2, "esquecer", 2, "esquece", 2, "moro", 3, "nasci", 3),
                mapa());
        sinais(Grupo.CONHECIMENTO,
                mapa("documento", 3, "documentos", 3, "nota", 2, "notas", 2, "anota", 2, "anote", 2, "anotar", 2,
                        "arquivo", 1, "arquivos", 1, "pdf", 3, "indice", 2, "fonte", 2, "fontes", 2, "procure", 1,
                        "busque", 1, "resumo", 1, "apostila", 2),
                mapa());
        sinais(Grupo.PESSOAS,
                mapa("pessoa", 3, "pessoas", 3, "mae", 2, "pai", 2, "irmao", 2, "irma", 2, "esposa", 2, "marido", 2,
                        "namorado", 2, "namorada", 2, "filho", 2, "filha", 2, "chefe", 2, "colega", 2, "vizinho", 2,
                        "vizinha", 2, "primo", 2, "prima", 2, "tio", 2, "tia", 2, "avo", 2, "amigo", 2, "amiga", 2,
                        "amigos", 2, "familia", 2, "relacionamento", 3, "arquetipo", 4, "arquetipos", 4, "costume", 2,
                        "costumes", 2, "personalidade", 2, "pes", 3, "figurante", 3, "coadjuvante", 3, "personagem", 2,
                        "convivo", 2, "assuntos", 2, "diario", 2, "conversando", 1, "conversamos", 2, "conviver", 2, "noivo", 2, "noiva", 2, "sogra", 2, "sogro", 2, "cunhado", 2, "cunhada", 2),
                mapa());
        sinais(Grupo.LEMBRETES,
                mapa("lembrete", 4, "lembretes", 4, "alarme", 3, "despertador", 3, "avise", 3, "avisa", 3, "avisar", 3,
                        "habito", 3, "habitos", 3, "costumo", 3, "costumamos", 2, "daqui", 2, "minutos", 1, "diariamente", 2,
                        "semanalmente", 2),
                mapa());
        sinais(Grupo.ARQUIVOS,
                mapa("pasta", 3, "pastas", 3, "subpasta", 3, "organize", 3, "organiza", 3, "organizar", 3, "mova", 3, "mover", 3,
                        "move", 2, "renomeie", 3, "renomear", 3, "arquivo", 2, "arquivos", 2, "downloads", 3, "baixados", 2),
                mapa());
        sinais(Grupo.SANDBOX,
                mapa("sandbox", 5, "python", 4, "script", 3, "scripts", 3, "executa", 2, "execute", 3, "executar", 3, "rode", 3,
                        "rodar", 3, "roda", 2, "compila", 2, "compile", 2, "docker", 4, "terminal", 3, "codigo", 2,
                        "programa", 1, "algoritmo", 2, "bash", 3),
                mapa());
        sinais(Grupo.TEXTO,
                mapa("inverta", 4, "inverter", 4, "inverte", 3, "invertido", 4, "invertida", 4, "soletre", 4, "soletrar", 4, "soletra", 4,
                        "palindromo", 4, "palindroma", 4, "letra", 2, "letras", 2, "alfabetica", 3, "alfabetico", 3, "silabas", 1),
                mapa());
        sinais(Grupo.CONTAS,
                mapa("calcule", 4, "calcula", 4, "calcular", 4, "calculo", 3, "soma", 2, "some", 2, "somar", 2,
                        "subtraia", 3, "multiplique", 3, "multiplica", 3, "divida", 3, "dividido", 3, "vezes", 3, "porcentagem", 4, "porcento", 4,
                        "percentual", 4, "juros", 4, "juro", 4, "parcela", 3, "parcelas", 3, "financiamento", 3, "raiz", 3, "elevado", 3,
                        "potencia", 3, "faltam", 3, "falta", 2, "datas", 2, "idade", 2, "rende", 2, "rendimento", 3, "taxa", 2),
                mapa("calcul", 3));
        sinais(Grupo.FINANCAS,
                mapa("financas", 4, "financeiro", 3, "dinheiro", 2, "saldo", 2, "fatura", 2, "salario", 3, "recebi", 2,
                        "paguei", 2, "comprei", 2, "reais", 2, "limite", 1, "mes", 1),
                mapa("gast", 3, "despes", 3, "orcament", 3, "financ", 3));
        sinais(Grupo.DOCUMENTOS,
                mapa("orcamento", 4, "orcamentos", 4, "proposta", 4, "propostas", 4, "pdf", 2, "cotacao", 1, "comercial", 2, "cliente", 1),
                mapa("orcament", 4, "propost", 4));
        sinais(Grupo.ANALISE,
                mapa("aprendendo", 3, "aprendeu", 3, "aprendizado", 4, "aprendizagem", 4, "treinamento", 3, "treinando", 3, "evolucao", 3,
                        "evoluindo", 3, "progresso", 2, "metrica", 3, "metricas", 3, "desempenho", 2, "alcance", 2),
                mapa());
        sinais(Grupo.WEB,
                mapa("google", 4, "internet", 3, "web", 3, "site", 2, "sites", 2, "noticia", 3, "noticias", 3, "wikipedia", 4,
                        "calorias", 3, "caloria", 3, "cotacao", 1, "dolar", 1, "clima", 1, "previsao", 1, "net", 1, "online", 2,
                        "duckduckgo", 4, "bing", 3, "youtube", 2, "receita", 2, "googla", 4, "googlar", 4, "olhada", 1),
                mapa("pesquis", 4, "busque", 3, "procure", 2, "procura", 2, "pesquisa", 4));
        sinais(Grupo.AMBIENTE,
                mapa("escuta", 4, "vozes", 3, "voz", 2, "ciclos", 3, "ciclo", 2, "rotina", 2, "rotinas", 2, "microfone", 1,
                        "ambiente", 1),
                mapa());
    }

    private static final Pattern CONTA_ESCRITA = Pattern.compile("\\d\\s*(?:[-+*/x×÷^]|\\*\\*)\\s*\\(?\\d|\\d\\s*%|raiz\\s*\\(");

    private static final Set<Grupo> NADA = Collections.unmodifiableSet(EnumSet.noneOf(Grupo.class));

    private final Supplier<Collection<String>> nomesDePessoas;
    private final Supplier<Collection<String>> palavrasExternas;
    private Set<Grupo> anteriores = NADA;
    private int respostasCurtasSeguidas;

    /** @param nomesDePessoas nomes das pessoas que o Jarvis conhece (sem o do próprio usuário) */
    public RoteadorDeIntencao(Supplier<Collection<String>> nomesDePessoas) {
        this(nomesDePessoas, List::of);
    }

    /**
     * @param palavrasExternas palavras-gatilho dos servidores MCP configurados pelo usuário (ex.: "email", "gmail");
     *                         sem nenhuma, o grupo EXTERNO nunca é escolhido
     */
    public RoteadorDeIntencao(Supplier<Collection<String>> nomesDePessoas, Supplier<Collection<String>> palavrasExternas) {
        this.nomesDePessoas = nomesDePessoas;
        this.palavrasExternas = palavrasExternas;
    }

    public synchronized Set<Grupo> rotear(String mensagem) {
        String normal = Textos.normalizar(mensagem);
        if (normal.isEmpty()) {
            return NADA;
        }
        List<String> palavras = Arrays.asList(normal.split(" "));
        Map<Grupo, Integer> pontos = pontuar(palavras);
        if (CONTA_ESCRITA.matcher(mensagem).find()) {
            pontos.merge(Grupo.CONTAS, 5, Integer::sum);   // "1250*12", "15% de 230", "2^10": tem conta no texto
        }

        int melhor = pontos.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        if (melhor == 0) {
            return continuarOuNada(palavras);
        }
        respostasCurtasSeguidas = 0;
        int corte = Math.max(1, (melhor + 1) / 2);
        List<Grupo> escolhidos = new ArrayList<>(pontos.entrySet().stream()
                .filter(e -> e.getValue() >= corte)
                .sorted((a, b) -> b.getValue() - a.getValue())
                .map(Map.Entry::getKey)
                .limit(MAXIMO_DE_GRUPOS)
                .toList());
        Set<Grupo> resultado = Collections.unmodifiableSet(EnumSet.copyOf(escolhidos));
        anteriores = resultado;
        return resultado;
    }

    private Map<Grupo, Integer> pontuar(List<String> palavras) {
        Map<Grupo, Integer> pontos = new EnumMap<>(Grupo.class);
        Set<String> nomes = primeirosNomes();
        for (String palavra : palavras) {
            for (Map.Entry<Grupo, Sinais> e : SINAIS.entrySet()) {
                Integer exato = e.getValue().exatas().get(palavra);
                if (exato != null) {
                    pontos.merge(e.getKey(), exato, Integer::sum);
                }
                for (Map.Entry<String, Integer> comeco : e.getValue().comecos().entrySet()) {
                    if (palavra.startsWith(comeco.getKey())) {
                        pontos.merge(e.getKey(), comeco.getValue(), Integer::sum);
                        break;
                    }
                }
            }
            if (nomes.contains(palavra)) {
                pontos.merge(Grupo.PESSOAS, 3, Integer::sum);
            }
        }
        // "me lembra de pagar a luz": pedido de lembrete (sem o "me", "lembra que eu gosto de café" é memória)
        for (int i = 0; i + 1 < palavras.size(); i++) {
            if (palavras.get(i).equals("me") && palavras.get(i + 1).startsWith("lembr")) {
                pontos.merge(Grupo.LEMBRETES, 3, Integer::sum);
                pontos.computeIfPresent(Grupo.MEMORIA, (g, v) -> v - 2 > 0 ? v - 2 : null); // o "lembra" aqui não é de memória
            }
        }
        // "anote que eu gosto de café": gosto pessoal é memória, mesmo com a palavra "anote" (que sozinha aponta para notas)
        for (int i = 0; i + 1 < palavras.size(); i++) {
            if (palavras.get(i).equals("eu") && List.of("gosto", "adoro", "amo", "odeio", "detesto", "prefiro").contains(palavras.get(i + 1))) {
                pontos.merge(Grupo.MEMORIA, 3, Integer::sum);
                pontos.computeIfPresent(Grupo.CONHECIMENTO, (g, v) -> v - 2 > 0 ? v - 2 : null);
            }
        }
        Set<String> externas = normalizadas(palavrasExternas);
        for (String palavra : palavras) {
            if (externas.contains(palavra)) {
                pontos.merge(Grupo.EXTERNO, 5, Integer::sum); // uma ponte que o usuário configurou para a palavra vence a pesquisa na web
            }
        }
        // "quantos dias faltam", "dia da semana": datas exatas
        if ((palavras.contains("quantos") || palavras.contains("quantas")) && (palavras.contains("dias") || palavras.contains("semanas") || palavras.contains("meses"))) {
            pontos.merge(Grupo.CONTAS, 4, Integer::sum);
        }
        if (palavras.contains("dia") && palavras.contains("semana") && (palavras.contains("cai") || palavras.contains("caiu") || palavras.contains("que"))) {
            pontos.merge(Grupo.CONTAS, 4, Integer::sum);
        }
        // "escreva cachorro de trás para frente": inverter texto
        if (palavras.contains("tras") && palavras.contains("frente")) {
            pontos.merge(Grupo.TEXTO, 5, Integer::sum);
        }
        // "voz a", "voz b": identificar quem falou
        for (int i = 0; i + 1 < palavras.size(); i++) {
            if (palavras.get(i).equals("voz") && palavras.get(i + 1).length() == 1) {
                pontos.merge(Grupo.AMBIENTE, 3, Integer::sum);
            }
        }
        // "era a minha irmã": resposta a "quem estava falando?", precisa de identificarVoz junto com o cadastro
        if (pontos.containsKey(Grupo.PESSOAS) && (palavras.contains("era") || palavras.contains("eram"))) {
            pontos.merge(Grupo.AMBIENTE, 1, Integer::sum);
        }
        return pontos;
    }

    private static Set<String> normalizadas(Supplier<Collection<String>> fonte) {
        Set<String> palavras = new HashSet<>();
        try {
            for (String p : fonte.get()) {
                String n = Textos.normalizar(p);
                if (!n.isEmpty()) {
                    palavras.add(n);
                }
            }
        } catch (RuntimeException e) {
            // sem a lista, o grupo externo simplesmente não é escolhido
        }
        return palavras;
    }

    private Set<String> primeirosNomes() {
        Set<String> nomes = new HashSet<>();
        try {
            for (String nome : nomesDePessoas.get()) {
                for (String parte : Textos.normalizar(nome).split(" ")) {
                    if (parte.length() >= TAMANHO_MINIMO_DE_NOME) {
                        nomes.add(parte);
                    }
                }
            }
        } catch (RuntimeException e) {
            // sem a lista de nomes o roteador segue só com as palavras
        }
        return nomes;
    }

    private Set<Grupo> continuarOuNada(List<String> palavras) {
        boolean curta = palavras.size() <= MAXIMO_DE_PALAVRAS_DA_RESPOSTA_CURTA;
        if (curta && !anteriores.isEmpty() && respostasCurtasSeguidas < MAXIMO_DE_RESPOSTAS_CURTAS_SEGUIDAS) {
            respostasCurtasSeguidas++;
            return anteriores;
        }
        anteriores = NADA;
        respostasCurtasSeguidas = 0;
        return NADA;
    }
}
