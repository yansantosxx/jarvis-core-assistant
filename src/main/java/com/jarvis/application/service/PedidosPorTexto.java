package com.jarvis.application.service;

import com.jarvis.domain.texto.Textos;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Entende, sem depender do modelo, pedidos que o modelo local pequeno costuma errar: a frase exata de
 * uma pesquisa na web e o ensino de vozes ("essa é a minha voz", "essa voz é da Natalia").
 */
final class PedidosPorTexto {

    private static final String INICIO_CHAMADA = "(?iu)^\\s*(?:(?:ei|oi|olá|ola)[\\s,]+)?jarvis[\\s,.!?:;-]*";
    private static final Pattern GATILHO = Pattern.compile(
            "(?iu)(?<![\\p{L}])(pesquis\\p{L}*|busqu\\p{L}*|buscar|busca|procur\\p{L}*|descobr\\p{L}*|googl\\p{L}*|d[êe]\\s+uma\\s+(?:olhada|pesquisada))(?![\\p{L}])");
    private static final Pattern LUGAR = Pattern.compile(
            "(?iu)(?<![\\p{L}])(?:(?:na|no|pela|pelo|em|via|com\\s+o|usando\\s+o)\\s+)?(internet|net|web|google|duckduckgo|bing|online)(?![\\p{L}])");
    private static final Pattern ENFEITE = Pattern.compile(
            "(?iu)^[\\s,.:;-]*(?:(?:isso|aí|ai|para\\s+mim|pra\\s+mim|por\\s+favor|pf|favor|agora|rapidinho|uma\\s+coisa)[\\s,.:;-]*)*"
                    + "(?:(?:aí|ai)[\\s,.:;-]*)?(?:(?:que|sobre|a\\s+respeito\\s+de|acerca\\s+de|por|para|pra)\\s+)?");

    private static final Pattern MINHA_VOZ = Pattern.compile(
            "(?iu)(?:(?:essa|esta|é\\s+a|é)\\s+(?:é\\s+)?(?:a\\s+)?minha\\s+voz|minha\\s+voz\\s+é\\s+(?:essa|esta)|(?:aprend[ae]|guard[ae]|memoriz[ae]|grav[ae])\\s+(?:a\\s+)?minha\\s+voz)");
    private static final Pattern VOZ_DE = Pattern.compile(
            "(?iu)(?:(?:essa|esta)\\s+(?:é\\s+)?(?:a\\s+)?voz\\s+(?:é\\s+)?|(?:aprend[ae]|guard[ae]|memoriz[ae]|grav[ae])\\s+(?:a\\s+)?voz\\s+)(?:da|do|de)\\s+((?-i:\\p{Lu}\\p{L}{2,}))");

    private static final Pattern CAUDA = Pattern.compile(
            "(?iu)[\\s,;]*(?:e\\s+)?(?:tamb[ée]m|depois|al[ée]m\\s+disso)(?![\\p{L}]).*$");
    private static final Pattern CAUDA_DE_ACAO = Pattern.compile(
            "(?iu)[\\s,;]+e\\s+(?:me\\s+)?(?:respond\\p{L}*|diz\\p{L}*|fal\\p{L}*|cont\\p{L}*|mostr\\p{L}*|avis\\p{L}*|traz\\p{L}*"
                    + "|adicion\\p{L}*|marc\\p{L}*|agend\\p{L}*|anot\\p{L}*|coloc\\p{L}*|salv\\p{L}*|cri\\p{L}*)(?![\\p{L}]).*$");
    private static final Pattern ABERTURA_DE_PEDIDO = Pattern.compile(
            "(?iu)^[\\s,.:;-]*(?:(?:me\\s+)?(?:fala|fale|diz|diga|conta|conte|ensina|explica|mostra)|voc[êe]\\s+sabe|sabe|quero\\s+saber|gostaria\\s+de\\s+saber|"
                    + "queria\\s+saber|preciso\\s+saber|eu\\s+quero\\s+saber)(?![\\p{L}])[\\s,.:;-]*(?:me\\s+)?(?:o\\s+que\\s+)?(?:se\\s+)?");
    private static final Set<String> SO_REFERENCIA = Set.of(
            "descobre", "descobrir", "descubra", "isso", "isto", "aquilo", "ai", "aí", "e", "me", "responda", "responde", "diga", "diz",
            "fala", "fale", "por", "favor", "pf", "faca", "faça", "fazer", "uma", "um", "o", "a", "pra", "para", "mim", "que", "voce",
            "você", "quero", "eu", "pesquisa", "pesquisar", "pesquise", "na", "internet", "tudo", "assunto", "esse", "essa", "mesmo",
            "mesma", "coisa", "la", "lá", "agora", "rapidinho");
    /** Pedidos sobre o que muda no mundo (esporte, cotação, tempo, notícia): o modelo não sabe de cabeça, então se pesquisa mesmo sem o usuário pedir. */
    private static final Pattern FATO_ATUAL = Pattern.compile(
            "(?iu)(?<![\\p{L}])(?:(?:pr[óo]xim[oa]s?|[úu]ltim[oa]s?)\\s+(?:jogos?|partidas?|rodadas?)|placar|resultado\\s+d[oa]s?\\s+(?:jogo|partida|rodada)|"
                    + "campeonato|brasileir[ãa]o|libertadores|copa\\s+do\\s+(?:mundo|brasil)|champions|cota[çc][ãa]o|previs[ãa]o\\s+do\\s+tempo|"
                    + "d[óo]lar|bitcoin|selic|not[íi]cias?|quem\\s+ganhou|em\\s+que\\s+(?:lugar|posi[çc][ãa]o)\\s+est[áa]|tabela\\s+d[oa]"
                    + "|20(?:2[5-9]|3\\d)|mais\\s+vendid\\p{L}*|tend[êe]ncias?|em\\s+alta|lan[çc]amentos?|quanto\\s+custa|pre[çc]o\\s+d[oea]s?)(?![\\p{L}])");

    /** "Se atualize", "fica por dentro do que está acontecendo", "seja autodidata": pedido para o Jarvis se informar sobre o presente. */
    private static final Pattern ATUALIZAR_SE = Pattern.compile(
            "(?iu)(?:(?:se|te)\\s+(?:atualiz\\p{L}*|inter\\p{L}*|informa\\p{L}*)|(?:fic\\p{L}*|estar|ficar)\\s+por\\s+dentro|autodidata"
                    + "|o\\s+que\\s+(?:est[áa]|anda|tem)\\s+acontecendo|(?:ano|mundo)\\s+(?:em\\s+que|que)\\s+(?:a\\s+gente|estamos|estou)"
                    + "|aprend\\p{L}*\\s+(?:sobre\\s+)?(?:o\\s+que\\s+(?:est[áa]|anda)|este\\s+ano|esse\\s+ano))");
    private static final String[] MESES = {"janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho",
            "agosto", "setembro", "outubro", "novembro", "dezembro"};

    private static final Pattern RESPOSTA_BOA = Pattern.compile(
            "(?iu)(?:(?:essa|esta)\\s+resposta\\s+(?:foi|est[áa]|t[áa]|ficou)\\s+(?:muito\\s+)?(?:boa|[óo]tima|certa|correta|perfeita)"
                    + "|(?:guarda|guardar|salva|salvar|marca|marcar)\\s+(?:essa|esta)\\s+(?:resposta\\s+)?(?:como\\s+(?:exemplo|boa|certa)))");
    private static final Pattern RESPOSTA_CERTA = Pattern.compile(
            "(?iu)^[\\s,.:;-]*(?:(?:a\\s+)?resposta\\s+(?:certa|correta)|o\\s+(?:certo|correto))(?:\\s+(?:seria|era|[ée]))?\\s*[:,-]\\s*(.{10,})$");

    /** "Errado, o certo é 391" / "você errou, a resposta certa é Brasília": com a palavra de erro, a pontuação depois de "é" é opcional. */
    private static final Pattern CERTO_DEPOIS_DO_ERRO = Pattern.compile(
            "(?iu)^\\W*(?:n[ãa]o|errado|errada|errou|voc[êe]\\s+errou|est[áa]\\s+errad[oa]|t[áa]\\s+errad[oa]|resposta\\s+errada)[\\s,.!:;-]+"
                    + "(?:(?:a\\s+)?resposta\\s+(?:certa|correta)|o\\s+(?:certo|correto))\\s+(?:seria|era|[ée])\\s*[:,-]?\\s*(.{1,})$");

    private static final Pattern PENSAR_COM_CALMA = Pattern.compile(
            "(?iu)(?<![\\p{L}])(?:(?:pens[ae]|raciocin[ae]|reflita|analis[ae]|resolv[ae])\\s+(?:isso\\s+|nisso\\s+|sobre\\s+isso\\s+)?"
                    + "(?:com\\s+(?:calma|cuidado|aten[çc][ãa]o)|bem\\s+(?:devagar|direito)|direito|a\\s+fundo|profundamente)"
                    + "|modo\\s+profundo|pensamento\\s+profundo|com\\s+calma\\s*,?\\s*(?:pensa|pense|analisa|analise))(?![\\p{L}])");

    /** "Pensa com calma: ...", "analisa isso a fundo", "modo profundo": esta mensagem vai para o modelo maior, com raciocínio. */
    static boolean pedePensarComCalma(String pergunta) {
        return pergunta != null && PENSAR_COM_CALMA.matcher(pergunta).find();
    }

    private static final Pattern RESUMO_DO_DIA = Pattern.compile(
            "(?iu)(?<![\\p{L}])(?:resumo\\s+(?:do\\s+(?:meu\\s+)?dia|da\\s+manh[ãa]|de\\s+hoje|di[áa]rio)|briefing|meu\\s+resumo"
                    + "|como\\s+(?:est[áa]|t[áa]|vai\\s+ser|[ée])\\s+(?:o\\s+)?meu\\s+dia)(?![\\p{L}])");

    /** "Resumo do dia", "como está meu dia?", "briefing": o resumo da manhã na hora, sem passar pelo modelo. */
    static boolean pedeResumoDoDia(String pergunta) {
        return pergunta != null && pergunta.length() < 120 && RESUMO_DO_DIA.matcher(pergunta).find();
    }

    /** "Essa resposta foi boa" / "guarda essa resposta como exemplo": aprova a última resposta para o treino. */
    static boolean aprovaARespostaAnterior(String pergunta) {
        return pergunta != null && pergunta.length() < 120 && RESPOSTA_BOA.matcher(pergunta).find();
    }

    /** "A resposta certa seria: ...": o que o usuário dita como resposta correta à última pergunta. */
    static Optional<String> respostaCertaDitada(String pergunta) {
        if (pergunta == null) {
            return Optional.empty();
        }
        String texto = pergunta.replaceFirst(INICIO_CHAMADA, "").strip();
        Matcher m = RESPOSTA_CERTA.matcher(texto);
        if (m.find()) {
            return Optional.of(m.group(1).strip());
        }
        m = CERTO_DEPOIS_DO_ERRO.matcher(texto);
        return m.find() ? Optional.of(m.group(1).strip()) : Optional.empty();
    }

    /** O que a pergunta sobre o aprendizado quer ver. */
    enum PedidoDeAnalise { GERAL, DEZ_MINUTOS, HORA, DIA, VALE_A_PENA }

    private static final Pattern VALE_A_PENA = Pattern.compile(
            "(?iu)(?:vale\\s+a\\s+pena\\s+(?:eu\\s+)?(?:continu|seguir|insist|manter)\\p{L}*|(?:est[áa]|t[áa])\\s+valendo\\s+a\\s+pena|alcance\\s+pr[áa]tico)");
    private static final Pattern APRENDIZADO = Pattern.compile("(?iu)(?<![\\p{L}])(?:aprendeu|aprendendo|aprendizado|aprendizagem|evoluindo|mais\\s+inteligente)(?![\\p{L}])");
    private static final Pattern QUER_MEDIDA = Pattern.compile(
            "(?iu)(?<![\\p{L}])(?:quanto|como\\s+(?:est[áa]|anda|t[áa])|me[çc]a|medir|mede|avalie|mostre|relat[óo]rio|m[ée]tricas?|an[áa]lise|progresso|evolu[çc][ãa]o|ritmo|desempenho|me\\s+(?:diz|fala|mostra))(?![\\p{L}])");
    private static final Pattern DEZ_MINUTOS = Pattern.compile("(?iu)(?:10\\s*min|dez\\s+minutos|minutos?)");
    private static final Pattern POR_HORA = Pattern.compile("(?iu)(?<![\\p{L}])(?:horas?|hora\\s+a\\s+hora)(?![\\p{L}])");
    private static final Pattern POR_DIA = Pattern.compile("(?iu)(?<![\\p{L}])(?:hoje|ontem|dias?|semana)(?![\\p{L}])");

    /** "Quanto você aprendeu hoje?", "como está seu aprendizado a cada 10 minutos?", "vale a pena continuar o treinamento?" */
    static Optional<PedidoDeAnalise> pedidoDeAnalise(String pergunta) {
        if (pergunta == null || pergunta.length() > 200) {
            return Optional.empty();
        }
        String texto = pergunta.replaceFirst(INICIO_CHAMADA, "").strip();
        if (VALE_A_PENA.matcher(texto).find() && texto.matches("(?isu).*(?:trein|aprend|jarvis|ajuste|projeto|continuar|seguir).*")) {
            return Optional.of(PedidoDeAnalise.VALE_A_PENA);
        }
        if (!APRENDIZADO.matcher(texto).find() || !QUER_MEDIDA.matcher(texto).find()) {
            return Optional.empty();
        }
        if (DEZ_MINUTOS.matcher(texto).find()) {
            return Optional.of(PedidoDeAnalise.DEZ_MINUTOS);
        }
        if (POR_HORA.matcher(texto).find()) {
            return Optional.of(PedidoDeAnalise.HORA);
        }
        return Optional.of(POR_DIA.matcher(texto).find() ? PedidoDeAnalise.DIA : PedidoDeAnalise.GERAL);
    }

    private PedidosPorTexto() {
    }

    /** A frase de busca, exatamente com as palavras do usuário, se ele pediu para pesquisar na web. */
    static Optional<String> consultaDaWeb(String pergunta) {
        return consultaDaWeb(pergunta, null);
    }

    /**
     * A frase da pesquisa pedida ou, quando ele só disse "pesquisa isso", a pergunta anterior;
     * e, mesmo sem ele pedir, perguntas sobre fatos que mudam (próximo jogo, cotação, notícias).
     */
    static Optional<String> buscaPedida(String pergunta, String anterior) {
        Optional<String> explicita = consultaDaWeb(pergunta, anterior);
        return explicita.isPresent() ? explicita : consultaImplicita(pergunta);
    }

    /** True se o pedido só diz "pesquisa isso" e a frase de busca vem da pergunta anterior. */
    static boolean usaAPerguntaAnterior(String pergunta) {
        if (pergunta == null) {
            return false;
        }
        String texto = pergunta.replaceFirst(INICIO_CHAMADA, "").strip();
        Matcher g = GATILHO.matcher(texto);
        if (!g.find()) {
            return false;
        }
        return soReferencia(limpar(cortarCauda(texto.substring(g.end()))));
    }

    static Optional<String> consultaDaWeb(String pergunta, String anterior) {
        if (pergunta == null) {
            return Optional.empty();
        }
        String texto = pergunta.replaceFirst(INICIO_CHAMADA, "").strip();
        Matcher g = GATILHO.matcher(texto);
        boolean temGatilho = g.find();
        boolean temLugar = LUGAR.matcher(texto).find();
        if (!temGatilho && !temLugar) {
            return Optional.empty();
        }
        String resto;
        if (temGatilho) {
            // "pesquisa na internet como perder gordura" -> tira o gatilho; "como perder gordura, pesquisa isso" -> usa o que veio antes
            String depois = texto.substring(g.end());
            String antes = texto.substring(0, g.start());
            String depoisLimpo = limpar(cortarCauda(depois));
            resto = depoisLimpo.length() >= 3 && !soReferencia(depoisLimpo) ? depoisLimpo : limpar(cortarCauda(antes));
            if (soReferencia(resto) && anterior != null && !anterior.isBlank()) {
                resto = limparPergunta(anterior);   // "descobre isso": isso = o que ele perguntou antes
            }
        } else {
            resto = limpar(cortarCauda(texto));
        }
        if (resto.length() < 3 || soReferencia(resto)) {
            return Optional.empty();
        }
        if (!temGatilho && !pareceUmaPergunta(resto)) {
            return Optional.empty();   // só falou "na internet" no meio de outra frase
        }
        return Optional.of(resto.length() > 200 ? resto.substring(0, 200) : resto);
    }

    /** Perguntas sobre o que muda com o tempo viram pesquisa sozinhas: "me fala quando é o próximo jogo do Santos". */
    static Optional<String> consultaImplicita(String pergunta) {
        return consultaImplicita(pergunta, LocalDate.now());
    }

    static Optional<String> consultaImplicita(String pergunta, LocalDate hoje) {
        if (pergunta == null) {
            return Optional.empty();
        }
        String texto = pergunta.replaceFirst(INICIO_CHAMADA, "").strip();
        if (ATUALIZAR_SE.matcher(texto).find()) {
            return Optional.of("principais notícias e acontecimentos de " + MESES[hoje.getMonthValue() - 1] + " de " + hoje.getYear());
        }
        if (!FATO_ATUAL.matcher(texto).find()) {
            return Optional.empty();
        }
        // numa fala com várias frases ("sou o Ian, ... preciso dos melhores produtos de 2026"), a pesquisa é só a frase do assunto
        for (String frase : texto.split("(?<=[.!?])\\s+")) {
            if (FATO_ATUAL.matcher(frase).find()) {
                texto = frase;
                break;
            }
        }
        String q = limparPergunta(texto);
        return q.length() < 4 ? Optional.empty() : Optional.of(q.length() > 200 ? q.substring(0, 200) : q);
    }

    /** A pergunta sem chamada, sem "me fala" e sem a segunda tarefa ("e também adicione no calendário"). */
    private static String limparPergunta(String s) {
        String t = cortarCauda(s.replaceFirst(INICIO_CHAMADA, "").strip());
        for (int i = 0; i < 2; i++) {
            t = ABERTURA_DE_PEDIDO.matcher(t).replaceFirst("").strip();
        }
        return limpar(t).replaceAll("[?!.,;\\s]+$", "").strip();
    }

    private static String cortarCauda(String s) {
        String t = CAUDA.matcher(s).replaceFirst("");
        return CAUDA_DE_ACAO.matcher(t).replaceFirst("").strip();
    }

    /** "descobre isso e me responda": não sobrou assunto nenhum, só ordens. */
    static boolean soReferencia(String s) {
        if (s == null || s.isBlank()) {
            return true;
        }
        for (String palavra : s.toLowerCase(Locale.ROOT).split("[^\\p{L}]+")) {
            if (!palavra.isEmpty() && !SO_REFERENCIA.contains(palavra)) {
                return false;
            }
        }
        return true;
    }

    private static String limpar(String s) {
        String t = LUGAR.matcher(s).replaceAll(" ");
        t = t.replaceAll("\\s+", " ").replaceAll("\\s+([?.!,])", "$1").strip();
        for (int i = 0; i < 3; i++) {
            t = ENFEITE.matcher(t).replaceFirst("").strip();
        }
        return t.replaceAll("^[,.:;\\s-]+|[,;\\s-]+$", "").strip();
    }

    private static boolean pareceUmaPergunta(String s) {
        return s.matches("(?iu)^(como|quanto|quantos|quantas|qual|quais|quem|onde|quando|por\\s+que|o\\s+que|que)\\b.*") || s.endsWith("?");
    }

    static boolean essaEMinhaVoz(String pergunta) {
        return pergunta != null && MINHA_VOZ.matcher(pergunta).find();
    }

    /** "essa voz é da Natalia" -> Natalia. */
    static Optional<String> essaVozEDe(String pergunta) {
        if (pergunta == null) {
            return Optional.empty();
        }
        Matcher m = VOZ_DE.matcher(pergunta);
        return m.find() ? Optional.of(m.group(1)) : Optional.empty();
    }

    /** "Faça o teste de inteligência", "me avalie", "meça a sua inteligência": roda o teste fixo. */
    public static boolean pedidoDeTesteDeInteligencia(String mensagem) {
        String t = Textos.normalizar(mensagem);
        return t.matches(".*\\b(teste|prova|avaliacao|benchmark)\\b.*\\b(inteligencia|qi|raciocinio)\\b.*")
                || t.matches(".*\\b(me avalie|te avaliar|avalie voce|avaliar o jarvis|avalie o jarvis|meca (a )?sua inteligencia|medir (a )?sua inteligencia|quanto voce e inteligente|qual (e )?o seu qi)\\b.*");
    }

    /** "Cala a boca", "silêncio", "para de falar", "chega": corta a fala na hora, sem passar pelo modelo. */
    public static boolean pedidoParaCalar(String mensagem) {
        String t = Textos.normalizar(mensagem).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").strip();
        if (t.isEmpty() || t.split(" ").length > 6) {
            return false;
        }
        return t.matches("(jarvis )?(ja )?(cala|calar|calado|cale|calma)( (a )?(boca|se|ai|agora))?( jarvis)?")
                || t.matches("(jarvis )?(silencio|chega|ja chega|xiu|shh+|quieto|fica quieto|fique quieto)( (agora|jarvis|ai))?")
                || t.matches("(jarvis )?(para|pare|parar|chega) (de )?(falar|isso|ai|agora|a fala)( agora)?( jarvis)?");
    }

    /** Perguntas que se beneficiam de o modelo pensar antes (conta, comparação, análise, explicação): o raciocínio liga só nelas. */
    public static boolean exigeRaciocinio(String mensagem) {
        String t = Textos.normalizar(mensagem);
        if (t.split("\\s+").length >= 25 || t.matches(".*\\d\\s*[-+*/x]\\s*\\d.*")) {
            return true;
        }
        return t.matches(".*\\b(calcul\\w*|compar\\w*|analis\\w*|planej\\w*|estrateg\\w*|raciocin\\w*|logica|resolva|resolver|prove|passo a passo|por que|porque|pros e contras|diferenca entre|vale a pena|qual (e )?(o )?melhor|explique|explica|quanto (e|da|fica|sera|custa)|quantos? \\w+ (sao|tem|cabem))\\b.*");
    }

    /** "O que você sabe sobre mim?", "quem sou eu?": a resposta vem do que está guardado, sem o modelo inventar. */
    public static boolean pedidoSobreMim(String mensagem) {
        String t = Textos.normalizar(mensagem).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").strip();
        return t.matches("(jarvis )?((me )?(diga|fale|conte|mostre) )?(o que|oque|que) (voce )?(sabe|lembra|guardou|tem) (sobre|de|a respeito de) mim( jarvis)?")
                || t.matches("(jarvis )?(quem (sou|eu sou) eu|voce sabe quem (eu )?(sou|sou eu))( jarvis)?");
    }

    private static final Pattern OBJETIVO = Pattern.compile(
            "(?iu)(?<![\\p{L}])(?:eu\\s+)?(?:quero|preciso|vou|pretendo|gostaria\\s+de|tenho\\s+que|tenho\\s+de|estou\\s+querendo)\\s+"
                    + "((?:vender|comprar|alugar|abrir|montar|criar|lan[çc]ar|come[çc]ar|investir|reformar|juntar|arrumar|conseguir|ganhar|organizar|planejar"
                    + "|negociar|financiar|regularizar|emprestar|quitar|poupar|economizar)(?![\\p{L}])[^.!?\\n]*)");
    private static final Pattern ASSUNTO_DO_JARVIS = Pattern.compile(
            "(?iu)(?<![\\p{L}])(?:lembret\\p{L}*|agenda|demanda\\p{L}*|or[çc]amento|proposta|pasta|arquivo\\p{L}*|mem[óo]ria|github|reposit[óo]rio|voz|escuta"
                    + "|treino|treinamento|documento|tabela|gr[áa]fico|compromisso|pessoa|prompt|c[óo]digo|projeto\\s+jarvis)(?![\\p{L}])");

    /**
     * "Quero vender esse apartamento em Caldas Novas", "preciso abrir uma empresa": um objetivo do usuário no mundo,
     * não um pedido para uma ferramenta do Jarvis. Devolve a frase de busca de como se faz, para o Jarvis AGIR
     * (pesquisar, anotar o objetivo, marcar o primeiro passo) em vez de só oferecer ajuda.
     */
    public static Optional<String> objetivo(String mensagem) {
        if (mensagem == null || ASSUNTO_DO_JARVIS.matcher(mensagem).find()) {
            return Optional.empty();
        }
        Matcher m = OBJETIVO.matcher(mensagem);
        if (!m.find()) {
            return Optional.empty();
        }
        // "ganhar dinheiro Jarvis, como é que a gente faz": tira o chamado e fica só com o objetivo, até a primeira vírgula
        String alvo = m.group(1).replaceAll("(?iu)(?<![\\p{L}])jarvis(?![\\p{L}])", " ").split(",")[0].strip().replaceAll("\\s+", " ");
        // detalhe pessoal não vai para a busca na web: "da minha avó" sai
        alvo = alvo.replaceAll("(?iu)(?<![\\p{L}])d[oa]s?\\s+(?:minh[ao]s?|meus?)\\s+\\p{L}+", "")
                .replaceAll("(?iu)(?<![\\p{L}])(?:minh[ao]s?|meus?)\\s+", "").replaceAll("\\s+", " ").strip();
        if (alvo.split(" ").length < 2) {
            return Optional.empty();
        }
        String consulta = "como " + alvo + " passo a passo";
        return Optional.of(consulta.length() > 200 ? consulta.substring(0, 200) : consulta);
    }

    /** "O que você pode fazer?", "quais contas você pode verificar?": a resposta é a lista real de ações, sem o modelo inventar. */
    public static boolean pedidoDeCapacidades(String mensagem) {
        String t = Textos.normalizar(mensagem).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").strip();
        if (t.split(" ").length > 12) {
            return false;
        }
        return t.matches(".*\\b(o que|oque|que coisas?|quais (coisas|acoes|funcoes|ferramentas|capacidades|contas)|quais sao (as )?(suas )?(acoes|funcoes|ferramentas|capacidades|regras)) (que )?(voce )?(pode|consegue|sabe|faz)\\b.*")
                || t.matches(".*\\bcomo (voce )?(pode|consegue) me ajudar\\b.*")
                || t.matches("(jarvis )?(o que|oque) voce faz( jarvis)?")
                || t.matches(".*\\bquais (contas|acoes|coisas) (que )?(voce )?(pode|consegue) \\w+.*");
    }
}
