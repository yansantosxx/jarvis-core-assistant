package com.jarvis.domain.conhecimento;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkerTest {

    @Test
    void textoCurtoViraUmSoTrecho() {
        assertEquals(List.of("Uma frase só."), Chunker.dividir("  Uma frase só.  ", 200, 20));
    }

    @Test
    void textoVazioNaoGeraTrechos() {
        assertEquals(0, Chunker.dividir("", 200, 20).size());
        assertEquals(0, Chunker.dividir(" \n\n ", 200, 20).size());
        assertEquals(0, Chunker.dividir(null, 200, 20).size());
    }

    @Test
    void nenhumTrechoPassaDoTamanhoEOsTrechosCobremOTexto() {
        StringBuilder texto = new StringBuilder();
        for (int i = 0; i < 60; i++) {
            texto.append("Esta é a frase número ").append(i).append(" do documento de teste. ");
            if (i % 7 == 6) {
                texto.append("\n\n");
            }
        }

        List<String> trechos = Chunker.dividir(texto.toString(), 300, 60);

        assertTrue(trechos.size() > 5);
        for (String trecho : trechos) {
            assertTrue(trecho.length() <= 300, "trecho com " + trecho.length() + " caracteres");
        }
        String junto = String.join(" ", trechos);
        for (int i = 0; i < 60; i++) {
            assertTrue(junto.contains("frase número " + i + " "), "faltou a frase " + i);
        }
    }

    @Test
    void trechosVizinhosRepetemOFinalDoAnterior() {
        StringBuilder texto = new StringBuilder();
        for (int i = 0; i < 30; i++) {
            texto.append("Frase ").append(i).append(" com algum conteúdo. ");
        }

        List<String> trechos = Chunker.dividir(texto.toString(), 200, 60);

        for (int i = 1; i < trechos.size(); i++) {
            String anterior = trechos.get(i - 1);
            String ultimaFrase = anterior.substring(anterior.lastIndexOf("Frase"));
            assertTrue(trechos.get(i).startsWith(ultimaFrase.strip().split("\\.")[0])
                            || trechos.get(i).contains(ultimaFrase.strip()),
                    "o trecho " + i + " deveria começar repetindo o fim do anterior");
        }
    }

    @Test
    void frasesGigantesSaoCortadasEmPalavras() {
        String gigante = "palavra ".repeat(200).strip();

        List<String> trechos = Chunker.dividir(gigante, 100, 10);

        assertTrue(trechos.size() >= 15);
        for (String trecho : trechos) {
            assertTrue(trecho.length() <= 100);
            assertTrue(!trecho.startsWith("alavra") && !trecho.endsWith("palavr"), "cortou no meio de uma palavra: " + trecho);
        }
    }

    @Test
    void textoSemEspacosEhCortadoNoLimite() {
        List<String> trechos = Chunker.dividir("x".repeat(500), 100, 0);

        assertEquals(5, trechos.size());
    }

    @Test
    void parametrosInvalidosSaoRecusados() {
        assertThrows(IllegalArgumentException.class, () -> Chunker.dividir("texto", 10, 0));
        assertThrows(IllegalArgumentException.class, () -> Chunker.dividir("texto", 200, 100));
        assertThrows(IllegalArgumentException.class, () -> Chunker.dividir("texto", 200, -1));
    }
}
