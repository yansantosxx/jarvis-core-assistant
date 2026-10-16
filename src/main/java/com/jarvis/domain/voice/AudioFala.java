package com.jarvis.domain.voice;

import java.util.Objects;

/**
 * Áudio sintetizado: PCM de 16 bits, mono, little-endian, na taxa informada.
 */
public record AudioFala(byte[] pcm, int taxaDeAmostragemHz) {

    public AudioFala {
        Objects.requireNonNull(pcm, "pcm");
        if (pcm.length == 0) {
            throw new IllegalArgumentException("O áudio sintetizado está vazio.");
        }
        if (taxaDeAmostragemHz <= 0) {
            throw new IllegalArgumentException("Taxa de amostragem inválida: " + taxaDeAmostragemHz);
        }
    }

    @Override
    public String toString() {
        return "AudioFala[bytes=" + pcm.length + ", taxaDeAmostragemHz=" + taxaDeAmostragemHz + "]";
    }
}
