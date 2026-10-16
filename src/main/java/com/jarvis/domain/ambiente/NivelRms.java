package com.jarvis.domain.ambiente;

/** Volume (RMS, de 0 a 1) de um bloco de PCM de 16 bits little-endian. */
final class NivelRms {

    private NivelRms() {
    }

    static double de(byte[] pcm) {
        int n = pcm.length / 2;
        if (n == 0) {
            return 0;
        }
        double soma = 0;
        for (int i = 0; i < n; i++) {
            double amostra = (short) ((pcm[2 * i] & 0xff) | (pcm[2 * i + 1] << 8)) / 32768.0;
            soma += amostra * amostra;
        }
        return Math.sqrt(soma / n);
    }
}
