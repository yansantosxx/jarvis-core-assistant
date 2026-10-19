package com.jarvis.domain.ambiente;

import java.io.ByteArrayOutputStream;
import java.util.Random;

/** Gera áudio sintético (PCM 16 bits mono little-endian) para os testes. */
final class Sinais {

    static final int TAXA = 16000;

    private Sinais() {
    }

    /** Sinal "vozeado": fundamental e 7 harmônicos com amplitude 1/h, normalizado para o pico pedido. */
    static byte[] voz(double f0, double segundos, double pico) {
        int n = (int) (segundos * TAXA);
        double[] x = new double[n];
        double max = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / TAXA;
            double v = 0;
            for (int h = 1; h <= 8; h++) {
                v += Math.sin(2 * Math.PI * f0 * h * t) / h;
            }
            x[i] = v;
            max = Math.max(max, Math.abs(v));
        }
        return pcm(x, pico / max);
    }

    static byte[] silencio(double segundos) {
        return new byte[(int) (segundos * TAXA) * 2];
    }

    /** Ruído branco pseudoaleatório (sem altura definida). */
    static byte[] ruido(double segundos, double pico, long semente) {
        Random r = new Random(semente);
        int n = (int) (segundos * TAXA);
        double[] x = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = r.nextDouble() * 2 - 1;
        }
        return pcm(x, pico);
    }

    static byte[] juntar(byte[]... partes) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        for (byte[] p : partes) {
            saida.write(p, 0, p.length);
        }
        return saida.toByteArray();
    }

    private static byte[] pcm(double[] x, double ganho) {
        byte[] pcm = new byte[x.length * 2];
        for (int i = 0; i < x.length; i++) {
            short s = (short) Math.round(Math.max(-1, Math.min(1, x[i] * ganho)) * 32767);
            pcm[2 * i] = (byte) (s & 0xff);
            pcm[2 * i + 1] = (byte) ((s >> 8) & 0xff);
        }
        return pcm;
    }
}
