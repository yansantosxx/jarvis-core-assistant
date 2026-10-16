package com.jarvis.domain.voice;

/**
 * Porta de reprodução de áudio nas caixas de som.
 */
public interface AudioPlayer {

    /** Toca o áudio e só retorna quando termina (ou quando {@link #parar()} é chamado). */
    void reproduzir(AudioFala audio);

    /** Interrompe a reprodução em andamento, se houver. */
    void parar();

    /** Volume atual da fala, de 0 (silêncio) a 1. Alimenta o plasma da interface. */
    default double nivel() {
        return 0;
    }
}
