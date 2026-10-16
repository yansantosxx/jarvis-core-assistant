package com.jarvis.domain;

/**
 * Base das violações de regra de negócio do domínio. A mensagem é pensada para ser
 * lida pelo usuário (e pelo General Jarvis), portanto fica em português e sem jargão técnico.
 */
public class RegraDeNegocioException extends RuntimeException {

    public RegraDeNegocioException(String mensagem) {
        super(mensagem);
    }
}
