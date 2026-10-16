package com.jarvis.domain.voice;

/**
 * Porta de reprodução de áudio nas caixas de som.
 */
public interface AudioPlayer {

    /** Toca o áudio e só retorna quando termina (ou quando {@link #parar()} é chamado). */
    void reproduzir(AudioFala audio);

    /** Interrompe a reprodução em andamento, se houver. */
    void parar();
}
