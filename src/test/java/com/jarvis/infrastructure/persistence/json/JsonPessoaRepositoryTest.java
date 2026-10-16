package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.pessoa.Arquetipo;
import com.jarvis.domain.pessoa.Interacao;
import com.jarvis.domain.pessoa.Papel;
import com.jarvis.domain.pessoa.Pessoa;
import com.jarvis.domain.pessoa.Relacao;
import com.jarvis.domain.pessoa.Tom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonPessoaRepositoryTest {

    private static Pessoa maria() {
        return new Pessoa("PES-001", "Maria", Relacao.FAMILIA, Papel.PRINCIPAL, Arquetipo.CUIDADOR, "faz mestrado",
                List.of("generosa"), List.of("liga aos domingos"),
                List.of(new Interacao(Instant.parse("2026-10-10T10:00:00Z"), "almoço", Tom.POSITIVO, "conversa")),
                Instant.parse("2026-10-01T10:00:00Z"));
    }

    @Test
    void guardaELeDeVoltaTudoIncluindoInteracoes(@TempDir Path pasta) {
        Path arquivo = pasta.resolve("sub/pessoas.json");
        new JsonPessoaRepository(new ObjectMapper(), arquivo).salvar(maria());

        List<Pessoa> lidas = new JsonPessoaRepository(new ObjectMapper(), arquivo).listarTodas();

        assertEquals(List.of(maria()), lidas);
    }

    @Test
    void salvarSubstituiPeloIdERemoverDevolveAPessoa(@TempDir Path pasta) {
        JsonPessoaRepository repo = new JsonPessoaRepository(new ObjectMapper(), pasta.resolve("pessoas.json"));
        repo.salvar(maria());
        repo.salvar(maria().comArquetipo(Arquetipo.HEROI));

        assertEquals(1, repo.listarTodas().size());
        assertEquals(Arquetipo.HEROI, repo.listarTodas().get(0).arquetipo());
        assertEquals("Maria", repo.remover("pes-001").orElseThrow().nome());
        assertTrue(repo.remover("PES-001").isEmpty());
        assertTrue(repo.listarTodas().isEmpty());
    }

    @Test
    void semArquivoDevolveListaVazia(@TempDir Path pasta) {
        assertTrue(new JsonPessoaRepository(new ObjectMapper(), pasta.resolve("nada.json")).listarTodas().isEmpty());
    }

    @Test
    void arquivoCorrompidoDaErroClaroEmVezDePerderDados(@TempDir Path pasta) throws Exception {
        Path arquivo = pasta.resolve("pessoas.json");
        Files.writeString(arquivo, "[{\"id\":\"PES-009\",\"nome\":\"X\",\"relacao\":\"NAO_EXISTE\",\"arquetipo\":\"HEROI\",\"criadaEm\":\"2026-10-01T10:00:00Z\"}]");

        IllegalStateException erro = assertThrows(IllegalStateException.class,
                () -> new JsonPessoaRepository(new ObjectMapper(), arquivo).listarTodas());
        assertTrue(erro.getMessage().contains("PES-009"));
    }

    @Test
    void arquivoAntigoSemPapelViraCoadjuvanteEProtagonistaContinuaProtagonista(@TempDir Path pasta) throws Exception {
        Path arquivo = pasta.resolve("pessoas.json");
        Files.writeString(arquivo, "[{\"id\":\"PES-000\",\"nome\":\"Yan\",\"relacao\":\"PROTAGONISTA\",\"arquetipo\":\"HEROI\",\"criadaEm\":\"2026-10-01T10:00:00Z\"},"
                + "{\"id\":\"PES-001\",\"nome\":\"Maria\",\"relacao\":\"FAMILIA\",\"arquetipo\":\"CUIDADOR\",\"criadaEm\":\"2026-10-01T10:00:00Z\"}]");

        List<Pessoa> lidas = new JsonPessoaRepository(new ObjectMapper(), arquivo).listarTodas();

        assertEquals(Papel.PROTAGONISTA, lidas.get(0).papel());
        assertEquals(Papel.COADJUVANTE, lidas.get(1).papel());
    }
}
