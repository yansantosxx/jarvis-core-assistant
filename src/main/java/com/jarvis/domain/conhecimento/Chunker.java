package com.jarvis.domain.conhecimento;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Divide um texto em trechos de até {@code tamanho} caracteres, respeitando frases e parágrafos
 * e repetindo o final de cada trecho no começo do próximo (sobreposição), para que uma ideia
 * cortada ao meio ainda apareça inteira em algum trecho.
 */
public final class Chunker {

    private static final Pattern PARAGRAFOS = Pattern.compile("\\n\\s*\\n");
    private static final Pattern FRASES = Pattern.compile("(?<=[.!?])\\s+|\\n");

    private Chunker() {
    }

    public static List<String> dividir(String texto, int tamanho, int sobreposicao) {
        if (tamanho < 50) {
            throw new IllegalArgumentException("O tamanho do trecho deve ser de pelo menos 50 caracteres.");
        }
        if (sobreposicao < 0 || sobreposicao >= tamanho / 2) {
            throw new IllegalArgumentException("A sobreposição deve ficar entre 0 e metade do tamanho do trecho.");
        }
        List<String> unidades = unidades(texto == null ? "" : texto.replace("\r\n", "\n").replace('\r', '\n'), tamanho);
        List<String> trechos = new ArrayList<>();
        List<String> atual = new ArrayList<>();
        int tamanhoAtual = 0;
        for (String unidade : unidades) {
            int custo = unidade.length() + (atual.isEmpty() ? 0 : 1);
            if (!atual.isEmpty() && tamanhoAtual + custo > tamanho) {
                trechos.add(String.join(" ", atual));
                atual = cauda(atual, sobreposicao, unidade.length(), tamanho);
                tamanhoAtual = comprimento(atual);
                custo = unidade.length() + (atual.isEmpty() ? 0 : 1);
            }
            atual.add(unidade);
            tamanhoAtual += custo;
        }
        if (!atual.isEmpty()) {
            trechos.add(String.join(" ", atual));
        }
        return trechos;
    }

    /** Frases de cada parágrafo, cada uma com no máximo {@code tamanho} caracteres. */
    private static List<String> unidades(String texto, int tamanho) {
        List<String> unidades = new ArrayList<>();
        for (String paragrafo : PARAGRAFOS.split(texto)) {
            for (String frase : FRASES.split(paragrafo)) {
                String limpa = frase.strip().replaceAll("\\s+", " ");
                if (limpa.isEmpty()) {
                    continue;
                }
                while (limpa.length() > tamanho) {
                    int corte = limpa.lastIndexOf(' ', tamanho);
                    if (corte < tamanho / 2) {
                        corte = tamanho;
                    }
                    unidades.add(limpa.substring(0, corte).strip());
                    limpa = limpa.substring(corte).strip();
                }
                if (!limpa.isEmpty()) {
                    unidades.add(limpa);
                }
            }
        }
        return unidades;
    }

    /** Últimas unidades do trecho que cabem na sobreposição e deixam espaço para a próxima. */
    private static List<String> cauda(List<String> unidades, int sobreposicao, int proxima, int tamanho) {
        List<String> cauda = new ArrayList<>();
        int total = 0;
        for (int i = unidades.size() - 1; i >= 0; i--) {
            int custo = unidades.get(i).length() + (cauda.isEmpty() ? 0 : 1);
            if (total + custo > sobreposicao || total + custo + 1 + proxima > tamanho) {
                break;
            }
            cauda.add(0, unidades.get(i));
            total += custo;
        }
        return cauda;
    }

    private static int comprimento(List<String> unidades) {
        int total = 0;
        for (String unidade : unidades) {
            total += unidade.length() + 1;
        }
        return Math.max(0, total - 1);
    }
}
