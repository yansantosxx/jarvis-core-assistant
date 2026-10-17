package com.jarvis.application.service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Conferências sobre a resposta que o modelo escreveu a partir de uma pesquisa na web. */
final class RespostaDaWeb {

    private static final Pattern ENDERECO = Pattern.compile("(?iu)\\bhttps?://[^\\s)\\]>\"']+|\\bwww\\.[^\\s)\\]>\"']+");
    private static final Pattern LINK_MARKDOWN = Pattern.compile("\\[([^\\]]+)]\\([^)]*\\)");
    private static final Pattern CAMPO_VAZIO = Pattern.compile("\\[[^\\]\\n]{2,60}]");

    private RespostaDaWeb() {
    }

    /** Tira endereços de internet e deixa só o texto dos links em markdown. */
    static String semEnderecos(String texto) {
        String t = LINK_MARKDOWN.matcher(texto).replaceAll("$1");
        t = ENDERECO.matcher(t).replaceAll("");
        return t.replaceAll("[ \\t]{2,}", " ").replaceAll("\\s+([,.;:!?])", "$1").replaceAll("\\(\\s*\\)", "").strip();
    }

    /** "[data e hora]", "[time adversário]": campo que o modelo deixou sem preencher (citações como [1] não contam). */
    static boolean temCampoVazio(String texto) {
        Matcher m = CAMPO_VAZIO.matcher(texto);
        while (m.find()) {
            if (!m.group().matches("\\[\\d+]")) {
                return true;
            }
        }
        return false;
    }
}
