package com.jarvis.domain.texto;

import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Operações exatas sobre texto (inverter, soletrar, contar, ordenar). Um modelo de linguagem enxerga
 * pedaços de palavra, não letras, e erra nisso; aqui o resultado é calculado e não adivinhado.
 */
public final class OperacoesDeTexto {

    /** Texto maior que isto é recusado: nenhuma pergunta falada precisa de mais. */
    public static final int MAXIMO_DE_CARACTERES = 20_000;

    /** Os números de um texto. */
    public record Estatisticas(int caracteres, int caracteresSemEspacos, int letras, int palavras, int frases, int linhas) {
    }

    private OperacoesDeTexto() {
    }

    /** "cachorro" vira "orrohcac"; mantém acentos e pares de caracteres especiais inteiros. */
    public static String inverter(String texto) {
        return new StringBuilder(validar(texto)).reverse().toString();
    }

    /** "casa" vira "c-a-s-a"; o espaço entre palavras fica como espaço. */
    public static String soletrar(String texto) {
        String t = validar(texto);
        StringBuilder saida = new StringBuilder();
        boolean primeiroDaPalavra = true;
        for (int i = 0; i < t.length(); ) {
            int c = t.codePointAt(i);
            i += Character.charCount(c);
            if (Character.isWhitespace(c)) {
                if (saida.length() > 0 && saida.charAt(saida.length() - 1) != ' ') {
                    saida.append(' ');
                }
                primeiroDaPalavra = true;
                continue;
            }
            if (!primeiroDaPalavra) {
                saida.append('-');
            }
            saida.appendCodePoint(c);
            primeiroDaPalavra = false;
        }
        return saida.toString().strip();
    }

    /** Quantas vezes a letra aparece, sem diferenciar maiúsculas nem acentos ("a" conta "A", "á" e "ã"). */
    public static int contarLetra(String texto, String letra) {
        String t = comparavel(validar(texto));
        String l = comparavel(letra == null ? "" : letra.strip());
        if (l.isEmpty()) {
            throw new IllegalArgumentException("Diga qual letra devo contar.");
        }
        int alvo = l.codePointAt(0);
        int total = 0;
        for (int i = 0; i < t.length(); ) {
            int c = t.codePointAt(i);
            i += Character.charCount(c);
            if (c == alvo) {
                total++;
            }
        }
        return total;
    }

    public static Estatisticas estatisticas(String texto) {
        String t = validar(texto);
        int semEspacos = 0;
        int letras = 0;
        for (int i = 0; i < t.length(); ) {
            int c = t.codePointAt(i);
            i += Character.charCount(c);
            if (!Character.isWhitespace(c)) {
                semEspacos++;
            }
            if (Character.isLetter(c)) {
                letras++;
            }
        }
        int palavras = t.isBlank() ? 0 : t.strip().split("\\s+").length;
        int frases = (int) Arrays.stream(t.split("[.!?]+")).filter(s -> !s.isBlank()).count();
        int linhas = t.isBlank() ? 0 : t.strip().split("\\R").length;
        return new Estatisticas(t.codePointCount(0, t.length()), semEspacos, letras, palavras, frases, linhas);
    }

    /** As palavras em ordem alfabética do português (ignora maiúsculas e acentos). */
    public static List<String> ordenarPalavras(String texto, boolean decrescente) {
        String t = validar(texto).strip();
        List<String> palavras = new ArrayList<>(t.isEmpty() ? List.of() : Arrays.asList(t.split("[\\s,;]+")));
        Collator ordem = Collator.getInstance(Locale.forLanguageTag("pt-BR"));
        ordem.setStrength(Collator.PRIMARY);
        Comparator<Object> comparador = decrescente ? ordem.reversed() : ordem;
        palavras.sort(comparador);
        return palavras;
    }

    /** Lê igual de trás para frente, ignorando espaços, pontuação, maiúsculas e acentos. */
    public static boolean palindromo(String texto) {
        String letras = Textos.normalizar(validar(texto)).replace(" ", "");
        if (letras.isEmpty()) {
            throw new IllegalArgumentException("Não há letras para verificar.");
        }
        return new StringBuilder(letras).reverse().toString().equals(letras);
    }

    private static String comparavel(String texto) {
        return Normalizer.normalize(Textos.semAcento(texto), Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
    }

    private static String validar(String texto) {
        if (texto == null || texto.isEmpty()) {
            throw new IllegalArgumentException("Faltou o texto.");
        }
        if (texto.length() > MAXIMO_DE_CARACTERES) {
            throw new IllegalArgumentException("O texto é grande demais (" + texto.length() + " caracteres; o máximo é " + MAXIMO_DE_CARACTERES + ").");
        }
        return Normalizer.normalize(texto, Normalizer.Form.NFC);
    }
}
