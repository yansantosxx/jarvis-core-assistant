package com.jarvis.domain.pessoa;

import com.jarvis.domain.RegraDeNegocioException;

public class PessoaNaoEncontradaException extends RegraDeNegocioException {

    public PessoaNaoEncontradaException(String referencia) {
        super("Não conheço ninguém chamado ou com o id \"" + referencia + "\".");
    }
}
