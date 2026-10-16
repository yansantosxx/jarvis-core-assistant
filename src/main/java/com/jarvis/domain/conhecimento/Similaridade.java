package com.jarvis.domain.conhecimento;

/**
 * Contas com vetores.
 */
public final class Similaridade {

    private Similaridade() {
    }

    /** Devolve uma cópia de tamanho 1 (ou o vetor zerado, se ele já era zero). */
    public static float[] normalizar(float[] vetor) {
        double soma = 0;
        for (float v : vetor) {
            soma += (double) v * v;
        }
        float[] saida = new float[vetor.length];
        if (soma == 0) {
            return saida;
        }
        float norma = (float) Math.sqrt(soma);
        for (int i = 0; i < vetor.length; i++) {
            saida[i] = vetor[i] / norma;
        }
        return saida;
    }

    /** Cosseno entre dois vetores já normalizados (produto escalar), de -1 a 1. */
    public static double cosseno(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length) {
            return 0;
        }
        double soma = 0;
        for (int i = 0; i < a.length; i++) {
            soma += (double) a[i] * b[i];
        }
        return soma;
    }
}
