package com.jarvis.domain.texto;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Utilitários de texto compartilhados (memória e busca nos documentos): tudo em minúsculas e
 * sem acentos, para "Reunião" e "reuniao" serem a mesma palavra.
 */
public final class Textos {

    private static final Pattern MARCAS = Pattern.compile("\\p{M}");
    private static final Pattern NAO_LETRA_NEM_NUMERO = Pattern.compile("[^a-z0-9]+");

    /** Palavras muito comuns que não ajudam a achar nada. */
    private static final Set<String> IRRELEVANTES = Set.of(
            "que", "com", "para", "por", "uma", "uns", "umas", "dos", "das", "nos", "nas", "mais", "como",
            "mas", "sua", "seu", "suas", "seus", "meu", "minha", "meus", "minhas", "sobre", "tem", "ter",
            "ser", "foi", "era", "ele", "ela", "eles", "elas", "isso", "isto", "esse", "essa", "este", "esta",
            "qual", "quais", "quando", "onde", "quem", "muito", "pouco", "tudo", "todo", "toda", "ate");

    private Textos() {
    }

    public static String semAcento(String texto) {
        if (texto == null) {
            return "";
        }
        return MARCAS.matcher(Normalizer.normalize(texto, Normalizer.Form.NFD)).replaceAll("");
    }

    /** Minúsculas, sem acentos, só letras e números separados por um espaço. */
    public static String normalizar(String texto) {
        String limpo = NAO_LETRA_NEM_NUMERO.matcher(semAcento(texto).toLowerCase(Locale.ROOT)).replaceAll(" ");
        return limpo.trim();
    }

    /** Palavras normalizadas (no singular) com 3 letras ou mais, sem as muito comuns, na ordem do texto. */
    public static List<String> listaDePalavras(String texto) {
        List<String> palavras = new ArrayList<>();
        String normalizado = normalizar(texto);
        if (normalizado.isEmpty()) {
            return palavras;
        }
        for (String palavra : normalizado.split(" ")) {
            if (palavra.length() >= 3 && !IRRELEVANTES.contains(palavra)) {
                palavras.add(radical(palavra));
            }
        }
        return palavras;
    }

    /** Como {@link #listaDePalavras}, sem repetição. */
    public static Set<String> palavras(String texto) {
        return new HashSet<>(listaDePalavras(texto));
    }

    /** Tira o plural mais comum do português: reuniões/reunioes e reunião/reuniao viram a mesma coisa. */
    static String radical(String palavra) {
        int n = palavra.length();
        if (n <= 4) {
            return palavra;
        }
        if (palavra.endsWith("oes") || palavra.endsWith("aes")) {
            return palavra.substring(0, n - 3) + "ao";
        }
        if (palavra.endsWith("eis") || palavra.endsWith("ais")) {
            return palavra.substring(0, n - 2) + "l";
        }
        if (palavra.endsWith("res") || palavra.endsWith("zes") || palavra.endsWith("ses")) {
            return palavra.substring(0, n - 2);
        }
        if (palavra.endsWith("ns")) {
            return palavra.substring(0, n - 2) + "m";
        }
        if (palavra.endsWith("s") && !palavra.endsWith("ss")) {
            return palavra.substring(0, n - 1);
        }
        return palavra;
    }

    /** Parecença entre dois conjuntos de palavras, de 0 (nada em comum) a 1 (iguais). */
    public static double jaccard(Set<String> a, Set<String> b) {
        if (a.isEmpty() && b.isEmpty()) {
            return 1.0;
        }
        if (a.isEmpty() || b.isEmpty()) {
            return 0.0;
        }
        int comuns = 0;
        for (String palavra : a) {
            if (b.contains(palavra)) {
                comuns++;
            }
        }
        return comuns / (double) (a.size() + b.size() - comuns);
    }
}
