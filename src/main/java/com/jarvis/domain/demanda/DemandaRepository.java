package com.jarvis.domain.demanda;

import java.util.List;
import java.util.Optional;

/**
 * Porta de persistência das demandas. A implementação (arquivo JSON) fica na infraestrutura.
 */
public interface DemandaRepository {

    List<Demanda> listarTodas();

    /** Busca ignorando maiúsculas/minúsculas e espaços nas pontas. */
    Optional<Demanda> buscarPorId(String id);

    /** Insere a demanda ou substitui a existente com o mesmo id. */
    void salvar(Demanda demanda);
}
