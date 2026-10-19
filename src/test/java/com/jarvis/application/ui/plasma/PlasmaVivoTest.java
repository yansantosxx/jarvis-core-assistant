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
        assertTrue(ca[2] > ca[1] && cb[2] > cb[1], "continua com a mesma cor nos dois");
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
        assertTrue(media[0][2] > media[0][1], "ocioso: magenta e ciano, com azul acima do verde");
        assertTrue(media[1][1] > media[1][0] && media[1][1] > media[1][2], "ouvindo: verde tóxico");
        assertTrue(media[2][0] > media[2][1] && media[2][2] > media[2][1], "pensando: ultravioleta e rosa");
        assertTrue(media[3][0] > media[3][2] * 2, "falando: vermelho sódio e âmbar");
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
    void semNinguemGuiandoOCentroPasseiaSozinho() {
        PlasmaVivo plasma = new PlasmaVivo(96, 54);
        int[] a = quadro(plasma);
        double[] brilhoPorFaixa = new double[2];
        for (int passo = 0; passo < 2; passo++) {
            for (int i = 0; i < 120; i++) {
                plasma.avancar(1 / 30.0);
            }
            int[] q = quadro(plasma);
            double esquerda = 0;
            double direita = 0;
            for (int y = 0; y < 54; y++) {
                for (int x = 0; x < 96; x++) {
                    int p = q[y * 96 + x];
                    double b = ((p >> 16) & 0xFF) + ((p >> 8) & 0xFF) + (p & 0xFF);
                    if (x < 48) {
                        esquerda += b;
                    } else {
                        direita += b;
                    }
                }
            }
            brilhoPorFaixa[passo] = esquerda / (esquerda + direita);
        }
        assertTrue(Math.abs(brilhoPorFaixa[0] - brilhoPorFaixa[1]) > 0.002, "a massa devia ter andado de um lado para o outro sozinha");
        assertNotEquals(Arrays.hashCode(a), Arrays.hashCode(quadro(plasma)));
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
    void linhasDeVarreduraAlternamOBrilhoDasFileiras() {
        PlasmaVivo plasma = new PlasmaVivo(160, 90);
        plasma.avancar(1.0);
        int[] pixels = quadro(plasma);
        double par = 0;
        double impar = 0;
        for (int y = 0; y < 90; y++) {
            for (int x = 0; x < 160; x++) {
                int p = pixels[y * 160 + x];
                double b = ((p >> 16) & 0xFF) + ((p >> 8) & 0xFF) + (p & 0xFF);
                if ((y & 1) == 0) {
                    par += b;
                } else {
                    impar += b;
                }
            }
        }
        assertTrue(impar < par * 0.95, "as fileiras ímpares devem ser mais escuras (linhas de varredura)");
    }

    @Test
    void ohipercuboEOsAneisAcendemNeonEOsCanaisDeCorSeSeparamNasBordas() {
        PlasmaVivo plasma = new PlasmaVivo(448, 252);
        plasma.avancar(2.0);
        int[] pixels = quadro(plasma);
        int neon = 0;
        for (int p : pixels) {
            int r = (p >> 16) & 0xFF;
            int g = (p >> 8) & 0xFF;
            int b = p & 0xFF;
            if (Math.max(r, Math.max(g, b)) > 200 && Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) > 120) {
                neon++;
            }
        }
        assertTrue(neon > 200, "esperava linhas de neon bem saturadas, havia " + neon);
    }

    @Test
    void oQuadroNuncaFicaPretoNemEstouraComTodasAsCamadas() {
        PlasmaVivo plasma = new PlasmaVivo(448, 252);
        plasma.definirModo(PlasmaEngine.Modo.FALANDO);
        for (int i = 0; i < 400; i++) {
            plasma.definirNivel(0.5 + 0.5 * Math.sin(i * 0.4));
            plasma.avancar(1 / 30.0);
            if (i % 40 == 0) {
                int[] q = quadro(plasma);
                assertEquals(0xFF, q[0] >>> 24);
                double b = brilhoMedio(q);
                assertTrue(b > 8 && b < 200, "brilho médio fora do esperado: " + b);
            }
        }
    }

    @Test
    void oOlhoDeMaquinaAcendeVermelhoQuandoOciosoEPiscaDeVezEmQuando() {
        PlasmaVivo plasma = new PlasmaVivo(448, 252);
        int maxVermelhos = 0;
        int minVermelhos = Integer.MAX_VALUE;
        for (int i = 0; i < 400; i++) {   // ~13 s: dá para ver o olho aberto e piscando
            plasma.avancar(1 / 30.0);
            if (i % 3 == 0) {
                int vermelhos = 0;
                for (int p : quadro(plasma)) {
                    int r = (p >> 16) & 0xFF;
                    int g = (p >> 8) & 0xFF;
                    int b = p & 0xFF;
                    if (r > 150 && g < 90 && b < 110) {
                        vermelhos++;
                    }
                }
                maxVermelhos = Math.max(maxVermelhos, vermelhos);
                minVermelhos = Math.min(minVermelhos, vermelhos);
            }
        }
        assertTrue(maxVermelhos > 300, "esperava a íris vermelha do olho, havia " + maxVermelhos);
        assertTrue(minVermelhos < maxVermelhos * 0.8, "esperava o olho piscar (menos vermelho por um instante)");
    }
}
