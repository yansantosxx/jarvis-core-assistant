package com.jarvis.domain.ambiente;

import java.util.ArrayList;
import java.util.List;

/**
 * Dá um rótulo provisório ("voz A", "voz B"...) a cada voz diferente da sua que aparece durante
 * esta execução do Jarvis. Os rótulos e as medidas ficam só na memória e somem ao fechar o app;
 * quando o usuário diz quem era, {@link VozesConhecidas} guarda a voz daquela pessoa em disco.
 */
public class AgrupadorDeVozes {

    private static final int MAXIMO = 8;
    private static final double TOLERANCIA_F0 = 0.12;
    private static final double TOLERANCIA_ZCR = 0.04;

    private static final class Grupo {
        final String rotulo;
        double f0;
        double zcr;
        int n = 1;

        Grupo(String rotulo, Caracteristicas c) {
            this.rotulo = rotulo;
            this.f0 = c.f0();
            this.zcr = c.zcr();
        }
    }

    private final List<Grupo> grupos = new ArrayList<>();

    public synchronized String rotuloPara(Caracteristicas c) {
        Grupo melhor = null;
        double menor = Double.MAX_VALUE;
        for (Grupo g : grupos) {
            double dif = Math.abs(c.f0() - g.f0) / g.f0 + Math.abs(c.zcr() - g.zcr);
            boolean parecido = Math.abs(c.f0() - g.f0) / g.f0 <= TOLERANCIA_F0 && Math.abs(c.zcr() - g.zcr) <= TOLERANCIA_ZCR;
            if ((parecido || grupos.size() >= MAXIMO) && dif < menor) {
                menor = dif;
                melhor = g;
            }
        }
        if (melhor == null) {
            melhor = new Grupo("voz " + (char) ('a' + grupos.size()), c);
            grupos.add(melhor);
            return melhor.rotulo;
        }
        melhor.n++;
        melhor.f0 += (c.f0() - melhor.f0) / melhor.n;
        melhor.zcr += (c.zcr() - melhor.zcr) / melhor.n;
        return melhor.rotulo;
    }

    /** Tom e brilho médios de uma voz já agrupada ({f0, zcr}), se o rótulo existir. */
    public synchronized java.util.Optional<double[]> medidasDe(String rotulo) {
        for (Grupo g : grupos) {
            if (g.rotulo.equals(rotulo)) {
                return java.util.Optional.of(new double[]{g.f0, g.zcr});
            }
        }
        return java.util.Optional.empty();
    }

    public synchronized void reiniciar() {
        grupos.clear();
    }
}
