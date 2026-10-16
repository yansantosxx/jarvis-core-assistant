package com.jarvis.domain.github;

/**
 * Falha ao falar com o GitHub (token ausente, rede, permissão, nome já existente etc.).
 */
public class FalhaGitHubException extends RuntimeException {

    public FalhaGitHubException(String mensagem) {
        super(mensagem);
    }

    public FalhaGitHubException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
