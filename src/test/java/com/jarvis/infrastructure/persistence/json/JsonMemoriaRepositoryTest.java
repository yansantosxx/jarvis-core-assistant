package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.memoria.CategoriaMemoria;
import com.jarvis.domain.memoria.Memoria;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonMemoriaRepositoryTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private static Memoria memoria(String id, String texto) {
        return new Memoria(id, texto, CategoriaMemoria.PREFERENCIA, Instant.parse("2026-10-16T12:00:00Z"));
    }

    @Test
    void arquivoInexistenteEhBaseVaziaESalvarCriaPastasEArquivo(@TempDir Path pasta) {
        Path arquivo = pasta.resolve("privado").resolve("memoria.json");
        JsonMemoriaRepository repositorio = new JsonMemoriaRepository(mapper, arquivo);

        assertEquals(0, repositorio.listarTodas().size());
        repositorio.salvar(memoria("MEM-001", "Prefere café sem açúcar"));

        assertTrue(Files.exists(arquivo));
        assertEquals(1, new JsonMemoriaRepository(mapper, arquivo).listarTodas().size());
    }

    @Test
    void salvarComMesmoIdSubstituiERemoverDevolveAMemoria(@TempDir Path pasta) {
        JsonMemoriaRepository repositorio = new JsonMemoriaRepository(mapper, pasta.resolve("m.json"));
        repositorio.salvar(memoria("MEM-001", "texto antigo"));
        repositorio.salvar(memoria("MEM-001", "texto novo com acentuação: ação"));

        assertEquals(1, repositorio.listarTodas().size());
        assertEquals("texto novo com acentuação: ação", repositorio.listarTodas().get(0).texto());
        assertEquals("MEM-001", repositorio.remover("mem-001").orElseThrow().id());
        assertTrue(repositorio.remover("MEM-001").isEmpty());
        assertEquals(0, repositorio.listarTodas().size());
    }

    @Test
    void preservaCategoriaEData(@TempDir Path pasta) {
        Path arquivo = pasta.resolve("m.json");
        new JsonMemoriaRepository(mapper, arquivo).salvar(
                new Memoria("MEM-007", "Corre aos sábados", CategoriaMemoria.ROTINA, Instant.parse("2026-03-01T08:30:00Z")));

        Memoria lida = new JsonMemoriaRepository(mapper, arquivo).listarTodas().get(0);

        assertEquals(CategoriaMemoria.ROTINA, lida.categoria());
        assertEquals(Instant.parse("2026-03-01T08:30:00Z"), lida.criadaEm());
    }

    @Test
    void arquivoComValorInvalidoGeraErroComOId(@TempDir Path pasta) throws IOException {
        Path arquivo = pasta.resolve("m.json");
        Files.writeString(arquivo, "[{\"id\":\"MEM-009\",\"texto\":\"x\",\"categoria\":\"NADA\",\"criadaEm\":\"2026-01-01T00:00:00Z\"}]");

        IllegalStateException erro = assertThrows(IllegalStateException.class,
                () -> new JsonMemoriaRepository(mapper, arquivo).listarTodas());

        assertTrue(erro.getMessage().contains("MEM-009"));
    }
}
