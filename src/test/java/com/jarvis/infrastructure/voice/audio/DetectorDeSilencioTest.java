package com.jarvis.infrastructure.voice.audio;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DetectorDeSilencioTest {

    private static boolean passar(DetectorDeSilencio d, double nivel, int ms) {
        boolean terminou = false;
        for (int t = 0; t < ms; t += 100) {
            terminou |= d.alimentar(nivel, 100);
        }
        return terminou;
    }

    @Test
    void silencioAntesDeQualquerFalaNuncaTermina() {
        DetectorDeSilencio d = new DetectorDeSilencio(3000);

        assertFalse(passar(d, 0.01, 20_000));
    }

    @Test
    void terminaDepoisDeTresSegundosDeSilencioSoDepoisDeFalar() {
        DetectorDeSilencio d = new DetectorDeSilencio(3000);

        assertFalse(passar(d, 0.01, 500));
        assertFalse(passar(d, 0.5, 2000));      // falando
        assertFalse(passar(d, 0.01, 2800));     // pausa curta: ainda não
        assertTrue(passar(d, 0.01, 400));       // passou de 3 s
    }

    @Test
    void falarDeNovoZeraAContagem() {
        DetectorDeSilencio d = new DetectorDeSilencio(3000);
        passar(d, 0.5, 1000);

        assertFalse(passar(d, 0.01, 2500));
        assertFalse(passar(d, 0.5, 200));       // voltou a falar
        assertFalse(passar(d, 0.01, 2500));
        assertTrue(passar(d, 0.01, 600));
    }

    @Test
    void ruidoDeFundoConstanteContaComoSilencio() {
        DetectorDeSilencio d = new DetectorDeSilencio(3000);
        passar(d, 0.08, 300);                   // ventilador: 0,08 vira o "ruído"
        assertFalse(passar(d, 0.6, 1000));

        assertTrue(passar(d, 0.08, 3500));
    }
}
