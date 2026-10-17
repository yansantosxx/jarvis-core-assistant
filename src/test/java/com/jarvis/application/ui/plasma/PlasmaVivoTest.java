package com.jarvis.application.ui.plasma;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlasmaVivoTest {

    private static int[] quadro(PlasmaVivo plasma) {
        int[] pixels = new int[plasma.largura() * plasma.altura()];
        plasma.renderizar(pixels);
        return pixels;
    }

    private static double brilhoMedio(int[] pixels) {
        double soma = 0;
        for (int p : pixels) {
            soma += ((p >> 16) & 0xFF) + ((p >> 8) & 0xFF) + (p & 0xFF);
        }
        return soma / pixels.length / 3.0;
    }

    @Test
    void ocupaOQuadroInteiroEmPixelsOpacos() {
        PlasmaVivo plasma = new PlasmaVivo(160, 90);
        plasma.avancar(0.5);
        int[] pixels = quadro(plasma);

        Set<Integer> cores = new HashSet<>();
        for (int p : pixels) {
            assertEquals(0xFF, p >>> 24);
            cores.add(p);
        }
        assertTrue(cores.size() > 500, "esperava um campo rico em cores, havia " + cores.size());
    }

    @Test
    void aMassaFlutuaNoEscuroComPretoEmVoltaELuzNoMeio() {
        PlasmaVivo plasma = new PlasmaVivo(160, 90);
        plasma.avancar(1.0);
        int[] pixels = quadro(plasma);

        int escuros = 0;
        int claros = 0;
        for (int p : pixels) {
            int brilho = (((p >> 16) & 0xFF) + ((p >> 8) & 0xFF) + (p & 0xFF)) / 3;
            if (brilho < 25) {
                escuros++;
            }
            if (brilho > 70) {
                claros++;
            }
        }
        assertTrue(escuros > pixels.length / 5, "devia haver muito preto em volta, escuros=" + escuros);
        assertTrue(claros > pixels.length / 50, "devia haver uma massa iluminada, claros=" + claros);
    }

    @Test
    void omesmoModoMudaDeIntensidadeComAVozSemMudarDeCor() {
        PlasmaVivo calmo = new PlasmaVivo(96, 54);
        PlasmaVivo forte = new PlasmaVivo(96, 54);
        for (int i = 0; i < 40; i++) {
            forte.definirNivel(0.9);
            calmo.avancar(1 / 30.0);
            forte.avancar(1 / 30.0);
        }
        int[] a = quadro(calmo);
        int[] b = quadro(forte);
        double[] ca = mediaRgb(a);
        double[] cb = mediaRgb(b);

        assertTrue(brilhoMedio(b) > brilhoMedio(a), "a voz deve acender");
        assertTrue(ca[2] > ca[0] && cb[2] > cb[0], "continua azul nos dois");
    }

    private static double[] mediaRgb(int[] pixels) {
        double[] m = new double[3];
        for (int p : pixels) {
            m[0] += (p >> 16) & 0xFF;
            m[1] += (p >> 8) & 0xFF;
            m[2] += p & 0xFF;
        }
        return m;
    }

    @Test
    void comOTempoOQuadroMuda() {
        PlasmaVivo plasma = new PlasmaVivo(96, 54);
        int[] antes = quadro(plasma);
        plasma.avancar(0.2);
        int[] depois = quadro(plasma);

        int diferentes = 0;
        for (int i = 0; i < antes.length; i++) {
            if (antes[i] != depois[i]) {
                diferentes++;
            }
        }
        assertTrue(diferentes > antes.length / 2, "o plasma devia se mover, mudaram " + diferentes);
    }

    @Test
    void cadaModoTemSuaCorDominante() {
        PlasmaEngine.Modo[] modos = {PlasmaEngine.Modo.OCIOSO, PlasmaEngine.Modo.OUVINDO,
                PlasmaEngine.Modo.PENSANDO, PlasmaEngine.Modo.FALANDO};
        double[][] media = new double[4][3];
        for (int m = 0; m < modos.length; m++) {
            PlasmaVivo plasma = new PlasmaVivo(96, 54);
            plasma.definirModo(modos[m]);
            for (int i = 0; i < 60; i++) {
                plasma.avancar(1 / 30.0);
            }
            for (int p : quadro(plasma)) {
                media[m][0] += (p >> 16) & 0xFF;
                media[m][1] += (p >> 8) & 0xFF;
                media[m][2] += p & 0xFF;
            }
        }
        assertTrue(media[0][2] > media[0][0], "ocioso: azul");
        assertTrue(media[1][1] > media[1][0], "ouvindo: verde-água");
        assertTrue(media[2][0] > media[2][1] && media[2][2] > media[2][1], "pensando: violeta");
        assertTrue(media[3][0] > media[3][2] * 2, "falando: âmbar");
    }

    @Test
    void aVozAcendeOPlasmaEUmSaltoDeVolumeEstouraUmRespingo() {
        PlasmaVivo calmo = new PlasmaVivo(96, 54);
        PlasmaVivo falando = new PlasmaVivo(96, 54);
        for (int i = 0; i < 30; i++) {
            calmo.avancar(1 / 30.0);
        }
        falando.definirNivel(0.0);
        falando.avancar(1 / 30.0);
        for (int i = 0; i < 29; i++) {
            falando.definirNivel(0.9);
            falando.avancar(1 / 30.0);
        }

        assertTrue(falando.respingosAtivos() >= 1, "esperava um respingo");
        assertEquals(0, calmo.respingosAtivos());
        assertTrue(brilhoMedio(quadro(falando)) > brilhoMedio(quadro(calmo)));
        assertTrue(falando.nivelSuave() > 0.5);
    }

    @Test
    void respingosNuncaPassamDoLimiteEExpiram() {
        PlasmaVivo plasma = new PlasmaVivo(64, 36);
        for (int i = 0; i < 40; i++) {
            plasma.pulso(Math.sin(i), Math.cos(i));
        }
        assertEquals(7, plasma.respingosAtivos());

        for (int i = 0; i < 100; i++) {
            plasma.avancar(0.05);
        }
        assertEquals(0, plasma.respingosAtivos());
    }

    @Test
    void cliqueDeixaMarcaNoQuadro() {
        PlasmaVivo a = new PlasmaVivo(96, 54);
        PlasmaVivo b = new PlasmaVivo(96, 54);
        b.pulso(0.5, 0.2);
        a.avancar(0.3);
        b.avancar(0.3);

        assertNotEquals(Arrays.hashCode(quadro(a)), Arrays.hashCode(quadro(b)));
    }

    @Test
    void cursorMudaOQuadro() {
        PlasmaVivo sem = new PlasmaVivo(96, 54);
        PlasmaVivo com = new PlasmaVivo(96, 54);
        com.definirCursor(0.7, -0.4);
        for (int i = 0; i < 30; i++) {
            sem.avancar(1 / 30.0);
            com.avancar(1 / 30.0);
        }
        assertNotEquals(Arrays.hashCode(quadro(sem)), Arrays.hashCode(quadro(com)));
    }

    @Test
    void redimensionarContinuaDesenhandoNoTamanhoNovo() {
        PlasmaVivo plasma = new PlasmaVivo(96, 54);
        plasma.avancar(0.1);
        plasma.redimensionar(200, 80);

        int[] pixels = quadro(plasma);

        assertEquals(200 * 80, pixels.length);
        assertEquals(0xFF, pixels[pixels.length - 1] >>> 24);
    }

    @Test
    void valoresInvalidosSaoRecusadosOuLimitados() {
        assertThrows(IllegalArgumentException.class, () -> new PlasmaVivo(4, 4));
        PlasmaVivo plasma = new PlasmaVivo(64, 36);
        assertThrows(IllegalArgumentException.class, () -> plasma.renderizar(new int[10]));
        plasma.definirNivel(7);
        plasma.avancar(100);   // um quadro enorme não pode quebrar a simulação
        assertTrue(plasma.nivelSuave() <= 1.0);
        quadro(plasma);
    }

    @Test
    void oHorizonteDoBuracoNegroEPretoEOAnelDeLuzBrilhaPertoDele() {
        for (PlasmaEngine.Modo modo : PlasmaEngine.Modo.values()) {
            PlasmaVivo plasma = new PlasmaVivo(320, 180);
            plasma.definirModo(modo);
            for (int i = 0; i < 80; i++) {
                plasma.avancar(1 / 30.0);
            }
            int[] centro = plasma.pixelDoBuraco();
            int[] pixels = quadro(plasma);
            int dentro = Math.max(0, Math.min(pixels.length - 1, centro[1] * 320 + centro[0]));
            int p = pixels[dentro];
            int brilhoCentro = (((p >> 16) & 0xFF) + ((p >> 8) & 0xFF) + (p & 0xFF)) / 3;
            assertTrue(brilhoCentro < 10, modo + ": o horizonte devia ser preto, brilho=" + brilhoCentro);

            int raioEmPixels = Math.max(2, Math.round(plasma.raioDoHorizonte() * 180f / 2f));
            int maior = 0;
            for (int dx = -raioEmPixels * 3; dx <= raioEmPixels * 3; dx++) {
                int x = centro[0] + dx;
                if (x >= 0 && x < 320 && centro[1] >= 0 && centro[1] < 180) {
                    int q = pixels[centro[1] * 320 + x];
                    maior = Math.max(maior, (((q >> 16) & 0xFF) + ((q >> 8) & 0xFF) + (q & 0xFF)) / 3);
                }
            }
            assertTrue(maior > 60, modo + ": devia haver um anel de luz em volta do horizonte, maior brilho=" + maior);
        }
    }

    @Test
    void oBuracoNegroNaoDeformaAMassaEFicaNaTela() {
        PlasmaVivo plasma = new PlasmaVivo(160, 90);
        plasma.definirModo(PlasmaEngine.Modo.PENSANDO);
        for (int i = 0; i < 400; i++) {
            plasma.avancar(1 / 30.0);
            float[] b = plasma.buracoNaTela();
            assertTrue(b[0] > 0.0f && b[0] < 1.0f && b[1] > 0.0f && b[1] < 1.0f, "o buraco devia ficar dentro da tela: " + b[0] + "," + b[1]);
            assertTrue(b[2] > 0.04f && b[2] < 0.12f, "raio fora do esperado: " + b[2]);
        }
        Set<Integer> cores = new HashSet<>();
        for (int p : quadro(plasma)) {
            cores.add(p);
        }
        assertTrue(cores.size() > 400, "o campo devia seguir rico, cores=" + cores.size());
        int[] brilho = plasma.corDoBrilho();
        assertTrue(brilho[0] > 150 && brilho[1] > 100, "cor do anel do estado pensando (violeta claro)");
    }
}
