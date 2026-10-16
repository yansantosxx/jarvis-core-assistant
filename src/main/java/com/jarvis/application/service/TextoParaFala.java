package com.jarvis.application.service;

import java.util.regex.Pattern;

/**
 * Prepara o texto de uma resposta para ser falado: remove marcações de markdown e limita o
 * tamanho, já que a síntese de voz lê símbolos literalmente e tem limite de caracteres.
 */
public final class TextoParaFala {

    static final int LIMITE_DE_CARACTERES = 2500;

    private static final Pattern LINK_MARKDOWN = Pattern.compile("\\[([^\\]]+)]\\([^)]*\\)");
    private static final Pattern MARCAS = Pattern.compile("[*`#>~|]+");
    private static final Pattern ESPACOS = Pattern.compile("\\s+");

    private TextoParaFala() {
    }

    public static String limpar(String texto) {
        if (texto == null) {
            return "";
        }
        String limpo = LINK_MARKDOWN.matcher(texto).replaceAll("$1");
        limpo = MARCAS.matcher(limpo).replaceAll(" ");
        limpo = limpo.replace('_', ' ');
        limpo = ESPACOS.matcher(limpo).replaceAll(" ").trim();
        if (limpo.length() > LIMITE_DE_CARACTERES) {
            limpo = cortarNoFimDeUmaFrase(limpo);
        }
        return limpo;
    }

    private static String cortarNoFimDeUmaFrase(String texto) {
        String trecho = texto.substring(0, LIMITE_DE_CARACTERES);
        int fim = Math.max(trecho.lastIndexOf(". "), Math.max(trecho.lastIndexOf("! "), trecho.lastIndexOf("? ")));
        return (fim > 0 ? trecho.substring(0, fim + 1) : trecho).trim();
    }
}
