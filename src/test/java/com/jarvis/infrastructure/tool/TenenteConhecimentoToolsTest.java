package com.jarvis.infrastructure.tool;

import com.jarvis.domain.conhecimento.ConhecimentoRepository;
import com.jarvis.domain.conhecimento.ConhecimentoService;
import com.jarvis.domain.conhecimento.FalhaDeEmbeddingException;
import com.jarvis.domain.conhecimento.Trecho;
import com.jarvis.infrastructure.conhecimento.PastaDeConhecimento;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TenenteConhecimentoToolsTest {

    private static final class RepositorioFalso implements ConhecimentoRepository {
        final List<Trecho> trechos = new ArrayList<>();

        @Override
        public List<Trecho> listarTodos() {
            return List.copyOf(trechos);
        }

        @Override
        public void substituirFonte(String fonte, List<Trecho> novos) {
            trechos.removeIf(t -> t.fonte().equals(fonte));
            trechos.addAll(novos);
        }

        @Override
        public int removerFonte(String fonte) {
            int antes = trechos.size();
            trechos.removeIf(t -> t.fonte().equals(fonte));
            return antes - trechos.size();
        }
    }

    private static TenenteConhecimentoTools ferramentas(Path pasta) {
        ConhecimentoService servico = new ConhecimentoService(new RepositorioFalso(), texto -> {
            throw new FalhaDeEmbeddingException("sem ollama");
        }, 300, 40);
        return new TenenteConhecimentoTools(servico, new PastaDeConhecimento(pasta));
    }

    @Test
    void anotaBuscaListaEEsquece(@TempDir Path pasta) {
        TenenteConhecimentoTools tools = ferramentas(pasta);

        String anotada = tools.anotar("Fornecedor", "O contrato do fornecedor vence em março e precisa de revisão.");
        String achada = tools.buscarNosMeusDocumentos("quando vence o contrato do fornecedor?");

        assertTrue(anotada.startsWith("Nota guardada: nota:Fornecedor"));
        assertTrue(achada.startsWith("[nota:Fornecedor] O contrato do fornecedor vence em março"));
        assertTrue(tools.listarFontes().contains("nota:Fornecedor"));
        assertTrue(tools.esquecerFonte("nota:Fornecedor").startsWith("Esquecida: nota:Fornecedor"));
        assertEquals("Nenhum documento indexado ainda.", tools.listarFontes());
        assertEquals("Nenhum trecho relevante nos documentos do usuário.", tools.buscarNosMeusDocumentos("contrato"));
    }

    @Test
    void atualizarIndiceLeAPastaEAvisaSeFaltamEmbeddings(@TempDir Path pasta) throws IOException {
        Files.writeString(pasta.resolve("ideias.md"), "Ideia: um app para organizar viagens em família.");
        TenenteConhecimentoTools tools = ferramentas(pasta);

        String resultado = tools.atualizarIndiceDaPasta();

        assertTrue(resultado.contains("1 arquivo(s), 1 atualizado(s)"), resultado);
        assertTrue(resultado.contains("embeddings indisponíveis"));
        assertTrue(tools.buscarNosMeusDocumentos("app de viagens").contains("[arquivo:ideias.md]"));
    }

    @Test
    void errosViramTextoParaOGeneralExplicar(@TempDir Path pasta) {
        TenenteConhecimentoTools tools = ferramentas(pasta);

        assertTrue(tools.anotar("Wifi", "a senha é abc123").startsWith("Não foi possível concluir:"));
        assertTrue(tools.esquecerFonte("nota:Nada").startsWith("Não foi possível concluir:"));
        assertTrue(ferramentas(pasta.resolve("nao-existe")).atualizarIndiceDaPasta().contains("não existe"));
    }
}
