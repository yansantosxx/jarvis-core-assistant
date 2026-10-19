package com.jarvis.domain.documento;

import com.jarvis.domain.texto.Textos;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Entende cores ditas por nome ("verde", "azul marinho") ou por código ("#0E7490", "0e7490", "#fa0"). */
public final class Cores {

    private static final Map<String, String> NOMES = new LinkedHashMap<>();

    static {
        NOMES.put("azul petroleo", "#0E7490");
        NOMES.put("petroleo", "#0E7490");
        NOMES.put("azul marinho", "#1E3A8A");
        NOMES.put("marinho", "#1E3A8A");
        NOMES.put("azul", "#1D4ED8");
        NOMES.put("turquesa", "#0F766E");
        NOMES.put("verde", "#15803D");
        NOMES.put("vermelho", "#B91C1C");
        NOMES.put("bordo", "#7F1D1D");
        NOMES.put("roxo", "#6D28D9");
        NOMES.put("rosa", "#BE185D");
        NOMES.put("laranja", "#C2410C");
        NOMES.put("dourado", "#A16207");
        NOMES.put("amarelo", "#CA8A04");
        NOMES.put("marrom", "#78350F");
        NOMES.put("grafite", "#1F2937");
        NOMES.put("preto", "#111827");
        NOMES.put("cinza", "#4B5563");
    }

    private Cores() {
    }

    /** Devolve o código "#RRGGBB" em maiúsculas. */
    public static String hex(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException("Diga uma cor.");
        }
        String limpo = texto.strip();
        String semHash = limpo.startsWith("#") ? limpo.substring(1) : limpo;
        if (semHash.matches("(?i)[0-9a-f]{6}") && (limpo.startsWith("#") || semHash.matches(".*\\d.*"))) {
            return "#" + semHash.toUpperCase(Locale.ROOT);
        }
        if (semHash.matches("(?i)[0-9a-f]{3}") && limpo.startsWith("#")) {
            StringBuilder r = new StringBuilder("#");
            for (char c : semHash.toCharArray()) {
                r.append(c).append(c);
            }
            return r.toString().toUpperCase(Locale.ROOT);
        }
        String nome = Textos.normalizar(limpo).replaceAll("\\b(cor|da|de|o|a|um|uma|tom)\\b", " ").replaceAll("\\s+", " ").strip();
        String achado = NOMES.get(nome);
        if (achado == null) {
            for (Map.Entry<String, String> e : NOMES.entrySet()) {
                if (nome.contains(e.getKey())) {
                    achado = e.getValue();
                    break;
                }
            }
        }
        if (achado == null) {
            throw new IllegalArgumentException("Não conheço a cor \"" + texto + "\". Diga uma destas: " + String.join(", ", opcoes())
                    + " ou um código como #0E7490.");
        }
        return achado;
    }

    public static List<String> opcoes() {
        return List.of("azul-petróleo", "azul", "azul-marinho", "turquesa", "verde", "vermelho", "bordô", "roxo", "rosa", "laranja",
                "dourado", "marrom", "grafite", "cinza");
    }
}
