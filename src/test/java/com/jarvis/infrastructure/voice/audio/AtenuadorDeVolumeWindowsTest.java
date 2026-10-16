package com.jarvis.infrastructure.voice.audio;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Usa um "script" falso (sh + cat) para conferir os comandos enviados; o script real do Windows não roda aqui. */
class AtenuadorDeVolumeWindowsTest {

    private static List<String> registrarEm(Path log) {
        return List.of("sh", "-c", "cat >> '" + log + "'");
    }

    private static List<String> esperarLinhas(Path log, int quantidade) throws Exception {
        for (int i = 0; i < 100; i++) {
            if (Files.exists(log)) {
                List<String> linhas = Files.readAllLines(log);
                if (linhas.size() >= quantidade) {
                    return linhas;
                }
            }
            Thread.sleep(50);
        }
        return Files.exists(log) ? Files.readAllLines(log) : List.of();
    }

    @Test
    void abaixarERestaurarEnviamOsComandosUmaVezCada(@TempDir Path pasta) throws Exception {
        Path log = pasta.resolve("log.txt");
        try (AtenuadorDeVolumeWindows a = new AtenuadorDeVolumeWindows(registrarEm(log), 0.25, 60)) {
            a.abaixar();
            a.abaixar(); // idempotente
            a.restaurar();
            a.restaurar(); // idempotente

            List<String> linhas = esperarLinhas(log, 2);
            assertEquals(2, linhas.size(), linhas.toString());
            assertTrue(linhas.get(0).matches("ABAIXAR 0\\.25 \\d+"), linhas.get(0));
            assertEquals("RESTAURAR", linhas.get(1));
        }
    }

    @Test
    void fecharRestauraSeEstavaAbaixadoEPedeParaSair(@TempDir Path pasta) throws Exception {
        Path log = pasta.resolve("log.txt");
        AtenuadorDeVolumeWindows a = new AtenuadorDeVolumeWindows(registrarEm(log), 0.2, 60);
        a.abaixar();
        a.close();

        List<String> linhas = esperarLinhas(log, 3);
        assertEquals(3, linhas.size(), linhas.toString());
        assertEquals("RESTAURAR", linhas.get(1));
        assertEquals("SAIR", linhas.get(2));
    }

    @Test
    void travaDeSegurancaRestauraSozinha(@TempDir Path pasta) throws Exception {
        Path log = pasta.resolve("log.txt");
        try (AtenuadorDeVolumeWindows a = new AtenuadorDeVolumeWindows(registrarEm(log), 0.2, 5)) {
            a.abaixar();

            List<String> linhas = esperarLinhas(log, 2);
            assertEquals(2, linhas.size(), linhas.toString());
            assertEquals("RESTAURAR", linhas.get(1));
        }
    }

    @Test
    void programaInexistenteNuncaLancaExcecao() {
        try (AtenuadorDeVolumeWindows a = new AtenuadorDeVolumeWindows(List.of("programa-que-nao-existe-xyz"), 0.2, 60)) {
            a.abaixar();
            a.restaurar();
        }
    }

    @Test
    void validaParametros() {
        assertThrows(IllegalArgumentException.class, () -> new AtenuadorDeVolumeWindows(List.of(), 0.2, 60));
        assertThrows(IllegalArgumentException.class, () -> new AtenuadorDeVolumeWindows(List.of("x"), 1.5, 60));
    }
}
