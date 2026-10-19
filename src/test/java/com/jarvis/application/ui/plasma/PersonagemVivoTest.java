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
    void cliqueEmCimaDeleDeixaFelizEEspalhaBits() {
        PersonagemVivo p = novo();
        rodar(p, 0.3);
        double nx = p.x() / p.largura() * 2 - 1;
        double ny = p.y() / p.altura() * 2 - 1;

        p.pulso(nx, ny);
        p.avancar(QUADRO);

        assertEquals(PersonagemVivo.Expressao.FELIZ, p.expressao());
        assertTrue(p.bitsNoAr() >= 4);
        rodar(p, 2.0);
        assertFalse(p.expressao() == PersonagemVivo.Expressao.FELIZ, "a alegria passa");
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
    void pensandoPuxaAFormaQuatroDParaDentroDoCorpo() {
        PersonagemVivo p = novo();
        rodar(p, 1.0);
        assertTrue(p.distanciaDoCompanheiro() > 1.5f, "orbitando: " + p.distanciaDoCompanheiro());

        p.definirModo(PlasmaEngine.Modo.PENSANDO);
        rodar(p, 3.0);

        assertEquals(PersonagemVivo.Expressao.CARREGANDO, p.expressao());
        assertTrue(p.distanciaDoCompanheiro() < 0.3f, "devia estar dentro: " + p.distanciaDoCompanheiro());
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
