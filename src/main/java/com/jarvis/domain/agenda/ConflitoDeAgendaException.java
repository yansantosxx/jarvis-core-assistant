package com.jarvis.domain.agenda;

import com.jarvis.domain.RegraDeNegocioException;

/**
 * Lançada ao tentar agendar um compromisso que se sobrepõe a outro já existente.
 */
public class ConflitoDeAgendaException extends RegraDeNegocioException {

    public ConflitoDeAgendaException(Compromisso existente) {
        super("Conflito de horário com '" + existente.titulo() + "' (" + existente.inicio() + " às "
                + existente.fim() + " em " + existente.data() + ").");
    }
}
