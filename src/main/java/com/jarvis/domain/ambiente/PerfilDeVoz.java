package com.jarvis.domain.ambiente;

/**
 * Como a SUA voz costuma ser (média e variação de f0 e brilho), aprendida sozinha a cada vez que
 * você fala com o Jarvis. São quatro números sobre você mesmo; nada sobre a voz de outras pessoas
 * é guardado. Seguro para uso entre threads.
 */
public final class PerfilDeVoz {

    /** Estado persistível. */
    public record Estado(int amostras, double mediaF0, double variacaoF0, double mediaZcr, double variacaoZcr) {
    }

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
    }

    /** Soma uma fala do usuário ao perfil. Falas com pouca voz de verdade são ignoradas. */
    public synchronized boolean aprender(Caracteristicas c) {
        if (c.fracaoVozeada() < VOZEADA_MINIMA || c.f0() <= 0) {
            return false;
        }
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
        return new Estado(n, mediaF0, n == 0 ? 0 : m2F0 / n, mediaZcr, n == 0 ? 0 : m2Zcr / n);
    }
}
