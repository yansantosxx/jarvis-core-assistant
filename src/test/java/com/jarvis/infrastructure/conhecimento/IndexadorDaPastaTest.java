package com.jarvis.infrastructure.conhecimento;

import com.jarvis.domain.conhecimento.ConhecimentoRepository;
import com.jarvis.domain.conhecimento.ConhecimentoService;
import com.jarvis.domain.conhecimento.FalhaDeEmbeddingException;
import com.jarvis.domain.conhecimento.Trecho;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IndexadorDaPastaTest {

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

    private static ConhecimentoService servico(RepositorioFalso repositorio) {
        return new ConhecimentoService(repositorio, texto -> {
            throw new FalhaDeEmbeddingException("sem ollama");
        }, 300, 40);
    }

    @Test
    void naPrimeiraVezCriaAPastaComUmaNotaDeExemploEIndexa(@TempDir Path base) throws Exception {
        RepositorioFalso repositorio = new RepositorioFalso();
        Path pasta = base.resolve("privado").resolve("conhecimento");

        new IndexadorDaPasta(servico(repositorio), pasta, Runnable::run).iniciar();

        assertTrue(Files.isRegularFile(pasta.resolve("exemplo.md")));
        assertTrue(repositorio.trechos.stream().anyMatch(t -> t.fonte().equals("arquivo:exemplo.md")));
    }

    @Test
    void naoSobrescreveUmaPastaQueOUsuarioJaTem(@TempDir Path pasta) throws Exception {
        Files.writeString(pasta.resolve("meu.md"), "minha anotação sobre contrato");
        RepositorioFalso repositorio = new RepositorioFalso();

        new IndexadorDaPasta(servico(repositorio), pasta, Runnable::run).iniciar();

        assertEquals(List.of("arquivo:meu.md"), repositorio.trechos.stream().map(Trecho::fonte).distinct().toList());
        assertTrue(Files.notExists(pasta.resolve("exemplo.md")));
    }

    @Test
    void erroNaIndexacaoNaoPropaga(@TempDir Path base) throws Exception {
        Path arquivoNoLugarDaPasta = Files.writeString(base.resolve("conhecimento"), "sou um arquivo, não uma pasta");

        new IndexadorDaPasta(servico(new RepositorioFalso()), arquivoNoLugarDaPasta, Runnable::run).iniciar();
    }
}
