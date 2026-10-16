package com.jarvis.infrastructure.voice.audio;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NivelDeAudioTest {

    private static byte[] onda(int amostras, double amplitude) {
        byte[] pcm = new byte[amostras * 2];
        for (int i = 0; i < amostras; i++) {
            short v = (short) Math.round(Math.sin(i * 0.3) * amplitude * 32767);
            pcm[2 * i] = (byte) (v & 0xFF);
            pcm[2 * i + 1] = (byte) ((v >> 8) & 0xFF);
        }
        return pcm;
    }

    @Test
    void silencioTemNivelZero() {
        assertEquals(0.0, NivelDeAudio.rms(new byte[2048], 0, 2048), 0.0001);
    }

    @Test
    void blocoVazioNaoQuebra() {
        assertEquals(0.0, NivelDeAudio.rms(new byte[0], 0, 0), 0.0001);
        assertEquals(0.0, NivelDeAudio.rms(new byte[4], 0, 1), 0.0001);
    }

    @Test
    void volumeMaiorDaNivelMaiorENuncaPassaDeUm() {
        double baixo = NivelDeAudio.rms(onda(1024, 0.02), 0, 2048);
        double medio = NivelDeAudio.rms(onda(1024, 0.1), 0, 2048);
        double alto = NivelDeAudio.rms(onda(1024, 1.0), 0, 2048);

        assertTrue(baixo > 0 && baixo < medio, "baixo=" + baixo + " medio=" + medio);
        assertTrue(medio < alto, "medio=" + medio + " alto=" + alto);
        assertTrue(alto <= 1.0);
    }
}
