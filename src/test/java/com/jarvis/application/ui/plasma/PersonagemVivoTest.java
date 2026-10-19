package com.jarvis.application.ui.plasma;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PersonagemVivoTest {

    private static final double QUADRO = 1 / 30.0;

    private static PersonagemVivo novo() {
        return new PersonagemVivo(320, 180, 3L);
    }

    private static void rodar(PersonagemVivo p, double segundos) {
        for (int i = 0; i < Math.round(segundos / QUADRO); i++) {
            p.avancar(QUADRO);
        }
    }

    private static int[] quadro(PersonagemVivo p) {
        int[] pixels = new int[p.largura() * p.altura()];
        p.renderizar(pixels);
        return pixels;
    }

    private static double distancia(PersonagemVivo p, double x, double y) {
        return Math.hypot(p.x() - x, p.y() - y);
    }

    @Test
    void desenhaOQuadroInteiroOpacoERicoEmCores() {
        PersonagemVivo p = novo();
        rodar(p, 1.0);
        int[] pixels = quadro(p);

        Set<Integer> cores = new HashSet<>();
        for (int px : pixels) {
            assertEquals(0xFF, px >>> 24);
            cores.add(px);
        }
        assertTrue(cores.size() > 400, "esperava cenário e personagem coloridos, havia " + cores.size() + " cores");
    }

    @Test
    void oPersonagemBrilhaMaisQueOCenarioEmVolta() {
        PersonagemVivo p = novo();
        rodar(p, 0.5);
        int[] pixels = quadro(p);
        int cx = Math.round(p.x());
        int cy = Math.round(p.y());

        double perto = brilho(pixels, p.largura(), cx, cy, 14);
        double canto = brilho(pixels, p.largura(), 20, 20, 14);
        assertTrue(perto > canto * 2, "personagem " + perto + " vs canto " + canto);
    }

    private static double brilho(int[] px, int w, int cx, int cy, int raio) {
        double soma = 0;
        int n = 0;
        for (int y = cy - raio; y <= cy + raio; y++) {
            for (int x = cx - raio; x <= cx + raio; x++) {
                int p = px[y * w + x];
                soma += ((p >> 16) & 0xFF) + ((p >> 8) & 0xFF) + (p & 0xFF);
                n++;
            }
        }
        return soma / n;
    }

    @Test
    void ociosoElePasseiaSozinhoSemSairDaTela() {
        PersonagemVivo p = novo();
        float x0 = p.x();
        float y0 = p.y();
        double maiorDeslocamento = 0;
        for (int i = 0; i < 30 * 25; i++) {
            p.avancar(QUADRO);
            maiorDeslocamento = Math.max(maiorDeslocamento, Math.hypot(p.x() - x0, p.y() - y0));
            assertTrue(p.x() >= 0 && p.x() <= p.largura() && p.y() >= 0 && p.y() <= p.altura(), "saiu da tela: " + p.x() + "," + p.y());
        }
        assertTrue(maiorDeslocamento > 40, "ficou parado: " + maiorDeslocamento);
    }

    @Test
    void cliqueLongeSoltaBitsEleCorreEComeTodos() {
        PersonagemVivo p = novo();
        rodar(p, 0.5);
        double alvoX = 0.75 * p.largura();
        double alvoY = 0.3 * p.altura();

        p.pulso(0.5, -0.4);
        assertTrue(p.bitsNoAr() >= 5, "bits no ar: " + p.bitsNoAr());
        double antes = distancia(p, alvoX, alvoY);
        rodar(p, 1.0);
        assertTrue(distancia(p, alvoX, alvoY) < antes, "devia ir em direção ao clique");
        rodar(p, 5.0);

        assertTrue(p.bitsComidos() >= 5, "comeu " + p.bitsComidos());
    }

    @Test
    void cliqueEmCimaDeleTravaAMiraEEspalhaBits() {
        PersonagemVivo p = novo();
        rodar(p, 0.3);
        double nx = p.x() / p.largura() * 2 - 1;
        double ny = p.y() / p.altura() * 2 - 1;

        p.pulso(nx, ny);
        p.avancar(QUADRO);

        assertEquals(PersonagemVivo.Expressao.ALVO, p.expressao());
        assertTrue(p.bitsNoAr() >= 4);
        rodar(p, 2.0);
        assertFalse(p.expressao() == PersonagemVivo.Expressao.ALVO, "a mira se desfaz");
    }

    @Test
    void ouvindoEleVemParaOCentroComOlhosAtentos() {
        PersonagemVivo p = novo();
        p.pulso(-0.9, -0.8);
        rodar(p, 2.0);
        p.definirModo(PlasmaEngine.Modo.OUVINDO);
        rodar(p, 3.0);

        assertEquals(PersonagemVivo.Expressao.ATENTO, p.expressao());
        assertTrue(distancia(p, p.largura() * 0.5, p.altura() * 0.44) < p.altura() * 0.05, "x=" + p.x() + " y=" + p.y());
    }

    @Test
    void aFormaQuatroDSoApareceQuandoEleEstaPensando() {
        PersonagemVivo p = novo();
        for (PlasmaEngine.Modo modo : new PlasmaEngine.Modo[]{PlasmaEngine.Modo.OCIOSO, PlasmaEngine.Modo.OUVINDO, PlasmaEngine.Modo.FALANDO}) {
            p.definirModo(modo);
            rodar(p, 3.0);
            assertTrue(p.companheiroVisivel() < 0.02f, modo + ": o círculo devia estar escondido, visível " + p.companheiroVisivel());
        }

        p.definirModo(PlasmaEngine.Modo.PENSANDO);
        rodar(p, 3.0);
        assertEquals(PersonagemVivo.Expressao.CARREGANDO, p.expressao());
        assertTrue(p.companheiroVisivel() > 0.95f, "pensando devia estar inteiro dentro do corpo: " + p.companheiroVisivel());
        assertTrue(distancia(p, p.largura() * 0.5, p.altura() * 0.42) < p.altura() * 0.08, "pensando fica no centro");

        p.definirModo(PlasmaEngine.Modo.FALANDO);
        rodar(p, 2.0);
        assertTrue(p.companheiroVisivel() < 0.02f, "ao terminar de pensar o círculo some");
    }

    @Test
    void cadaEstadoTemOSeuCenarioETrocaSuave() {
        PersonagemVivo p = novo();
        rodar(p, 1.0);
        assertTrue(p.pesoDoCenario(0) > 0.95f);

        p.definirModo(PlasmaEngine.Modo.OUVINDO);
        rodar(p, 0.3);
        assertTrue(p.pesoDoCenario(0) > 0.05f && p.pesoDoCenario(1) > 0.05f, "a troca devia ser gradual");
        rodar(p, 3.0);
        assertTrue(p.pesoDoCenario(1) > 0.95f);

        p.definirModo(PlasmaEngine.Modo.PENSANDO);
        rodar(p, 3.0);
        assertTrue(p.pesoDoCenario(2) > 0.95f);

        p.definirPesquisando(true);
        rodar(p, 3.0);
        assertTrue(p.pesoDoCenario(4) > 0.95f);
        assertEquals(PersonagemVivo.Expressao.PESQUISANDO, p.expressao());
        assertTrue(p.companheiroVisivel() < 0.02f, "pesquisando o círculo também some");

        p.definirModo(PlasmaEngine.Modo.FALANDO);
        rodar(p, 3.0);
        assertTrue(p.pesoDoCenario(3) > 0.95f);
        assertEquals(PersonagemVivo.Expressao.FALANDO, p.expressao());
    }

    @Test
    void osCenariosSaoVisivelmenteDiferentesEntreSi() {
        PersonagemVivo p = novo();
        int[][] quadros = new int[5][];
        PlasmaEngine.Modo[] modos = {PlasmaEngine.Modo.OCIOSO, PlasmaEngine.Modo.OUVINDO, PlasmaEngine.Modo.PENSANDO,
                PlasmaEngine.Modo.FALANDO, PlasmaEngine.Modo.PENSANDO};
        for (int i = 0; i < 5; i++) {
            p.definirModo(modos[i]);
            p.definirPesquisando(i == 4);
            p.definirNivel(i == 1 || i == 3 ? 0.7 : 0);
            rodar(p, 3.5);
            quadros[i] = quadro(p);
        }
        for (int i = 0; i < 5; i++) {
            for (int j = i + 1; j < 5; j++) {
                long diferentes = 0;
                for (int k = 0; k < quadros[i].length; k++) {
                    if (quadros[i][k] != quadros[j][k]) {
                        diferentes++;
                    }
                }
                assertTrue(diferentes > quadros[i].length / 10, "cenários " + i + " e " + j + " quase iguais: " + diferentes);
            }
        }
    }

    @Test
    void pesquisarSoValeEnquantoEstaPensando() {
        PersonagemVivo p = novo();
        p.definirPesquisando(true);
        rodar(p, 2.0);
        assertEquals(PersonagemVivo.Expressao.NORMAL, p.expressao());
        assertTrue(p.pesoDoCenario(0) > 0.95f);
    }

    @Test
    void falandoABocaAbreComOVolumeDaVoz() {
        PersonagemVivo p = novo();
        p.definirModo(PlasmaEngine.Modo.FALANDO);
        p.definirNivel(0);
        rodar(p, 1.0);
        int calado = soma(p.boca());

        p.definirNivel(0.9);
        int maior = 0;
        for (int i = 0; i < 30; i++) {
            p.avancar(QUADRO);
            maior = Math.max(maior, soma(p.boca()));
        }

        assertEquals(p.boca().length, calado, "calado, cada barra tem 1 pixel");
        assertTrue(maior > calado * 2, "a boca devia abrir: " + maior + " vs " + calado);
    }

    private static int soma(int[] v) {
        int s = 0;
        for (int x : v) {
            s += x;
        }
        return s;
    }

    @Test
    void correndoDeixaRastroDePixelsQueSome() {
        PersonagemVivo p = novo();
        rodar(p, 0.3);
        p.pulso(0.85, 0.2);
        rodar(p, 0.6);
        assertTrue(p.rastroAtivo() > 10, "rastro: " + p.rastroAtivo());

        p.definirModo(PlasmaEngine.Modo.OUVINDO);
        rodar(p, 6.0);
        assertTrue(p.rastroAtivo() < 10, "o rastro devia sumir parado: " + p.rastroAtivo());
    }

    @Test
    void redimensionarMantemOPersonagemNaMesmaProporcao() {
        PersonagemVivo p = novo();
        rodar(p, 1.0);
        float rx = p.x() / p.largura();
        float ry = p.y() / p.altura();

        p.redimensionar(640, 360);

        assertEquals(rx, p.x() / p.largura(), 0.01);
        assertEquals(ry, p.y() / p.altura(), 0.01);
        assertEquals(640 * 360, quadro(p).length);
        assertThrows(IllegalArgumentException.class, () -> p.redimensionar(10, 10));
        assertThrows(IllegalArgumentException.class, () -> p.renderizar(new int[10]));
    }

    @Test
    void passoDeTempoZeroOuEnormeNaoQuebra() {
        PersonagemVivo p = novo();
        p.avancar(0);
        p.avancar(5);
        p.avancar(-1);
        quadro(p);
        assertTrue(p.x() >= 0 && p.x() <= p.largura());
    }
}
