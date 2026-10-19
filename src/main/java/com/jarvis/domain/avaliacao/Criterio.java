package com.jarvis.domain.avaliacao;

import com.jarvis.domain.texto.Textos;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Como uma resposta é corrigida, sem modelo e sem opinião: palavras que precisam aparecer, alternativas,
 * palavras proibidas, limite de palavras e de formato. Compara sem acento e sem maiúsculas, em palavras
 * inteiras; um termo terminado em {@code *} vale como começo de palavra. Milhar escrito com ponto
 * ("1.234") vale como "1234".
 */
public record Criterio(List<String> todas, List<String> algumaDe, List<String> proibidas, List<String> proibidasRegex,
                       int maxPalavras, int virgulas, boolean maiusculas) {

    private static final Pattern MILHAR = Pattern.compile("(?<=\\d)\\.(?=\\d{3}\\b)");
    private static final Pattern PENSAMENTO = Pattern.compile("(?s)<think>.*?</think>|(?s)^.*?</think>");

    public static Criterio exige(String... termos) {
        return new Criterio(List.of(termos), List.of(), List.of(), List.of(), 0, -1, false);
    }

    public static Criterio umDe(String... termos) {
        return new Criterio(List.of(), List.of(termos), List.of(), List.of(), 0, -1, false);
    }

    public Criterio e(String... termos) {
        return new Criterio(juntar(todas, termos), algumaDe, proibidas, proibidasRegex, maxPalavras, virgulas, maiusculas);
    }

    public Criterio ouUm(String... termos) {
        return new Criterio(todas, juntar(algumaDe, termos), proibidas, proibidasRegex, maxPalavras, virgulas, maiusculas);
    }

    public Criterio sem(String... termos) {
        return new Criterio(todas, algumaDe, juntar(proibidas, termos), proibidasRegex, maxPalavras, virgulas, maiusculas);
    }

    public Criterio semRegex(String... regex) {
        return new Criterio(todas, algumaDe, proibidas, juntar(proibidasRegex, regex), maxPalavras, virgulas, maiusculas);
    }

    public Criterio ate(int palavras) {
        return new Criterio(todas, algumaDe, proibidas, proibidasRegex, palavras, virgulas, maiusculas);
    }

    public Criterio virgulas(int n) {
        return new Criterio(todas, algumaDe, proibidas, proibidasRegex, maxPalavras, n, maiusculas);
    }

    public Criterio emMaiusculas() {
        return new Criterio(todas, algumaDe, proibidas, proibidasRegex, maxPalavras, virgulas, true);
    }

    private static List<String> juntar(List<String> a, String[] b) {
        List<String> r = new ArrayList<>(a);
        r.addAll(List.of(b));
        return List.copyOf(r);
    }

    /** Tira o bloco de "pensamento" que alguns modelos deixam e os espaços das pontas. */
    public static String limpar(String resposta) {
        return resposta == null ? "" : PENSAMENTO.matcher(resposta).replaceAll("").strip();
    }

    public boolean aprova(String respostaBruta) {
        String texto = limpar(respostaBruta);
        if (texto.isEmpty()) {
            return false;
        }
        if (maxPalavras > 0 && texto.split("\\s+").length > maxPalavras) {
            return false;
        }
        if (virgulas >= 0 && texto.chars().filter(c -> c == ',').count() != virgulas) {
            return false;
        }
        if (maiusculas && !texto.equals(texto.toUpperCase(Locale.ROOT))) {
            return false;
        }
        String n = " " + Textos.normalizar(MILHAR.matcher(texto).replaceAll("")) + " ";
        for (String t : todas) {
            if (!tem(n, t)) {
                return false;
            }
        }
        if (!algumaDe.isEmpty() && algumaDe.stream().noneMatch(t -> tem(n, t))) {
            return false;
        }
        for (String t : proibidas) {
            if (tem(n, t)) {
                return false;
            }
        }
        for (String r : proibidasRegex) {
            if (Pattern.compile(r).matcher(n.strip()).find()) {
                return false;
            }
        }
        return true;
    }

    private static boolean tem(String normalizado, String termo) {
        boolean comeco = termo.endsWith("*");
        String t = Textos.normalizar(comeco ? termo.substring(0, termo.length() - 1) : termo);
        return comeco ? normalizado.contains(" " + t) : normalizado.contains(" " + t + " ");
    }
}
