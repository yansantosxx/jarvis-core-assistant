package com.jarvis.infrastructure.tool;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.github.FalhaGitHubException;
import com.jarvis.domain.voice.FalhaDeVozException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.DateTimeException;
import java.util.function.Supplier;

/**
 * Executa o corpo de uma ferramenta convertendo exceções em texto para o General Jarvis.
 * Assim um erro (ID inexistente, token ausente, horário em conflito...) vira uma resposta que o
 * modelo consegue explicar ao usuário, em vez de derrubar a conversa.
 */
final class ToolSupport {

    private static final Logger log = LoggerFactory.getLogger(ToolSupport.class);

    private ToolSupport() {
    }

    static String executar(String ferramenta, Supplier<String> acao) {
        try {
            return acao.get();
        } catch (RegraDeNegocioException | IllegalArgumentException | DateTimeException
                 | FalhaGitHubException | FalhaDeVozException e) {
            log.warn("Ferramenta {} recusou o pedido: {}", ferramenta, e.getMessage());
            return "Não foi possível concluir: " + e.getMessage();
        } catch (RuntimeException e) {
            log.error("Falha inesperada na ferramenta {}", ferramenta, e);
            return "Erro inesperado ao executar " + ferramenta + ": " + e.getMessage();
        }
    }
}
