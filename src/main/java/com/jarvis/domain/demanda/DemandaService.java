package com.jarvis.domain.demanda;

import java.util.List;
import java.util.Objects;

/**
 * Regras de negócio da base de conhecimento de demandas.
 */
public class DemandaService {

    private final DemandaRepository repository;

    public DemandaService(DemandaRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public List<Demanda> listarTodas() {
        return repository.listarTodas();
    }

    public List<Demanda> buscarPorPrioridade(Prioridade prioridade) {
        Objects.requireNonNull(prioridade, "prioridade");
        return repository.listarTodas().stream()
                .filter(demanda -> demanda.prioridade() == prioridade)
                .toList();
    }

    public Demanda buscarPorId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Informe o ID da demanda.");
        }
        return repository.buscarPorId(id)
                .orElseThrow(() -> new DemandaNaoEncontradaException(id.trim()));
    }

    /**
     * Atualiza o status e persiste a alteração. Se o status já for o informado, nada é gravado.
     */
    public synchronized Demanda atualizarStatus(String id, StatusDemanda novoStatus) {
        Objects.requireNonNull(novoStatus, "novoStatus");
        Demanda atual = buscarPorId(id);
        if (atual.status() == novoStatus) {
            return atual;
        }
        Demanda atualizada = atual.comStatus(novoStatus);
        repository.salvar(atualizada);
        return atualizada;
    }
}
