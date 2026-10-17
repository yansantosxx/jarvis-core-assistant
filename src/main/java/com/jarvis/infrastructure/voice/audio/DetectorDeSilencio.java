package com.jarvis.infrastructure.voice.audio;

/**
 * Diz quando você terminou de falar: depois de ouvir fala, um certo tempo seguido de silêncio. O
 * "silêncio" é relativo ao ruído do ambiente (o menor nível ouvido, que sobe devagar), para
 * funcionar tanto em sala quieta quanto com ventilador ou TV ao fundo.
 */
final class DetectorDeSilencio {

    private static final double NIVEL_MINIMO_DE_FALA = 0.05;
    private static final double VEZES_O_RUIDO = 2.5;

    private final int silencioParaTerminarMs;
    private double ruido = -1;
    private boolean falou;
    private long silencioMs;

    DetectorDeSilencio(int silencioParaTerminarMs) {
        this.silencioParaTerminarMs = silencioParaTerminarMs;
    }

    /** @return {@code true} quando já falou e ficou em silêncio pelo tempo combinado */
    boolean alimentar(double nivel, long duracaoMs) {
        ruido = ruido < 0 ? nivel : Math.min(ruido * 1.005, nivel);
        boolean fala = nivel > Math.max(NIVEL_MINIMO_DE_FALA, ruido * VEZES_O_RUIDO);
        if (fala) {
            falou = true;
            silencioMs = 0;
            return false;
        }
        if (!falou) {
            return false;
        }
        silencioMs += duracaoMs;
        return silencioMs >= silencioParaTerminarMs;
    }
}
