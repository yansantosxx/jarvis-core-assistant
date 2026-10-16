package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.demanda.Demanda;
import com.jarvis.domain.demanda.Prioridade;
import com.jarvis.domain.demanda.StatusDemanda;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonDemandaRepositoryTest {

    private static final String JSON_INICIAL = """
            [
              {"id": "DEM-001", "titulo": "Corrigir login", "descricao": "Erro 500 no SSO",
               "prioridade": "ALTA", "status": "EM_ANDAMENTO"},
              {"id": "DEM-002", "titulo": "Atualizar documentação", "descricao": "Revisar endpoints",
               "prioridade": "MEDIA", "status": "PENDENTE"}
            ]
            """;

    private final ObjectMapper mapper = new ObjectMapper();

    private Path escreverArquivo(Path pasta, String conteudo) throws IOException {
        Path arquivo = pasta.resolve("demandas.json");
        Files.writeString(arquivo, conteudo, StandardCharsets.UTF_8);
        return arquivo;
    }

    @Test
    void leTodasAsDemandasDoArquivo(@TempDir Path pasta) throws IOException {
        JsonDemandaRepository repositorio = new JsonDemandaRepository(mapper, escreverArquivo(pasta, JSON_INICIAL));

        assertEquals(2, repositorio.listarTodas().size());
        Demanda primeira = repositorio.buscarPorId("dem-001").orElseThrow();
        assertEquals("Corrigir login", primeira.titulo());
        assertEquals(Prioridade.ALTA, primeira.prioridade());
        assertEquals(StatusDemanda.EM_ANDAMENTO, primeira.status());
    }

    @Test
    void salvarReescreveOArquivoEOutraInstanciaEnxergaAMudanca(@TempDir Path pasta) throws IOException {
        Path arquivo = escreverArquivo(pasta, JSON_INICIAL);
        JsonDemandaRepository repositorio = new JsonDemandaRepository(mapper, arquivo);

        Demanda concluida = repositorio.buscarPorId("DEM-002").orElseThrow().comStatus(StatusDemanda.CONCLUIDA);
        repositorio.salvar(concluida);

        JsonDemandaRepository outraInstancia = new JsonDemandaRepository(mapper, arquivo);
        assertEquals(StatusDemanda.CONCLUIDA, outraInstancia.buscarPorId("DEM-002").orElseThrow().status());
        assertEquals(2, outraInstancia.listarTodas().size());
        assertTrue(Files.readString(arquivo, StandardCharsets.UTF_8).contains("CONCLUIDA"));
    }

    @Test
    void salvarDemandaNovaAdicionaAoFinal(@TempDir Path pasta) throws IOException {
        JsonDemandaRepository repositorio = new JsonDemandaRepository(mapper, escreverArquivo(pasta, JSON_INICIAL));

        repositorio.salvar(new Demanda("DEM-010", "Nova", "Descrição com acentuação: ação",
                Prioridade.BAIXA, StatusDemanda.PENDENTE));

        assertEquals(3, repositorio.listarTodas().size());
        assertEquals("Descrição com acentuação: ação", repositorio.buscarPorId("DEM-010").orElseThrow().descricao());
    }

    @Test
    void arquivoInexistenteEquivaleABaseVaziaEESalvarCriaOArquivo(@TempDir Path pasta) {
        Path arquivo = pasta.resolve("subpasta").resolve("demandas.json");
        JsonDemandaRepository repositorio = new JsonDemandaRepository(mapper, arquivo);

        assertEquals(0, repositorio.listarTodas().size());

        repositorio.salvar(new Demanda("DEM-001", "Primeira", "", Prioridade.ALTA, StatusDemanda.PENDENTE));

        assertTrue(Files.exists(arquivo));
        assertEquals(1, new JsonDemandaRepository(mapper, arquivo).listarTodas().size());
    }

    @Test
    void valorInvalidoNoArquivoGeraErroComOIdDaDemanda(@TempDir Path pasta) throws IOException {
        String invalido = """
                [{"id": "DEM-007", "titulo": "X", "descricao": "", "prioridade": "ALTA", "status": "TALVEZ"}]
                """;
        JsonDemandaRepository repositorio = new JsonDemandaRepository(mapper, escreverArquivo(pasta, invalido));

        IllegalStateException erro = assertThrows(IllegalStateException.class, repositorio::listarTodas);

        assertTrue(erro.getMessage().contains("DEM-007"));
    }

    @Test
    void estruturaDoDemandasJsonDeExemploDoProjetoEhValida() {
        JsonDemandaRepository repositorio = new JsonDemandaRepository(mapper, Path.of("data", "demandas.json"));

        assertEquals(5, repositorio.listarTodas().size());
    }
}
