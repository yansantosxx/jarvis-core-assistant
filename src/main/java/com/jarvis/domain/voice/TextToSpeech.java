package com.jarvis.domain.voice;

/**
 * Porta de síntese de fala (Text-to-Speech).
 */
public interface TextToSpeech {

    /**
     * @throws FalhaDeVozException se a chave/voz não estiverem configuradas ou o serviço falhar
     */
    AudioFala sintetizar(String texto);
}
