package com.jarvis.domain.voice;

import java.nio.file.Path;

/**
 * Porta de captura de áudio do microfone.
 */
public interface MicrophoneRecorder {

    /** Abre o microfone e começa a gravar. */
    void iniciar();

    /**
     * Para a gravação e devolve um arquivo WAV temporário. Quem recebe o arquivo é
     * responsável por apagá-lo.
     *
     * @throws FalhaDeVozException se não há gravação em andamento ou se ela foi curta demais
     */
    Path parar();

    /** Interrompe e descarta a gravação, se houver. */
    void cancelar();

    boolean gravando();

    /** Volume atual do microfone, de 0 (silêncio) a 1. Alimenta o plasma da interface. */
    default double nivel() {
        return 0;
    }
}
