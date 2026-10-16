package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonPreferenciaDeVozTest {

    @Test
    void guardaELeDeNovoDepoisDeReabrir(@TempDir Path pasta) {
        Path arquivo = pasta.resolve("privado/voz.json");
        assertTrue(new JsonPreferenciaDeVoz(new ObjectMapper(), arquivo).ler().isEmpty());

        new JsonPreferenciaDeVoz(new ObjectMapper(), arquivo).gravar("pt_BR-cadu-medium");

        assertEquals("pt_BR-cadu-medium", new JsonPreferenciaDeVoz(new ObjectMapper(), arquivo).ler().orElseThrow());
    }

    @Test
    void arquivoEstragadoVoltaParaAVozPadraoEmVezDeQuebrar(@TempDir Path pasta) throws Exception {
        Path arquivo = pasta.resolve("voz.json");
        Files.writeString(arquivo, "isso não é json");

        assertTrue(new JsonPreferenciaDeVoz(new ObjectMapper(), arquivo).ler().isEmpty());
    }
}
