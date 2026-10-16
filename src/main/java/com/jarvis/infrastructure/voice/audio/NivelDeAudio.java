package com.jarvis.infrastructure.voice.audio;

/**
 * Calcula o volume (RMS normalizado, 0..1) de um bloco de PCM 16 bits little-endian.
 */
public final class NivelDeAudio {

    /** Ganho que leva fala normal (RMS ~ 0,1 da escala) perto de 0,6-0,8. */
    private static final double GANHO = 6.0;

    private NivelDeAudio() {
    }

    public static double rms(byte[] pcm, int deslocamento, int tamanho) {
        int amostras = tamanho / 2;
        if (amostras <= 0) {
            return 0;
        }
        double soma = 0;
        for (int i = 0; i < amostras; i++) {
            int baixo = pcm[deslocamento + 2 * i] & 0xFF;
            int alto = pcm[deslocamento + 2 * i + 1];
            double v = ((alto << 8) | baixo) / 32768.0;
            soma += v * v;
        }
        return Math.min(1.0, Math.sqrt(soma / amostras) * GANHO);
    }
}
