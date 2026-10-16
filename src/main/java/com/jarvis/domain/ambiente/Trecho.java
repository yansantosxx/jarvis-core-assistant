package com.jarvis.domain.ambiente;

import java.time.Instant;
import java.util.Objects;

/**
 * Um pedaço contínuo de fala captado pelo microfone: PCM de 16 bits, mono, little-endian.
 * Existe só na memória; nunca é gravado em disco (exceto o WAV temporário da transcrição, apagado em seguida).
 */
public record Trecho(byte[] pcm, int taxaHz, Instant inicio) {

    public Trecho {
        Objects.requireNonNull(pcm, "pcm");
        Objects.requireNonNull(inicio, "inicio");
        if (taxaHz <= 0) {
            throw new IllegalArgumentException("Taxa inválida: " + taxaHz);
        }
    }

    public double segundos() {
        return pcm.length / 2.0 / taxaHz;
    }

    @Override
    public String toString() {
        return "Trecho[bytes=" + pcm.length + ", taxaHz=" + taxaHz + ", inicio=" + inicio + "]";
    }
}
