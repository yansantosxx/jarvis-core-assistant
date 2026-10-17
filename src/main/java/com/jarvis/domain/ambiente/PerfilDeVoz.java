package com.jarvis.domain.ambiente;

/**
 * Como a SUA voz costuma ser (média e variação de f0 e brilho), aprendida sozinha a cada vez que
 * você fala com o Jarvis. São quatro números sobre você mesmo; nada sobre a voz de outras pessoas
 * é guardado. Seguro para uso entre threads.
 */
public final class PerfilDeVoz {

    /** Estado persistível. */
    public record Estado(int amostras, double mediaF0, double variacaoF0, double mediaZcr, double variacaoZcr,
                         double[] timbre, int amostrasTimbre, double variacaoTimbre) {

        public Estado(int amostras, double mediaF0, double variacaoF0, double mediaZcr, double variacaoZcr) {
            this(amostras, mediaF0, variacaoF0, mediaZcr, variacaoZcr, null, 0, 0);
        }
    }

    private static final double DESVIO_MINIMO_TIMBRE = 0.30; // o mesmo falante varia conforme as palavras ditas
    private static final int AMOSTRAS_MINIMAS_DE_TIMBRE = 3;

    private double[] timbre;
    private int nTimbre;
    private double m2Timbre;

    public static final int AMOSTRAS_PARA_CALIBRAR = 5;
    private static final int JANELA_MAXIMA = 200;
    private static final double DESVIO_MINIMO_F0 = 12;
    private static final double DESVIO_MINIMO_ZCR = 0.02;
    private static final double VOZEADA_MINIMA = 0.3;

    private int n;
    private double mediaF0;
    private double m2F0;
    private double mediaZcr;
    private double m2Zcr;

    public PerfilDeVoz() {
    }

    public PerfilDeVoz(Estado estado) {
        this.n = Math.max(0, estado.amostras());
        this.mediaF0 = estado.mediaF0();
        this.m2F0 = estado.variacaoF0() * n;
        this.mediaZcr = estado.mediaZcr();
        this.m2Zcr = estado.variacaoZcr() * n;
        if (estado.timbre() != null && estado.amostrasTimbre() > 0) {
            this.timbre = estado.timbre().clone();
            this.nTimbre = estado.amostrasTimbre();
            this.m2Timbre = estado.variacaoTimbre() * nTimbre;
        }
    }

    /** Esquece tudo e recomeça a aprender (usado quando o perfil foi misturado com outras vozes). */
    public synchronized void reiniciar() {
        n = 0;
        mediaF0 = 0;
        m2F0 = 0;
        mediaZcr = 0;
        m2Zcr = 0;
        timbre = null;
        nTimbre = 0;
        m2Timbre = 0;
    }

    /** Soma uma fala do usuário ao perfil. Falas com pouca voz de verdade são ignoradas. */
    public synchronized boolean aprender(Caracteristicas c) {
        if (c.fracaoVozeada() < VOZEADA_MINIMA || c.f0() <= 0) {
            return false;
        }
        aprenderTimbre(c.timbre());
        if (n < JANELA_MAXIMA) {
            n++;
            double dF0 = c.f0() - mediaF0;
            mediaF0 += dF0 / n;
            m2F0 += dF0 * (c.f0() - mediaF0);
            double dZ = c.zcr() - mediaZcr;
            mediaZcr += dZ / n;
            m2Zcr += dZ * (c.zcr() - mediaZcr);
        } else {
            double alfa = 1.0 / JANELA_MAXIMA;
            double dF0 = c.f0() - mediaF0;
            mediaF0 += alfa * dF0;
            m2F0 = (1 - alfa) * (m2F0 + alfa * dF0 * dF0 * n);
            double dZ = c.zcr() - mediaZcr;
            mediaZcr += alfa * dZ;
            m2Zcr = (1 - alfa) * (m2Zcr + alfa * dZ * dZ * n);
        }
        return true;
    }

    private void aprenderTimbre(double[] t) {
        if (t == null || t.length == 0) {
            return;
        }
        if (timbre == null || timbre.length != t.length) {
            timbre = t.clone();
            nTimbre = 1;
            m2Timbre = 0;
            return;
        }
        double d = Caracteristicas.distanciaDeTimbre(timbre, t);
        boolean cheio = nTimbre >= JANELA_MAXIMA;
        nTimbre = Math.min(nTimbre + 1, JANELA_MAXIMA);
        for (int i = 0; i < timbre.length; i++) {
            timbre[i] += (t[i] - timbre[i]) / nTimbre;
        }
        m2Timbre = cheio ? m2Timbre * (1.0 - 1.0 / JANELA_MAXIMA) + d * d : m2Timbre + d * d;
    }

    /** Distância do timbre dado ao seu timbre médio; negativa se ainda não há timbre suficiente. */
    public synchronized double distanciaTimbre(double[] t) {
        if (timbre == null || nTimbre < AMOSTRAS_MINIMAS_DE_TIMBRE || t == null) {
            return -1;
        }
        return Caracteristicas.distanciaDeTimbre(timbre, t);
    }

    public synchronized double desvioTimbre() {
        return Math.max(nTimbre > 1 ? Math.sqrt(m2Timbre / nTimbre) : 0, DESVIO_MINIMO_TIMBRE);
    }

    public synchronized boolean calibrado() {
        return n >= AMOSTRAS_PARA_CALIBRAR;
    }

    public synchronized int amostras() {
        return n;
    }

    public synchronized double mediaF0() {
        return mediaF0;
    }

    public synchronized double mediaZcr() {
        return mediaZcr;
    }

    public synchronized double desvioF0() {
        return Math.max(n > 1 ? Math.sqrt(m2F0 / n) : 0, DESVIO_MINIMO_F0);
    }

    public synchronized double desvioZcr() {
        return Math.max(n > 1 ? Math.sqrt(m2Zcr / n) : 0, DESVIO_MINIMO_ZCR);
    }

    public synchronized Estado exportar() {
        return new Estado(n, mediaF0, n == 0 ? 0 : m2F0 / n, mediaZcr, n == 0 ? 0 : m2Zcr / n,
                timbre == null ? null : timbre.clone(), nTimbre, nTimbre == 0 ? 0 : m2Timbre / nTimbre);
    }
}
