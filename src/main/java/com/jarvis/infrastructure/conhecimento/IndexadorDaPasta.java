package com.jarvis.infrastructure.conhecimento;

import com.jarvis.domain.conhecimento.ConhecimentoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Executor;

/**
 * Lê a pasta de conhecimento ao abrir o Jarvis, em segundo plano (os embeddings podem levar
 * alguns segundos por arquivo e não podem atrasar a janela). Na primeira vez cria a pasta com
 * uma nota de exemplo.
 */
public class IndexadorDaPasta {

    private static final Logger log = LoggerFactory.getLogger(IndexadorDaPasta.class);

    private final ConhecimentoService conhecimento;
    private final Path pasta;
    private final Executor executor;

    public IndexadorDaPasta(ConhecimentoService conhecimento, Path pasta, Executor executor) {
        this.conhecimento = conhecimento;
        this.pasta = pasta;
        this.executor = executor;
    }

    public void iniciar() {
        executor.execute(this::sincronizar);
    }

    void sincronizar() {
        try {
            if (!Files.isDirectory(pasta)) {
                Files.createDirectories(pasta);
                Files.writeString(pasta.resolve("exemplo.md"), EXEMPLO, StandardCharsets.UTF_8);
            }
            ConhecimentoService.Resumo resumo = conhecimento.sincronizarPasta(pasta);
            log.info("Conhecimento: {} arquivo(s), {} atualizado(s), {} removido(s), {} trecho(s), semântico={}",
                    resumo.arquivos(), resumo.atualizados(), resumo.removidos(), resumo.trechos(), resumo.comSemantico());
        } catch (IOException | RuntimeException e) {
            log.warn("Não foi possível indexar a pasta de conhecimento {}: {}", pasta, e.getMessage());
        }
    }

    private static final String EXEMPLO = """
            # Nota de exemplo

            Esta pasta é a biblioteca do Jarvis. Coloque aqui arquivos .md e .txt com suas anotações,
            atas de reunião, ideias de projetos, receitas, o que quiser. Ao abrir, o Jarvis lê tudo
            e passa a responder perguntas com base nesses textos.

            Exemplo de pergunta: "o que eu anotei sobre a nota de exemplo da biblioteca?".

            Você também pode pedir ao Jarvis: "anote que a reunião com o fornecedor ficou para sexta".
            """;
}
