package com.jarvis.domain.conhecimento;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.texto.Textos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConhecimentoServiceTest {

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

    /**
     * Embedder de mentira com "conceitos": palavras do mesmo grupo ficam na mesma dimensão, então
     * "automóvel" e "carro" são vizinhos mesmo sem letras em comum (o que o vetor lexical não vê).
     */
    private static final class EmbedderDeConceitos implements Embedder {
        private static final List<List<String>> GRUPOS = List.of(
                List.of("carro", "automovel", "veiculo"),
                List.of("banana", "fruta", "maca"),
                List.of("contrato", "acordo"));
        int chamadas;
        boolean fora;

        @Override
        public float[] vetorizar(String texto) {
            chamadas++;
            if (fora) {
                throw new FalhaDeEmbeddingException("Ollama fora do ar");
            }
            float[] vetor = new float[GRUPOS.size()];
            for (String palavra : Textos.palavras(texto)) {
                for (int g = 0; g < GRUPOS.size(); g++) {
                    if (GRUPOS.get(g).contains(palavra)) {
                        vetor[g] += 1;
                    }
                }
            }
            return Similaridade.normalizar(vetor);
        }
    }

    private final RepositorioFalso repositorio = new RepositorioFalso();
    private final EmbedderDeConceitos embedder = new EmbedderDeConceitos();
    private final ConhecimentoService servico = new ConhecimentoService(repositorio, embedder, 300, 40);

    @Test
    void anotarIndexaEABuscaAchaPorPalavras() {
        servico.anotar("Carro", "Meu carro é um Fiat Uno vermelho, comprado em 2012.");
        servico.anotar("Receita", "Bolo de banana com canela: três bananas, farinha e açúcar.");

        List<TrechoEncontrado> achados = servico.buscar("qual fiat uno eu tenho?", 3);

        assertEquals(1, achados.size());
        assertEquals("nota:Carro", achados.get(0).fonte());
    }

    @Test
    void buscaSemanticaAchaSinonimosQueAsPalavrasNaoAcham() {
        servico.anotar("Carro", "Meu carro é um Fiat Uno vermelho.");
        servico.anotar("Receita", "Bolo de banana com canela.");

        List<TrechoEncontrado> achados = servico.buscar("qual automóvel eu tenho?", 3);

        assertEquals(1, achados.size());
        assertEquals("nota:Carro", achados.get(0).fonte());
    }

    @Test
    void semOEmbedderSoOsSinonimosSePerdemMasAsPalavrasContinuam() {
        embedder.fora = true;
        servico.anotar("Carro", "Meu carro é um Fiat Uno vermelho.");

        assertEquals(0, servico.buscar("qual automóvel eu tenho?", 3).size());
        assertEquals(1, servico.buscar("fiat uno", 3).size());
        assertFalse(servico.listarFontes().get(0).comSemantico());
    }

    @Test
    void consultaSemRelacaoNaoTrazNada() {
        servico.anotar("Carro", "Meu carro é um Fiat Uno vermelho.");
        servico.anotar("Receita", "Bolo de banana com canela.");

        assertEquals(0, servico.buscar("planejar viagem para Paris no inverno", 3).size());
        assertEquals(0, servico.buscar("   ", 3).size());
        assertEquals("", servico.contextoPara("planejar viagem para Paris no inverno", 3, 1000));
    }

    @Test
    void baseVaziaNaoQuebra() {
        assertEquals(0, servico.buscar("qualquer coisa", 3).size());
        assertEquals(0, servico.listarFontes().size());
    }

    @Test
    void servicoForaDoArNaoDerrubaAIndexacaoETentaUmaVezSo() {
        embedder.fora = true;

        servico.anotar("Longa", "Frase de teste número um. ".repeat(40));

        assertTrue(repositorio.trechos.size() > 2);
        assertEquals(1, embedder.chamadas, "depois da primeira falha o circuito abre");
    }

    @Test
    void fonteSemAlteracaoNaoEhReindexadaMasAComSemanticoFaltandoSim() {
        servico.anotar("Carro", "Meu carro é um Fiat Uno vermelho.");
        int depoisDaPrimeira = embedder.chamadas;

        servico.anotar("Carro", "Meu carro é um Fiat Uno vermelho.");
        assertEquals(depoisDaPrimeira, embedder.chamadas, "texto igual e já com vetor semântico: nada a fazer");

        embedder.fora = true;
        servico.anotar("Carro", "Meu carro agora é um Gol azul.");
        assertFalse(servico.listarFontes().get(0).comSemantico());

        embedder.fora = false;
        servico.anotar("Carro", "Meu carro agora é um Gol azul.");
        assertTrue(servico.listarFontes().get(0).comSemantico(), "serviço voltou: o vetor semântico é completado");
    }

    @Test
    void textoAlteradoSubstituiOsTrechosAntigos() {
        servico.anotar("Plano", "Comprar um violão novo no sábado.");
        servico.anotar("Plano", "Estudar japonês todas as noites.");

        assertEquals(0, servico.buscar("violão", 3).size());
        assertEquals(1, servico.buscar("japonês", 3).size());
        assertEquals(1, servico.listarFontes().size());
    }

    @Test
    void anotarRecusaVazioSegredoETextoGigante() {
        assertThrows(RegraDeNegocioException.class, () -> servico.anotar("", "texto"));
        assertThrows(RegraDeNegocioException.class, () -> servico.anotar("Titulo", "  "));
        assertThrows(RegraDeNegocioException.class, () -> servico.anotar("Wifi", "a senha do wifi é casa2024"));
        assertThrows(RegraDeNegocioException.class, () -> servico.anotar("Grande", "x ".repeat(11_000)));
        assertEquals(0, repositorio.trechos.size());
    }

    @Test
    void esquecerFonteRemoveEFalhaSeNaoExiste() {
        servico.anotar("Carro", "Meu carro é um Fiat Uno vermelho.");

        assertTrue(servico.esquecerFonte("nota:Carro") >= 1);
        assertEquals(0, servico.listarFontes().size());
        assertThrows(RegraDeNegocioException.class, () -> servico.esquecerFonte("nota:Carro"));
    }

    @Test
    void contextoParaMontaTrechosRotuladosERespeitaOLimite() {
        servico.anotar("Carro", "Meu carro é um Fiat Uno vermelho.");
        servico.anotar("Moto", "Minha moto é uma Honda Biz preta, o fiat uno ficou na garagem.");

        String contexto = servico.contextoPara("fiat uno", 3, 1000);
        String curto = servico.contextoPara("fiat uno", 3, 30);

        assertTrue(contexto.contains("[nota:Carro] Meu carro é um Fiat Uno vermelho."));
        assertTrue(contexto.contains("[nota:Moto]"));
        assertTrue(curto.length() <= 30);
    }

    @Test
    void sincronizarPastaIndexaMdETxtIgnoraOsOutrosEOsOcultos(@TempDir Path pasta) throws IOException {
        Files.writeString(pasta.resolve("carro.md"), "Meu carro é um Fiat Uno vermelho.");
        Files.writeString(pasta.resolve("receita.txt"), "Bolo de banana com canela.");
        Files.write(pasta.resolve("foto.png"), new byte[]{1, 2, 3});
        Files.writeString(pasta.resolve(".segredo.md"), "oculto");
        Files.createDirectories(pasta.resolve("trabalho"));
        Files.writeString(pasta.resolve("trabalho").resolve("ata.md"), "A reunião definiu o contrato do fornecedor.");

        ConhecimentoService.Resumo resumo = servico.sincronizarPasta(pasta);

        assertEquals(3, resumo.arquivos());
        assertEquals(3, resumo.atualizados());
        assertEquals(List.of("arquivo:carro.md", "arquivo:receita.txt", "arquivo:trabalho/ata.md"),
                servico.listarFontes().stream().map(Fonte::nome).toList());
        assertTrue(resumo.comSemantico());
    }

    @Test
    void sincronizarDeNovoSoReindexaOQueMudouEPercebeArquivosApagados(@TempDir Path pasta) throws IOException {
        Path carro = Files.writeString(pasta.resolve("carro.md"), "Meu carro é um Fiat Uno vermelho.");
        Path receita = Files.writeString(pasta.resolve("receita.txt"), "Bolo de banana com canela.");
        servico.anotar("Lembrete", "Pagar o IPTU na sexta.");
        servico.sincronizarPasta(pasta);

        Files.writeString(carro, "Meu carro agora é um Gol azul.");
        Files.delete(receita);
        ConhecimentoService.Resumo resumo = servico.sincronizarPasta(pasta);

        assertEquals(1, resumo.arquivos());
        assertEquals(1, resumo.atualizados());
        assertEquals(1, resumo.removidos());
        assertEquals(List.of("arquivo:carro.md", "nota:Lembrete"),
                servico.listarFontes().stream().map(Fonte::nome).toList());
        assertEquals(1, servico.buscar("gol azul", 3).size());
    }

    @Test
    void sincronizarSemEmbedderIndexaSoComVetorLexicalETerminaRapido(@TempDir Path pasta) throws IOException {
        embedder.fora = true;
        for (int i = 0; i < 5; i++) {
            Files.writeString(pasta.resolve("nota" + i + ".md"), "Conteúdo único da nota " + i + " sobre assunto" + i);
        }

        ConhecimentoService.Resumo resumo = servico.sincronizarPasta(pasta);

        assertEquals(5, resumo.atualizados());
        assertFalse(resumo.comSemantico());
        assertEquals(1, embedder.chamadas, "uma tentativa só para a rodada inteira");
        assertEquals(1, servico.buscar("assunto3", 3).size());
    }

    @Test
    void pastaInexistenteEhErroClaro(@TempDir Path pasta) {
        assertThrows(RegraDeNegocioException.class, () -> servico.sincronizarPasta(pasta.resolve("nao-existe")));
    }

    @Test
    void arquivoGrandeDemaisEhIgnorado(@TempDir Path pasta) throws IOException {
        Files.write(pasta.resolve("gigante.txt"), new byte[1_100_000]);
        Files.writeString(pasta.resolve("ok.txt"), "texto normal");

        servico.sincronizarPasta(pasta);

        assertEquals(List.of("arquivo:ok.txt"), servico.listarFontes().stream().map(Fonte::nome).toList());
    }

    @Test
    void atalhosParaForaDaPastaNaoSaoSeguidos(@TempDir Path pasta, @TempDir Path fora) throws IOException {
        Path segredo = Files.writeString(fora.resolve("fora.md"), "conteúdo fora da pasta");
        try {
            Files.createSymbolicLink(pasta.resolve("atalho.md"), segredo);
        } catch (UnsupportedOperationException | IOException e) {
            return; // sistema sem permissão para criar atalhos: nada a testar
        }

        servico.sincronizarPasta(pasta);

        assertEquals(0, servico.listarFontes().size());
    }
}
