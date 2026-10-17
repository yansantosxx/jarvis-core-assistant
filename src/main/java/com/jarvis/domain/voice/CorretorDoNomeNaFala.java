package com.jarvis.domain.voice;

import java.util.regex.Pattern;

/**
 * Conserta como o reconhecimento de voz costuma escrever o nome do assistente ("Já avisou,",
 * "Jarves", "Gárvis"...). Variantes que só podem ser o nome são trocadas em qualquer lugar; "já
 * avisou" e "já vi" só quando vêm como chamada (no começo, seguidas de vírgula), porque também são
 * frases normais ("já avisou o João?").
 */
public final class CorretorDoNomeNaFala {

    private static final String NOME = "Jarvis";

    /** Só podem ser o nome do assistente. */
    private static final Pattern SEMPRE = Pattern.compile(
            "(?iu)(?<![\\p{L}])(jarves|jarvez|jarbis|jarvi|jarvys|charvis|darvis|garvis|gárvis|járvis|jar\\s+vis|já\\s+vis|ja\\s+vis|jarvs)(?![\\p{L}])");

    /** Frases comuns que viram o nome só no começo da fala e antes de vírgula ou ponto final. */
    private static final Pattern CHAMADA = Pattern.compile(
            "(?iu)^\\s*(ei,?\\s+|oi,?\\s+|olá,?\\s+|ola,?\\s+)?(já\\s+avisou|ja\\s+avisou|já\\s+aviso|ja\\s+aviso|já\\s+viu|ja\\s+viu|já\\s+vi|ja\\s+vi)\\s*(?=[,.!?:]|$|\\s+(?:me|o\\s+que|que\\s+eu|quanto|quantos|quais|qual|como|quando|onde|você|voce|pode|poderia|consegue|liga|desliga|abre|cria|marca|anota|gasta|registra|lista|mostra|diga|fala|fale|tem|tenho|eu|minha|meu|se|já\\s+viu|ja\\s+viu)(?![\\p{L}]))");

    private CorretorDoNomeNaFala() {
    }

    public static String corrigir(String texto) {
        if (texto == null || texto.isBlank()) {
            return texto == null ? "" : texto;
        }
        String saida = SEMPRE.matcher(texto).replaceAll(NOME);
        return CHAMADA.matcher(saida).replaceFirst(m -> (m.group(1) == null ? "" : m.group(1)) + NOME);
    }
}
