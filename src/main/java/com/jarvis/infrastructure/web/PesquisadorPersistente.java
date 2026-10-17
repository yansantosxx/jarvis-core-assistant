package com.jarvis.infrastructure.web;

import com.jarvis.domain.RegraDeNegocioException;

import java.net.URI;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Pesquisa com persistência: em vez de devolver o primeiro link, busca, ABRE várias páginas, separa
 * os trechos que respondem à pergunta (datas, horários, valores) e, se o que leu não bastar,
 * reformula a busca e tenta de novo. É um laço de agente (agir, observar, decidir o próximo passo)
 * feito em código: o modelo local pequeno só recebe os trechos prontos e escreve a resposta.
 */
public class PesquisadorPersistente {

    /** O que foi lido numa fonte: o site, o título e os trechos que mais respondem à pergunta. */
    public record Fonte(String site, String titulo, String trecho, int pontos) {
    }

    /** O dossiê para o modelo e os sites de onde veio. */
    public record Achado(String dossie, List<String> sites, boolean respondeAPergunta) {
    }

    static final int MAXIMO_DE_PAGINAS = 6;
    static final int LIMITE_DO_DOSSIE = 4200;
    static final int PONTOS_PARA_CONFIAR = 3;
    private static final int TRECHO_MAXIMO = 900;

    private static final Set<String> PARADAS = Set.of(
            "a", "o", "as", "os", "um", "uma", "uns", "umas", "de", "do", "da", "dos", "das", "em", "no", "na", "nos", "nas",
            "por", "para", "pra", "com", "sem", "que", "quando", "como", "qual", "quais", "quem", "onde", "e", "ou", "me", "te",
            "eu", "voce", "fala", "fale", "diz", "diga", "conta", "conte", "isso", "esse", "essa", "esta", "este", "ser", "ter",
            "foi", "vai", "sera", "eh", "sao", "tem", "mais", "mas", "se", "ao", "aos", "pelo", "pela", "favor", "quero", "queria",
            "gostaria", "saber", "pode", "poderia", "tambem", "ainda", "ja", "so", "muito", "sobre", "descobre", "pesquisa",
            "pesquise", "internet", "google", "web", "jarvis", "agora", "hoje");
    private static final Pattern PEDE_DATA = Pattern.compile(
            "(?iu)\\b(quando|pr[óo]xim\\p{L}*|hor[áa]rio|data|dia|hora|que\\s+horas|come[çc]a|joga|jogo|jogos|amanh[ãa]|domingo|s[áa]bado|segunda|ter[çc]a|quarta|quinta|sexta)\\b");
    private static final Pattern PEDE_VALOR = Pattern.compile(
            "(?iu)\\b(quanto|quantos|quantas|pre[çc]o|cota[çc][ãa]o|valor|custa|calorias?|placar|resultado|temperatura)\\b");
    private static final Pattern SINAL_DE_DATA = Pattern.compile(
            "(?iu)\\b\\d{1,2}/\\d{1,2}(?:/\\d{2,4})?\\b|\\b\\d{1,2}\\s*(?:h|hs|horas)\\s*\\d{0,2}\\b|\\b\\d{1,2}:\\d{2}\\b|"
                    + "\\b\\d{1,2}\\s+de\\s+(?:janeiro|fevereiro|mar[çc]o|abril|maio|junho|julho|agosto|setembro|outubro|novembro|dezembro)\\b|"
                    + "\\b(?:domingo|segunda|ter[çc]a|quarta|quinta|sexta|s[áa]bado)(?:-feira)?\\b|\\b(?:hoje|amanh[ãa])\\b");
    private static final Pattern SINAL_DE_VALOR = Pattern.compile("(?iu)(?:R\\$\\s*\\d|\\d+[.,]?\\d*\\s*(?:%|kcal|calorias|reais|°|graus|mil|milh))|\\b\\d+[.,]\\d+\\b|\\b\\d+\\s*x\\s*\\d+\\b");
    private static final Pattern SITES_QUE_NAO_ABREM = Pattern.compile(
            "(?iu)(?:^|\\.)(youtube\\.com|youtu\\.be|instagram\\.com|facebook\\.com|tiktok\\.com|x\\.com|twitter\\.com|pinterest\\.[a-z.]+|linkedin\\.com|spotify\\.com)$");

    private final ServicoDeWeb web;
    private final Clock relogio;

    public PesquisadorPersistente(ServicoDeWeb web) {
        this(web, Clock.systemDefaultZone());
    }

    public PesquisadorPersistente(ServicoDeWeb web, Clock relogio) {
        this.web = web;
        this.relogio = relogio;
    }

    /**
     * @throws RegraDeNegocioException se nenhuma busca funcionou (sem internet, por exemplo), com o motivo
     */
    public Achado investigar(String pergunta) {
        List<String> termos = termosDa(pergunta);
        boolean temporal = PEDE_DATA.matcher(pergunta).find();
        boolean valor = PEDE_VALOR.matcher(pergunta).find();

        List<String> consultas = new ArrayList<>();
        consultas.add(pergunta.strip());
        String enxuta = String.join(" ", termos);
        if (!enxuta.isBlank() && !enxuta.equalsIgnoreCase(pergunta.strip())) {
            consultas.add(enxuta + (temporal ? " " + LocalDate.now(relogio).getYear() : ""));
        }
        if (temporal || valor) {
            consultas.add(enxuta + " " + (temporal ? "agenda calendário datas e horários" : "valor atual") + " " + LocalDate.now(relogio).getYear());
        }

        List<Fonte> lidas = new ArrayList<>();
        Set<String> visitados = new LinkedHashSet<>();
        RegraDeNegocioException ultimaFalha = null;
        boolean algumaBuscaFuncionou = false;
        int paginas = 0;

        for (String consulta : consultas) {
            ServicoDeWeb.Busca busca;
            try {
                busca = web.buscar(consulta);
                algumaBuscaFuncionou = true;
            } catch (RegraDeNegocioException e) {
                ultimaFalha = e;
                continue;
            }
            // 1) os resumos da própria busca já respondem muitas vezes
            for (ServicoDeWeb.Resultado r : busca.resultados()) {
                if (visitados.add("resumo:" + r.link())) {
                    String base = r.titulo() + ". " + r.resumo();
                    lidas.add(new Fonte(siteDe(r.link()), r.titulo(), cortar(r.resumo().isBlank() ? r.titulo() : r.resumo()),
                            pontuar(base, termos, temporal, valor)));
                }
            }
            // 2) abre as páginas (em paralelo) e tira delas os trechos certos
            List<ServicoDeWeb.Resultado> paraAbrir = new ArrayList<>();
            for (ServicoDeWeb.Resultado r : busca.resultados()) {
                if (paginas + paraAbrir.size() >= MAXIMO_DE_PAGINAS) {
                    break;
                }
                if (podeAbrir(r.link()) && visitados.add(r.link())) {
                    paraAbrir.add(r);
                }
            }
            paginas += paraAbrir.size();
            lidas.addAll(abrirEmParalelo(paraAbrir, termos, temporal, valor));

            if (convencido(lidas)) {
                break;
            }
        }
        if (!algumaBuscaFuncionou && ultimaFalha != null) {
            throw ultimaFalha;
        }
        return montar(lidas, termos);
    }

    private List<Fonte> abrirEmParalelo(List<ServicoDeWeb.Resultado> paraAbrir, List<String> termos, boolean temporal, boolean valor) {
        if (paraAbrir.isEmpty()) {
            return List.of();
        }
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(4, paraAbrir.size()));
        try {
            List<Future<Fonte>> futuros = new ArrayList<>();
            for (ServicoDeWeb.Resultado r : paraAbrir) {
                futuros.add(pool.submit(() -> {
                    String texto = web.textoDaPagina(r.link());
                    String trecho = melhorTrecho(texto, termos, temporal, valor);
                    return new Fonte(siteDe(r.link()), r.titulo(), trecho, pontuar(trecho, termos, temporal, valor));
                }));
            }
            List<Fonte> saida = new ArrayList<>();
            for (Future<Fonte> f : futuros) {
                try {
                    Fonte fonte = f.get(25, TimeUnit.SECONDS);
                    if (!fonte.trecho().isBlank()) {
                        saida.add(fonte);
                    }
                } catch (Exception e) {
                    if (e instanceof InterruptedException) {
                        Thread.currentThread().interrupt();
                    }
                    f.cancel(true);   // página que não abre, é lenta ou exige JavaScript: segue com as outras
                }
            }
            return saida;
        } finally {
            pool.shutdownNow();
        }
    }

    private static boolean convencido(List<Fonte> lidas) {
        return lidas.stream().filter(f -> f.pontos() >= PONTOS_PARA_CONFIAR).count() >= 2;
    }

    private Achado montar(List<Fonte> lidas, List<String> termos) {
        List<Fonte> melhores = lidas.stream()
                .sorted(Comparator.comparingInt(Fonte::pontos).reversed())
                .limit(4).toList();
        boolean responde = melhores.stream().anyMatch(f -> f.pontos() >= PONTOS_PARA_CONFIAR);
        StringBuilder sb = new StringBuilder();
        List<String> sites = new ArrayList<>();
        for (Fonte f : melhores) {
            String bloco = "Fonte: " + f.site() + (f.titulo().isBlank() ? "" : " (" + f.titulo() + ")") + "\n" + f.trecho() + "\n\n";
            if (sb.length() + bloco.length() > LIMITE_DO_DOSSIE) {
                break;
            }
            sb.append(bloco);
            if (f.pontos() > 0 && !sites.contains(f.site())) {
                sites.add(f.site());
            }
        }
        if (sites.isEmpty() && !melhores.isEmpty()) {
            sites.add(melhores.get(0).site());
        }
        return new Achado(sb.toString().strip(), sites, responde);
    }

    // --- Trechos ---------------------------------------------------------------------------

    /** As janelas de 3 linhas com mais sinais da pergunta (palavras dela, datas, valores). */
    static String melhorTrecho(String texto, List<String> termos, boolean temporal, boolean valor) {
        if (texto == null || texto.isBlank()) {
            return "";
        }
        String[] linhas = texto.split("\\R");
        List<String> uteis = new ArrayList<>();
        for (String l : linhas) {
            String t = l.strip();
            if (t.length() >= 3) {
                uteis.add(t.length() > 300 ? t.substring(0, 300) : t);
            }
        }
        if (uteis.isEmpty()) {
            return "";
        }
        int[] pontosDaLinha = new int[uteis.size()];
        for (int i = 0; i < uteis.size(); i++) {
            pontosDaLinha[i] = pontuar(uteis.get(i), termos, temporal, valor);
        }
        int melhorInicio = -1;
        int melhorPontos = 0;
        for (int i = 0; i < uteis.size(); i++) {
            int soma = 0;
            for (int j = i; j < Math.min(uteis.size(), i + 3); j++) {
                soma += pontosDaLinha[j];
            }
            if (soma > melhorPontos) {
                melhorPontos = soma;
                melhorInicio = i;
            }
        }
        if (melhorInicio < 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        // a janela e as duas linhas seguintes: a linha da data costuma vir logo depois do nome do jogo
        for (int j = Math.max(0, melhorInicio - 1); j < Math.min(uteis.size(), melhorInicio + 5) && sb.length() < TRECHO_MAXIMO; j++) {
            sb.append(uteis.get(j)).append(" | ");
        }
        return cortar(sb.toString().replaceAll(" \\| $", ""));
    }

    static int pontuar(String texto, List<String> termos, boolean temporal, boolean valor) {
        String n = normalizar(texto);
        int pontos = 0;
        for (String termo : termos) {
            if (n.contains(termo)) {
                pontos++;
            }
        }
        if (pontos == 0) {
            return 0;
        }
        if (temporal && SINAL_DE_DATA.matcher(texto).find()) {
            pontos += 2;
        }
        if (valor && SINAL_DE_VALOR.matcher(texto).find()) {
            pontos += 2;
        }
        return pontos;
    }

    static List<String> termosDa(String pergunta) {
        List<String> termos = new ArrayList<>();
        for (String palavra : normalizar(pergunta).split("[^a-z0-9]+")) {
            if (palavra.length() >= 3 && !PARADAS.contains(palavra) && !termos.contains(palavra)) {
                termos.add(palavra);
            }
        }
        return termos;
    }

    private static String normalizar(String s) {
        return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private static String cortar(String s) {
        String t = s.strip();
        return t.length() > TRECHO_MAXIMO ? t.substring(0, TRECHO_MAXIMO) + "..." : t;
    }

    // --- Endereços ---------------------------------------------------------------------------

    static boolean podeAbrir(String link) {
        String host = hostDe(link);
        return !host.isEmpty() && !SITES_QUE_NAO_ABREM.matcher(host).find() && !link.toLowerCase(Locale.ROOT).matches(".*\\.(pdf|jpg|png|mp4|zip)(\\?.*)?$");
    }

    static String hostDe(String link) {
        try {
            String h = URI.create(link).getHost();
            return h == null ? "" : h.toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
        } catch (IllegalArgumentException e) {
            return "";
        }
    }

    /** O nome do site para citar: "ge.globo.com" -> "ge.globo.com" (o texto do chat), a fala o reduz depois. */
    static String siteDe(String link) {
        String host = hostDe(link);
        return host.isEmpty() ? "site desconhecido" : host;
    }
}
