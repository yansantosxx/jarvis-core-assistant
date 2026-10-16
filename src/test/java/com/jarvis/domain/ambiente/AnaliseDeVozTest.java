package com.jarvis.domain.ambiente;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnaliseDeVozTest {

    private static Caracteristicas analisar(double f0) {
        return AnalisadorDeVoz.analisar(Sinais.voz(f0, 1.5, 0.3), Sinais.TAXA).orElseThrow();
    }

    @Test
    void estimaOTomFundamentalDeVozesGraveEAguda() {
        assertEquals(110, analisar(110).f0(), 110 * 0.04);
        assertEquals(180, analisar(180).f0(), 180 * 0.04);
        assertEquals(250, analisar(250).f0(), 250 * 0.04);
    }

    @Test
    void naoConfundeComAOitavaDeBaixo() {
        double f0 = analisar(200).f0();
        assertTrue(f0 > 180 && f0 < 220, "f0 foi " + f0);
    }

    @Test
    void trechoDeVozTemFracaoVozeadaAltaEVolumeCoerente() {
        Caracteristicas c = analisar(150);
        assertTrue(c.fracaoVozeada() > 0.9, "fração " + c.fracaoVozeada());
        assertTrue(c.rms() > 0.05 && c.rms() < 0.3);
        assertTrue(c.zcr() > 0 && c.zcr() < 0.5);
    }

    @Test
    void silencioETrechoCurtoNaoTemCaracteristicas() {
        assertFalse(AnalisadorDeVoz.analisar(Sinais.silencio(2), Sinais.TAXA).isPresent());
        assertFalse(AnalisadorDeVoz.analisar(Sinais.voz(150, 0.05, 0.3), Sinais.TAXA).isPresent());
        assertFalse(AnalisadorDeVoz.analisar(new byte[0], Sinais.TAXA).isPresent());
    }

    @Test
    void ruidoSemAlturaNaoViraVoz() {
        Optional<Caracteristicas> c = AnalisadorDeVoz.analisar(Sinais.ruido(2, 0.3, 42), Sinais.TAXA);
        assertTrue(c.isEmpty() || c.get().fracaoVozeada() < 0.3, "ruído não deveria parecer voz: " + c);
    }

    @Test
    void vozComSilencioNoMeioIgnoraOSilencio() {
        byte[] pcm = Sinais.juntar(Sinais.voz(130, 1, 0.3), Sinais.silencio(1), Sinais.voz(130, 1, 0.3));
        Caracteristicas c = AnalisadorDeVoz.analisar(pcm, Sinais.TAXA).orElseThrow();
        assertEquals(130, c.f0(), 6);
        assertTrue(c.fracaoVozeada() > 0.9);
    }

    // --- perfil e classificação -----------------------------------------------------------

    private static PerfilDeVoz perfilCom(double f0, int vezes) {
        PerfilDeVoz perfil = new PerfilDeVoz();
        for (int i = 0; i < vezes; i++) {
            perfil.aprender(new Caracteristicas(f0 + (i % 3 - 1) * 2, 0.10, 0.1, 0.9));
        }
        return perfil;
    }

    @Test
    void perfilSoFicaCalibradoDepoisDeCincoFalasEIgnoraFalasSemVoz() {
        PerfilDeVoz perfil = new PerfilDeVoz();
        for (int i = 0; i < 4; i++) {
            assertTrue(perfil.aprender(new Caracteristicas(120, 0.1, 0.1, 0.9)));
        }
        assertFalse(perfil.calibrado());
        assertFalse(perfil.aprender(new Caracteristicas(300, 0.1, 0.1, 0.1)), "pouca voz não ensina nada");
        assertEquals(4, perfil.amostras());
        perfil.aprender(new Caracteristicas(120, 0.1, 0.1, 0.9));
        assertTrue(perfil.calibrado());
        assertEquals(120, perfil.mediaF0(), 0.001);
        assertTrue(perfil.desvioF0() >= 12, "o desvio nunca fica menor que o mínimo");
    }

    @Test
    void perfilSobreviveAGravarELer() {
        PerfilDeVoz original = perfilCom(125, 20);
        PerfilDeVoz copia = new PerfilDeVoz(original.exportar());

        assertEquals(original.amostras(), copia.amostras());
        assertEquals(original.mediaF0(), copia.mediaF0(), 1e-9);
        assertEquals(original.desvioF0(), copia.desvioF0(), 1e-9);
        assertEquals(original.mediaZcr(), copia.mediaZcr(), 1e-9);
    }

    @Test
    void perfilContinuaAprendendoDepoisDeMuitasAmostrasSemExplodir() {
        PerfilDeVoz perfil = perfilCom(120, 300);
        for (int i = 0; i < 400; i++) {
            perfil.aprender(new Caracteristicas(140, 0.1, 0.1, 0.9));
        }
        assertTrue(perfil.mediaF0() > 130 && perfil.mediaF0() <= 140, "média " + perfil.mediaF0());
        assertTrue(Double.isFinite(perfil.desvioF0()));
    }

    @Test
    void classificaUsuarioOutroEDuvida() {
        PerfilDeVoz perfil = perfilCom(120, 10);

        assertEquals(Falante.USUARIO, ClassificadorDeFalante.classificar(new Caracteristicas(122, 0.10, 0.1, 0.9), perfil));
        assertEquals(Falante.OUTRO, ClassificadorDeFalante.classificar(new Caracteristicas(210, 0.10, 0.1, 0.9), perfil));
        assertEquals(Falante.OUTRO, ClassificadorDeFalante.classificar(new Caracteristicas(70, 0.10, 0.1, 0.9), perfil));
        assertEquals(Falante.INDETERMINADO, ClassificadorDeFalante.classificar(new Caracteristicas(145, 0.10, 0.1, 0.9), perfil));
    }

    @Test
    void semCalibragemOuSemVozDeVerdadeNaoArriscaPalpite() {
        assertEquals(Falante.INDETERMINADO, ClassificadorDeFalante.classificar(new Caracteristicas(210, 0.1, 0.1, 0.9), new PerfilDeVoz()));
        assertEquals(Falante.INDETERMINADO, ClassificadorDeFalante.classificar(new Caracteristicas(210, 0.1, 0.1, 0.1), perfilCom(120, 10)));
    }

    @Test
    void brilhoMuitoDiferenteTambemAfastaDoUsuario() {
        PerfilDeVoz perfil = perfilCom(120, 10);
        assertEquals(Falante.OUTRO, ClassificadorDeFalante.classificar(new Caracteristicas(120, 0.30, 0.1, 0.9), perfil));
    }

    @Test
    void classificaVozesSinteticasDeVerdade() {
        PerfilDeVoz perfil = new PerfilDeVoz();
        for (int i = 0; i < 6; i++) {
            perfil.aprender(analisar(115));
        }
        assertEquals(Falante.USUARIO, ClassificadorDeFalante.classificar(analisar(118), perfil));
        assertEquals(Falante.OUTRO, ClassificadorDeFalante.classificar(analisar(220), perfil));
    }

    // --- agrupador ------------------------------------------------------------------------

    @Test
    void agrupadorDaORotuloIgualParaVozesParecidasEOutroParaDiferentes() {
        AgrupadorDeVozes agrupador = new AgrupadorDeVozes();

        String a1 = agrupador.rotuloPara(new Caracteristicas(210, 0.12, 0.1, 0.9));
        String a2 = agrupador.rotuloPara(new Caracteristicas(215, 0.13, 0.1, 0.9));
        String b = agrupador.rotuloPara(new Caracteristicas(90, 0.08, 0.1, 0.9));
        String a3 = agrupador.rotuloPara(new Caracteristicas(208, 0.12, 0.1, 0.9));

        assertEquals("voz a", a1);
        assertEquals(a1, a2);
        assertEquals("voz b", b);
        assertEquals(a1, a3);
        agrupador.reiniciar();
        assertEquals("voz a", agrupador.rotuloPara(new Caracteristicas(90, 0.08, 0.1, 0.9)));
    }

    @Test
    void agrupadorNaoPassaDeOitoRotulos() {
        AgrupadorDeVozes agrupador = new AgrupadorDeVozes();
        String ultimo = "";
        for (int i = 0; i < 20; i++) {
            ultimo = agrupador.rotuloPara(new Caracteristicas(70 + i * 20, 0.05 + i * 0.01, 0.1, 0.9));
        }
        assertTrue(ultimo.compareTo("voz h") <= 0, "rótulo " + ultimo);
    }
}
