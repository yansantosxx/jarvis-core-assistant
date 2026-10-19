package com.jarvis.domain.voice;

/** Dá voz de máquina a qualquer síntese de fala (Piper, ElevenLabs, voz do Windows). */
public class TextToSpeechRobotico implements TextToSpeech {

    private final TextToSpeech origem;
    private final EfeitoRobotico efeito;
    private final java.util.function.BooleanSupplier ligado;

    public TextToSpeechRobotico(TextToSpeech origem, EfeitoRobotico efeito, java.util.function.BooleanSupplier ligado) {
        this.origem = origem;
        this.efeito = efeito;
        this.ligado = ligado;
    }

    @Override
    public AudioFala sintetizar(String texto) {
        AudioFala fala = origem.sintetizar(texto);
        return ligado.getAsBoolean() ? efeito.aplicar(fala) : fala;
    }
}
