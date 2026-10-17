package com.jarvis.domain.ambiente;

/**
 * Medidas simples de uma fala: tom fundamental (f0, em Hz), "brilho" (taxa de cruzamentos de
 * zero), volume, a fração dos quadros com voz de verdade e o "timbre": a forma do espectro em 8
 * faixas de frequência (logaritmo da energia, sem o volume), que distingue vozes de mesmo tom.
 * Não dá para reconstruir a voz a partir disso; servem só para distinguir pessoas.
 *
 * @param timbre 8 números ou {@code null} quando não foi medido
 */
public record Caracteristicas(double f0, double zcr, double rms, double fracaoVozeada, double[] timbre) {

    public Caracteristicas(double f0, double zcr, double rms, double fracaoVozeada) {
        this(f0, zcr, rms, fracaoVozeada, null);
    }

    /** Distância (RMS) entre dois timbres; negativa se algum não foi medido. */
    public static double distanciaDeTimbre(double[] a, double[] b) {
        if (a == null || b == null || a.length != b.length || a.length == 0) {
            return -1;
        }
        double soma = 0;
        for (int i = 0; i < a.length; i++) {
            double d = a[i] - b[i];
            soma += d * d;
        }
        return Math.sqrt(soma / a.length);
    }
}
