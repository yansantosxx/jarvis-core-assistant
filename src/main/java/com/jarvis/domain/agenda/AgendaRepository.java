package com.jarvis.domain.agenda;

import java.util.List;
import java.util.Optional;

/**
 * Porta de persistência da agenda. Hoje é atendida por uma implementação em memória.
 */
public interface AgendaRepository {

    List<Compromisso> listarTodos();

    /** Insere o compromisso ou substitui o existente com o mesmo id. */
    void salvar(Compromisso compromisso);

    /** Remove e devolve o compromisso, ou vazio se o id não existir. */
    Optional<Compromisso> remover(String id);
}
