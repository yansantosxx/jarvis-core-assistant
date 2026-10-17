package com.jarvis.application.service;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Entende, sem depender do modelo, pedidos que o modelo local pequeno costuma errar: a frase exata de
 * uma pesquisa na web e o ensino de vozes ("essa é a minha voz", "essa voz é da Natalia").
 */
final class PedidosPorTexto {

    private static final String INICIO_CHAMADA = "(?iu)^\\s*(?:(?:ei|oi|olá|ola)[\\s,]+)?jarvis[\\s,.!?:;-]*";
    private static final Pattern GATILHO = Pattern.compile(
            "(?iu)(?<![\\p{L}])(pesquis\\p{L}*|busqu\\p{L}*|buscar|busca|procur\\p{L}*|googl\\p{L}*|d[êe]\\s+uma\\s+(?:olhada|pesquisada))(?![\\p{L}])");
    private static final Pattern LUGAR = Pattern.compile(
            "(?iu)(?<![\\p{L}])(?:(?:na|no|pela|pelo|em|via|com\\s+o|usando\\s+o)\\s+)?(internet|net|web|google|duckduckgo|bing|online)(?![\\p{L}])");
    private static final Pattern ENFEITE = Pattern.compile(
            "(?iu)^[\\s,.:;-]*(?:(?:isso|aí|ai|para\\s+mim|pra\\s+mim|por\\s+favor|pf|favor|agora|rapidinho|uma\\s+coisa)[\\s,.:;-]*)*"
                    + "(?:(?:aí|ai)[\\s,.:;-]*)?(?:(?:que|sobre|a\\s+respeito\\s+de|acerca\\s+de|por|para|pra)\\s+)?");

    private static final Pattern MINHA_VOZ = Pattern.compile(
            "(?iu)(?:(?:essa|esta|é\\s+a|é)\\s+(?:é\\s+)?a\\s+minha\\s+voz|minha\\s+voz\\s+é\\s+(?:essa|esta)|(?:aprend[ae]|guard[ae]|memoriz[ae]|grav[ae])\\s+(?:a\\s+)?minha\\s+voz)");
    private static final Pattern VOZ_DE = Pattern.compile(
            "(?iu)(?:(?:essa|esta)\\s+(?:é\\s+)?(?:a\\s+)?voz\\s+(?:é\\s+)?|(?:aprend[ae]|guard[ae]|memoriz[ae]|grav[ae])\\s+(?:a\\s+)?voz\\s+)(?:da|do|de)\\s+((?-i:\\p{Lu}\\p{L}{2,}))");

    private PedidosPorTexto() {
    }

    /** A frase de busca, exatamente com as palavras do usuário, se ele pediu para pesquisar na web. */
    static Optional<String> consultaDaWeb(String pergunta) {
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
            String depoisLimpo = limpar(depois);
            resto = depoisLimpo.length() >= 3 ? depoisLimpo : limpar(antes);
        } else {
            resto = limpar(texto);
        }
        if (resto.length() < 3) {
            return Optional.empty();
        }
        if (!temGatilho && !pareceUmaPergunta(resto)) {
            return Optional.empty();   // só falou "na internet" no meio de outra frase
        }
        return Optional.of(resto.length() > 200 ? resto.substring(0, 200) : resto);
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
}
