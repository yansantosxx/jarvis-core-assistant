package com.jarvis.domain.memoria;

import java.util.List;
import java.util.Optional;

/**
 * Porta de persistência da memória de longo prazo.
 */
public interface MemoriaRepository {

    List<Memoria> listarTodas();

    /** Insere ou substitui (pelo id). */
    void salvar(Memoria memoria);

    /** Remove e devolve a memória, se existia. */
    Optional<Memoria> remover(String id);
}
