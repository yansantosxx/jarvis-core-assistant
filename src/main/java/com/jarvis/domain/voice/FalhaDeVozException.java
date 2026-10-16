package com.jarvis.domain.voice;

/**
 * Falha em qualquer etapa do pipeline de voz (microfone, transcrição, síntese ou reprodução).
 */
public class FalhaDeVozException extends RuntimeException {

    public FalhaDeVozException(String mensagem) {
        super(mensagem);
    }

    public FalhaDeVozException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
