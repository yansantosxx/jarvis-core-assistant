package com.jarvis.domain.ambiente;

/**
 * Decide se uma fala é do usuário ou de outra pessoa comparando-a com o {@link PerfilDeVoz}.
 * É uma estimativa por tom e brilho: vozes parecidas com a sua podem ser tomadas por você, e a
 * dúvida vira {@link Falante#INDETERMINADO} (que o Jarvis não transcreve).
 */
public final class ClassificadorDeFalante {

    static final double LIMITE_USUARIO = 1.5;
    static final double LIMITE_OUTRO = 2.5;

    private ClassificadorDeFalante() {
    }

    public static Falante classificar(Caracteristicas c, PerfilDeVoz perfil) {
        if (!perfil.calibrado() || c.fracaoVozeada() < 0.3) {
            return Falante.INDETERMINADO;
        }
        double distancia = distancia(c, perfil);
        if (distancia <= LIMITE_USUARIO) {
            return Falante.USUARIO;
        }
        return distancia >= LIMITE_OUTRO ? Falante.OUTRO : Falante.INDETERMINADO;
    }

    /** Distância (em desvios, mais ou menos) entre a fala e a voz do usuário. */
    public static double distancia(Caracteristicas c, PerfilDeVoz perfil) {
        double zF0 = Math.abs(c.f0() - perfil.mediaF0()) / perfil.desvioF0();
        double zZcr = Math.abs(c.zcr() - perfil.mediaZcr()) / perfil.desvioZcr();
        double soma = zF0 * zF0 + 0.5 * zZcr * zZcr;
        double peso = 1.5;
        double dt = perfil.distanciaTimbre(c.timbre());
        if (dt >= 0) {                                    // o timbre separa vozes de mesmo tom
            double zT = dt / perfil.desvioTimbre();
            soma += zT * zT;
            peso += 1.0;
        }
        return Math.sqrt(soma * 1.5 / peso);
    }
}
