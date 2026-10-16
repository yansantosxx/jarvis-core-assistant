package com.jarvis.application.ui.plasma;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlasmaEngineTest {

    private static final int LADO = 128;

    private static PlasmaEngine motor() {
        return new PlasmaEngine(LADO, LADO);
    }

    private static void rodar(PlasmaEngine motor, double segundos) {
        for (double t = 0; t < segundos; t += 1.0 / 30) {
            motor.avancar(1.0 / 30);
        }
    }

    private static int[] quadro(PlasmaEngine motor) {
        int[] pixels = new int[LADO * LADO];
        motor.renderizar(pixels);
        return pixels;
    }

    private static double mediaDoCanal(int[] pixels, int deslocamento) {
        double soma = 0;
        int n = 0;
        for (int p : pixels) {
            if ((p >>> 24) > 0) {
                soma += (p >> deslocamento) & 0xFF;
                n++;
            }
        }
        return n == 0 ? 0 : soma / n;
    }

    private static double brilhoTotal(int[] pixels) {
        double soma = 0;
        for (int p : pixels) {
            soma += p >>> 24;
        }
        return soma;
    }

    /** Centro de massa horizontal da luz, em pixels. */
    private static double centroideX(int[] pixels) {
        double peso = 0;
        double soma = 0;
        for (int i = 0; i < pixels.length; i++) {
            double a = pixels[i] >>> 24;
            peso += a;
            soma += a * (i % LADO);
        }
        return soma / peso;
    }

    @Test
    void aSaidaEhLuzValidaPreMultiplicada() {
        PlasmaEngine motor = motor();
        rodar(motor, 1);

        for (int p : quadro(motor)) {
            int a = p >>> 24;
            int r = (p >> 16) & 0xFF;
            int g = (p >> 8) & 0xFF;
            int b = p & 0xFF;
            assertEquals(Math.max(r, Math.max(g, b)), a);
        }
    }

    @Test
    void oCentroTemLuzEOsCantosFicamTransparentes() {
        PlasmaEngine motor = motor();
        rodar(motor, 1);
        int[] pixels = quadro(motor);

        assertTrue((pixels[(LADO / 2) * LADO + LADO / 2] >>> 24) > 60);
        assertEquals(0, pixels[0] >>> 24);
        assertEquals(0, pixels[LADO * LADO - 1] >>> 24);
    }

    @Test
    void mesmaSequenciaDeEntradasGeraOMesmoQuadro() {
        PlasmaEngine a = motor();
        PlasmaEngine b = motor();
        for (PlasmaEngine m : new PlasmaEngine[]{a, b}) {
            m.definirModo(PlasmaEngine.Modo.PENSANDO);
            m.definirCursor(0.4, -0.2);
            m.definirNivel(0.5);
            m.pulso(0.1, 0.1);
            rodar(m, 1.5);
        }

        assertTrue(Arrays.equals(quadro(a), quadro(b)));
    }

    @Test
    void aAnimacaoMudaComOTempo() {
        PlasmaEngine motor = motor();
        rodar(motor, 1);
        int[] antes = quadro(motor);
        rodar(motor, 0.5);

        assertFalse(Arrays.equals(antes, quadro(motor)));
    }

    @Test
    void ociosoEhAzulEFalandoEhAmbar() {
        PlasmaEngine ocioso = motor();
        ocioso.definirModo(PlasmaEngine.Modo.OCIOSO);
        rodar(ocioso, 2);
        int[] azul = quadro(ocioso);

        PlasmaEngine falando = motor();
        falando.definirModo(PlasmaEngine.Modo.FALANDO);
        rodar(falando, 2);
        int[] ambar = quadro(falando);

        assertTrue(mediaDoCanal(azul, 0) > mediaDoCanal(azul, 16), "ocioso deveria ter mais azul que vermelho");
        assertTrue(mediaDoCanal(ambar, 16) > mediaDoCanal(ambar, 0), "falando deveria ter mais vermelho que azul");
    }

    @Test
    void ouvindoEhEsverdeadoEPensandoEhVioleta() {
        PlasmaEngine ouvindo = motor();
        ouvindo.definirModo(PlasmaEngine.Modo.OUVINDO);
        rodar(ouvindo, 2);
        int[] verde = quadro(ouvindo);

        PlasmaEngine pensando = motor();
        pensando.definirModo(PlasmaEngine.Modo.PENSANDO);
        rodar(pensando, 2);
        int[] violeta = quadro(pensando);

        assertTrue(mediaDoCanal(verde, 8) > mediaDoCanal(verde, 16));
        assertTrue(mediaDoCanal(violeta, 16) > mediaDoCanal(violeta, 8));
    }

    @Test
    void aTransicaoDeCorEhSuaveENaoInstantanea() {
        PlasmaEngine motor = motor();
        rodar(motor, 1);
        double vermelhoAntes = mediaDoCanal(quadro(motor), 16);
        motor.definirModo(PlasmaEngine.Modo.FALANDO);
        motor.avancar(1.0 / 60);
        double vermelhoLogo = mediaDoCanal(quadro(motor), 16);
        rodar(motor, 2);
        double vermelhoDepois = mediaDoCanal(quadro(motor), 16);

        assertTrue(vermelhoLogo - vermelhoAntes < (vermelhoDepois - vermelhoAntes) * 0.5);
        assertTrue(vermelhoDepois > vermelhoAntes + 20);
    }

    @Test
    void vozAltaIluminaMaisQueSilencio() {
        PlasmaEngine mudo = motor();
        PlasmaEngine voz = motor();
        voz.definirNivel(0.9);
        rodar(mudo, 1);
        rodar(voz, 1);

        assertTrue(brilhoTotal(quadro(voz)) > brilhoTotal(quadro(mudo)) * 1.05);
        assertTrue(voz.nivelSuave() > 0.8);
    }

    @Test
    void nivelSobeRapidoEDesceDevagar() {
        PlasmaEngine motor = motor();
        motor.definirNivel(1);
        motor.avancar(0.05);
        double subida = motor.nivelSuave();
        motor.definirNivel(0);
        motor.avancar(0.05);
        double descida = 1 - motor.nivelSuave() / subida;

        assertTrue(subida > 0.8, "subida=" + subida);
        assertTrue(descida < 0.4, "descida=" + descida);
    }

    @Test
    void oPlasmaEhPuxadoParaOCursor() {
        PlasmaEngine semCursor = motor();
        PlasmaEngine direita = motor();
        PlasmaEngine esquerda = motor();
        direita.definirCursor(1.0, 0);
        esquerda.definirCursor(-1.0, 0);
        rodar(semCursor, 1.5);
        rodar(direita, 1.5);
        rodar(esquerda, 1.5);

        double neutro = centroideX(quadro(semCursor));
        assertTrue(centroideX(quadro(direita)) > neutro + 1.0);
        assertTrue(centroideX(quadro(esquerda)) < neutro - 1.0);
    }

    @Test
    void cursorQueSaiDeixaDeInfluenciar() {
        PlasmaEngine motor = motor();
        motor.definirCursor(1.0, 0);
        rodar(motor, 1.5);
        double perto = centroideX(quadro(motor));
        motor.cursorSaiu();
        rodar(motor, 3);

        assertTrue(centroideX(quadro(motor)) < perto - 1.0);
    }

    @Test
    void cliqueSoltaUmaOndaQueSomeSozinha() {
        PlasmaEngine sem = motor();
        PlasmaEngine com = motor();
        com.pulso(0.0, 0.0);
        rodar(sem, 0.4);
        rodar(com, 0.4);

        assertFalse(Arrays.equals(quadro(sem), quadro(com)));

        rodar(sem, 3.5);
        rodar(com, 3.5);
        assertTrue(Arrays.equals(quadro(sem), quadro(com)), "a onda deveria ter sumido depois de alguns segundos");
    }

    @Test
    void variosCliquesNaoEstouramOLimiteDeOndas() {
        PlasmaEngine motor = motor();
        for (int i = 0; i < 20; i++) {
            motor.pulso(i / 20.0, 0);
        }
        rodar(motor, 0.3);

        assertTrue(brilhoTotal(quadro(motor)) > 0);
    }

    @Test
    void tamanhosInvalidosEVetorPequenoSaoRecusados() {
        assertThrows(IllegalArgumentException.class, () -> new PlasmaEngine(4, 4));
        assertThrows(IllegalArgumentException.class, () -> motor().renderizar(new int[10]));
    }

    @Test
    void valoresExtremosDeEntradaNaoGeramLixo() {
        PlasmaEngine motor = motor();
        motor.definirNivel(50);
        motor.definirCursor(1e6, -1e6);
        motor.avancar(100);
        motor.avancar(-5);

        assertTrue(motor.nivelSuave() <= 1.0);
        assertTrue(brilhoTotal(quadro(motor)) >= 0);
    }
}
