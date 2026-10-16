package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.conhecimento.Trecho;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonConhecimentoRepositoryTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private static Trecho trecho(String fonte, int indice, float[] semantico) {
        return new Trecho(fonte, "hash-" + fonte, indice, "texto " + fonte + " " + indice + " com acentuação: ação",
                new float[]{0.5f, -0.25f, 0.125f}, semantico);
    }

    @Test
    void guardaEReleVetoresExatosComESemSemantico(@TempDir Path pasta) {
        Path arquivo = pasta.resolve("privado").resolve("conhecimento.json");
        new JsonConhecimentoRepository(mapper, arquivo).substituirFonte("a",
                List.of(trecho("a", 0, new float[]{1f, 2f, 3.5f, -4f}), trecho("a", 1, null)));

        List<Trecho> lidos = new JsonConhecimentoRepository(mapper, arquivo).listarTodos();

        assertEquals(2, lidos.size());
        assertTrue(Arrays.equals(new float[]{0.5f, -0.25f, 0.125f}, lidos.get(0).lexico()));
        assertTrue(Arrays.equals(new float[]{1f, 2f, 3.5f, -4f}, lidos.get(0).semantico()));
        assertEquals(null, lidos.get(1).semantico());
        assertEquals("texto a 0 com acentuação: ação", lidos.get(0).texto());
        assertEquals("hash-a", lidos.get(0).hashDaFonte());
    }

    @Test
    void substituirTrocaSoAFonteIndicada(@TempDir Path pasta) {
        JsonConhecimentoRepository repositorio = new JsonConhecimentoRepository(mapper, pasta.resolve("c.json"));
        repositorio.substituirFonte("a", List.of(trecho("a", 0, null), trecho("a", 1, null)));
        repositorio.substituirFonte("b", List.of(trecho("b", 0, null)));

        repositorio.substituirFonte("a", List.of(trecho("a", 0, null)));

        assertEquals(2, repositorio.listarTodos().size());
        assertEquals(2, new JsonConhecimentoRepository(mapper, pasta.resolve("c.json")).listarTodos().size());
    }

    @Test
    void removerDevolveQuantidadeEPersiste(@TempDir Path pasta) {
        JsonConhecimentoRepository repositorio = new JsonConhecimentoRepository(mapper, pasta.resolve("c.json"));
        repositorio.substituirFonte("a", List.of(trecho("a", 0, null), trecho("a", 1, null)));

        assertEquals(2, repositorio.removerFonte("a"));
        assertEquals(0, repositorio.removerFonte("a"));
        assertEquals(0, new JsonConhecimentoRepository(mapper, pasta.resolve("c.json")).listarTodos().size());
    }

    @Test
    void arquivoInexistenteEhBaseVaziaESemGravarNada(@TempDir Path pasta) {
        Path arquivo = pasta.resolve("c.json");

        assertEquals(0, new JsonConhecimentoRepository(mapper, arquivo).listarTodos().size());
        assertTrue(Files.notExists(arquivo));
    }
}
