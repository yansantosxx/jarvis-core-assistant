package com.jarvis.domain.voice;

import java.nio.file.Path;

/**
 * Porta para ler um arquivo WAV como PCM.
 */
public interface LeitorDeAudio {

    /**
     * @return PCM de 16 bits, mono, little-endian, com a taxa do arquivo
     * @throws FalhaDeVozException se o arquivo não puder ser lido nesse formato
     */
    AudioFala ler(Path arquivoWav);
}
