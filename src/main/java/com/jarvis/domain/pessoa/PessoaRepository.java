package com.jarvis.domain.pessoa;

import java.util.List;
import java.util.Optional;

/**
 * Porta de persistência das pessoas do universo do usuário.
 */
public interface PessoaRepository {

    List<Pessoa> listarTodas();

    /** Insere ou substitui (pelo id). */
    void salvar(Pessoa pessoa);

    /** Remove e devolve a pessoa, se existia. */
    Optional<Pessoa> remover(String id);
}
