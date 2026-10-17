package com.jarvis.domain.ambiente;

import java.util.Arrays;
import java.util.Optional;

/**
 * Extrai {@link Caracteristicas} de PCM de 16 bits: quadros de 30 ms a cada 15 ms, silêncio
 * ignorado, f0 por autocorrelação (70 a 400 Hz) e mediana sobre os quadros com voz.
 */
public final class AnalisadorDeVoz {

    private static final double MINIMO_RMS = 0.01;
    private static final double MINIMO_DE_CORRELACAO = 0.3;
    private static final double F0_MINIMO = 70;
    private static final double F0_MAXIMO = 400;
    private static final int MINIMO_DE_QUADROS_VOZEADOS = 5;
    /** Centros das 8 faixas do timbre, em Hz. */
    private static final double[] PONTOS_DA_FAIXA = {0.84, 0.90, 0.96, 1.0, 1.05, 1.11, 1.18};
    static final double[] FAIXAS = {300, 500, 700, 1000, 1400, 2000, 2800, 3800};

    private AnalisadorDeVoz() {
    }

    /** @return vazio se não houver voz suficiente (silêncio, ruído, trecho curto) */
    public static Optional<Caracteristicas> analisar(byte[] pcm, int taxaHz) {
        int n = pcm.length / 2;
        double[] x = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = (short) ((pcm[2 * i] & 0xff) | (pcm[2 * i + 1] << 8)) / 32768.0;
        }
        int quadro = taxaHz * 30 / 1000;
        int passo = taxaHz * 15 / 1000;
        int lagMin = (int) Math.floor(taxaHz / F0_MAXIMO);
        int lagMax = (int) Math.ceil(taxaHz / F0_MINIMO);
        if (n < quadro + lagMax) {
            return Optional.empty();
        }
        double[] f0s = new double[n / passo + 1];
        double[] zcrs = new double[f0s.length];
        double[] rmss = new double[f0s.length];
        double[][] timbres = new double[f0s.length][];
        int vozeados = 0;
        int ativos = 0;
        for (int inicio = 0; inicio + quadro + lagMax <= n; inicio += passo) {
            double energia = 0;
            for (int i = inicio; i < inicio + quadro; i++) {
                energia += x[i] * x[i];
            }
            double rms = Math.sqrt(energia / quadro);
            if (rms < MINIMO_RMS) {
                continue;
            }
            ativos++;
            double[] r = new double[lagMax + 1];
            double rMax = 0;
            for (int lag = lagMin; lag <= lagMax; lag++) {
                double soma = 0;
                for (int i = inicio; i < inicio + quadro; i++) {
                    soma += x[i] * x[i + lag];
                }
                r[lag] = soma / energia;
                rMax = Math.max(rMax, r[lag]);
            }
            if (rMax < MINIMO_DE_CORRELACAO) {
                continue;
            }
            // o menor lag que é pico local e chega perto do máximo evita erro de oitava (f0 pela metade)
            int escolhido = -1;
            for (int lag = lagMin + 1; lag < lagMax; lag++) {
                if (r[lag] >= 0.85 * rMax && r[lag] >= r[lag - 1] && r[lag] >= r[lag + 1]) {
                    escolhido = lag;
                    break;
                }
            }
            if (escolhido < 0) {
                continue;
            }
            int cruzamentos = 0;
            for (int i = inicio + 1; i < inicio + quadro; i++) {
                if ((x[i - 1] >= 0) != (x[i] >= 0)) {
                    cruzamentos++;
                }
            }
            timbres[vozeados] = timbreDoQuadro(x, inicio, quadro, taxaHz);
            f0s[vozeados] = (double) taxaHz / escolhido;
            zcrs[vozeados] = (double) cruzamentos / quadro;
            rmss[vozeados] = rms;
            vozeados++;
        }
        if (vozeados < MINIMO_DE_QUADROS_VOZEADOS) {
            return Optional.empty();
        }
        return Optional.of(new Caracteristicas(mediana(f0s, vozeados), mediana(zcrs, vozeados),
                mediana(rmss, vozeados), (double) vozeados / Math.max(1, ativos), timbreMedio(timbres, vozeados)));
    }

    /** Energia (log, sem o volume) nas 8 faixas, por Goertzel com janela de Hann. */
    private static double[] timbreDoQuadro(double[] x, int inicio, int quadro, int taxaHz) {
        double[] v = new double[FAIXAS.length];
        double media = 0;
        double[] janela = new double[quadro];
        for (int i = 0; i < quadro; i++) {
            janela[i] = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / (quadro - 1));
        }
        for (int b = 0; b < FAIXAS.length; b++) {
            // vários pontos por faixa: a energia da faixa não depende de um harmônico cair exatamente no centro
            double potencia = 0;
            for (double fator : PONTOS_DA_FAIXA) {
                double hz = Math.min(FAIXAS[b] * fator, taxaHz / 2.0 - 100);
                double coef = 2 * Math.cos(2 * Math.PI * hz / taxaHz);
                double s1 = 0;
                double s2 = 0;
                for (int i = 0; i < quadro; i++) {
                    double s0 = x[inicio + i] * janela[i] + coef * s1 - s2;
                    s2 = s1;
                    s1 = s0;
                }
                potencia += s1 * s1 + s2 * s2 - coef * s1 * s2;
            }
            v[b] = 0.5 * Math.log(potencia / PONTOS_DA_FAIXA.length + 1e-12);
            media += v[b];
        }
        media /= FAIXAS.length;
        for (int b = 0; b < v.length; b++) {
            v[b] -= media;
        }
        return v;
    }

    private static double[] timbreMedio(double[][] timbres, int quantos) {
        double[] m = new double[FAIXAS.length];
        for (int i = 0; i < quantos; i++) {
            for (int b = 0; b < m.length; b++) {
                m[b] += timbres[i][b] / quantos;
            }
        }
        return m;
    }

    private static double mediana(double[] valores, int quantos) {
        double[] copia = Arrays.copyOf(valores, quantos);
        Arrays.sort(copia);
        return quantos % 2 == 1 ? copia[quantos / 2] : (copia[quantos / 2 - 1] + copia[quantos / 2]) / 2;
    }
}
