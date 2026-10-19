package com.jarvis.application.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExemplosDeTreinoTest {

    @Test
    void guardaUmaLinhaJsonPorExemploNoFormatoDeConversa(@TempDir Path pasta) throws Exception {
        Path arquivo = pasta.resolve("privado").resolve("treino.jsonl");
        ExemplosDeTreino e = new ExemplosDeTreino(arquivo.toString());

        assertEquals(0, e.quantos());
        assertEquals(1, e.guardar("Quando é o próximo jogo do Santos?", "O próximo jogo é domingo, às 16h.", List.of("WEB"), "boa"));
        assertEquals(2, e.guardar("Anote que eu gosto de café", "Anotado.", List.of("MEMORIA"), "corrigida"));

        List<String> linhas = Files.readAllLines(arquivo);
        assertEquals(2, linhas.size());
        assertTrue(linhas.get(0).contains("\"role\":\"user\"") && linhas.get(0).contains("\"role\":\"assistant\""), linhas.get(0));
        assertTrue(linhas.get(0).contains("\"origem\":\"boa\"") && linhas.get(1).contains("\"origem\":\"corrigida\""));
    }

    @Test
    void tiraALinhaDeFontesERecusaExemploCurtoDemais(@TempDir Path pasta) throws Exception {
        Path arquivo = pasta.resolve("t.jsonl");
        ExemplosDeTreino e = new ExemplosDeTreino(arquivo.toString());

        e.guardar("Cotação do dólar hoje", "O dólar está em R$ 5,40.\n\nFontes: Globo, UOL", List.of("WEB"), "boa");

        assertFalse(Files.readString(arquivo).contains("Fontes"));
        assertThrows(IllegalArgumentException.class, () -> e.guardar("oi", "ok", List.of(), "boa"));
    }

    @Test
    void assuntoDelicadoVaiParaArquivoAParteEExtremoExigeOrientarAjuda(@TempDir Path pasta) throws Exception {
        Path arquivo = pasta.resolve("treino.jsonl");
        ExemplosDeTreino e = new ExemplosDeTreino(arquivo.toString());

        e.guardar("Que dia é hoje?", "Hoje é domingo, 18 de outubro.", List.of(), "boa");
        assertEquals(1, e.guardar("Estou com muita ansiedade", "Sinto muito; respire fundo e, se continuar, vale falar com um profissional.", List.of(), "corrigida"));

        assertEquals(1, e.quantos());
        assertEquals(1, e.quantosDelicados());
        assertTrue(Files.readString(pasta.resolve("treino-delicado.jsonl")).contains("\"nivel\":\"DELICADO\""));

        assertThrows(IllegalArgumentException.class,
                () -> e.guardar("Eu quero morrer", "Entendo, vai passar com o tempo.", List.of(), "corrigida"));
        assertEquals(2, e.guardar("Eu quero morrer", "Sinto muito que esteja assim. Você não está sozinho: o CVV atende pelo 188, 24 horas.", List.of(), "corrigida"));
        assertEquals(1, e.quantos(), "o arquivo comum não recebe assuntos delicados");
    }
}
