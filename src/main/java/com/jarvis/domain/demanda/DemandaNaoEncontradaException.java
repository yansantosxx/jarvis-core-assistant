package com.jarvis.domain.demanda;

import com.jarvis.domain.RegraDeNegocioException;

/**
 * Lançada quando nenhuma demanda possui o identificador informado.
 */
public class DemandaNaoEncontradaException extends RegraDeNegocioException {

    public DemandaNaoEncontradaException(String id) {
        super("Demanda '" + id + "' não encontrada.");
    }
}
