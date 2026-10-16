package com.jarvis.domain.voice;

import java.nio.file.Path;

/**
 * Porta de transcrição de fala (Speech-to-Text).
 */
public interface SpeechToText {

    /**
     * Transcreve um arquivo de áudio WAV.
     *
     * @return o texto reconhecido, ou string vazia se nada foi entendido
     * @throws FalhaDeVozException se a chave não estiver configurada ou o serviço falhar
     */
    String transcrever(Path arquivoWav);
}
