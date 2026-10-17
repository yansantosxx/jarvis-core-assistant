package com.jarvis.domain.voice;

import java.util.regex.Pattern;

/**
 * Ajusta a grafia do nome do assistente só para a síntese de voz: "Jarvis" vira "Járvis", com o
 * acento forçando a sílaba tônica no "á" (JÁR-vis), e não no "vis". O texto mostrado na tela não muda.
 */
public final class PronunciaDoNome {

    private static final Pattern NOME = Pattern.compile("(?iu)(?<![\\p{L}])jarvis(?![\\p{L}])");

    private PronunciaDoNome() {
    }

    public static String paraFala(String texto) {
        return texto == null ? "" : NOME.matcher(texto).replaceAll("Járvis");
    }
}
