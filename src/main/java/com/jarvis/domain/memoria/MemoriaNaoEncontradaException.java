package com.jarvis.domain.memoria;

import com.jarvis.domain.RegraDeNegocioException;

public class MemoriaNaoEncontradaException extends RegraDeNegocioException {

    public MemoriaNaoEncontradaException(String id) {
        super("Não existe memória com o id " + id + ".");
    }
}
