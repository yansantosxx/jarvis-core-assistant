package com.jarvis.domain.ambiente;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DetectorDeFalaTest {

    private final List<Trecho> trechos = new ArrayList<>();
    private final Clock relogio = Clock.fixed(Instant.parse("2026-10-16T12:00:00Z"), ZoneOffset.UTC);

    private DetectorDeFala detector(double maximo) {
        return new DetectorDeFala(Sinais.TAXA, relogio, maximo, trechos::add);
    }

    /** Alimenta em blocos quebrados (1001 bytes) para exercitar o acúmulo de quadros incompletos. */
    private static void alimentar(DetectorDeFala d, byte[] pcm) {
        int passo = 1001;
        for (int i = 0; i < pcm.length; i += passo) {
            int n = Math.min(passo, pcm.length - i);
            byte[] bloco = new byte[n];
            System.arraycopy(pcm, i, bloco, 0, n);
            d.alimentar(bloco, n);
        }
    }

    @Test
    void recortaUmaFalaNoMeioDoSilencioSemEntregarOSilencio() {
        DetectorDeFala d = detector(20);
        alimentar(d, Sinais.juntar(Sinais.silencio(1), Sinais.voz(150, 2, 0.3), Sinais.silencio(2)));

        assertEquals(1, trechos.size());
        double s = trechos.get(0).segundos();
        assertTrue(s >= 2.0 && s <= 2.8, "duração " + s);
        assertEquals(Sinais.TAXA, trechos.get(0).taxaHz());
    }

    @Test
    void duasFalasSeparadasPorSilencioLongoViramDoisTrechos() {
        DetectorDeFala d = detector(20);
        alimentar(d, Sinais.juntar(Sinais.voz(150, 1.5, 0.3), Sinais.silencio(2), Sinais.voz(200, 1.5, 0.3), Sinais.silencio(2)));

        assertEquals(2, trechos.size());
    }

    @Test
    void pausaCurtaNaoPartaAFala() {
        DetectorDeFala d = detector(20);
        alimentar(d, Sinais.juntar(Sinais.voz(150, 1.5, 0.3), Sinais.silencio(0.4), Sinais.voz(150, 1.5, 0.3), Sinais.silencio(2)));

        assertEquals(1, trechos.size());
        assertTrue(trechos.get(0).segundos() > 3.2);
    }

    @Test
    void barulhosCurtosEDeFundoSaoDescartados() {
        DetectorDeFala d = detector(20);
        alimentar(d, Sinais.juntar(Sinais.silencio(1), Sinais.voz(150, 0.5, 0.3), Sinais.silencio(2),
                Sinais.ruido(3, 0.004, 1), Sinais.silencio(1)));

        assertEquals(0, trechos.size());
    }

    @Test
    void falaMuitoLongaEPartidaNoLimite() {
        DetectorDeFala d = detector(3);
        alimentar(d, Sinais.juntar(Sinais.voz(150, 8, 0.3), Sinais.silencio(2)));

        assertTrue(trechos.size() >= 2, "trechos: " + trechos.size());
        assertTrue(trechos.stream().allMatch(t -> t.segundos() <= 3.1));
    }

    @Test
    void encerrarEntregaAFalaEmAndamento() {
        DetectorDeFala d = detector(20);
        alimentar(d, Sinais.voz(150, 2, 0.3));
        assertEquals(0, trechos.size());

        d.encerrar();

        assertEquals(1, trechos.size());
    }

    @Test
    void descartarJogaForaOQueEstavaEmAndamento() {
        DetectorDeFala d = detector(20);
        alimentar(d, Sinais.voz(150, 2, 0.3));

        d.descartar();
        d.encerrar();

        assertEquals(0, trechos.size());
    }

    @Test
    void oInicioDoTrechoAcompanhaOTempoDecorrido() {
        DetectorDeFala d = detector(20);
        alimentar(d, Sinais.juntar(Sinais.voz(150, 2, 0.3), Sinais.silencio(2)));

        Trecho t = trechos.get(0);
        assertTrue(t.inicio().isBefore(Instant.parse("2026-10-16T12:00:00Z")));
    }
}
