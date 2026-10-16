package com.jarvis.domain.demanda;

import java.util.Objects;

/**
 * Entidade de dominio: uma demanda da base de conhecimento do usuario.
 * Imutavel; mudancas de estado geram uma nova instancia.
 */
public record Demanda(
        String id,
        String titulo,
        String descricao,
        Prioridade prioridade,
        StatusDemanda status) {

    public Demanda {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(titulo, "titulo");
        Objects.requireNonNull(prioridade, "prioridade");
        Objects.requireNonNull(status, "status");
        descricao = descricao == null ? "" : descricao;
    }

    public Demanda comStatus(StatusDemanda novoStatus) {
        return new Demanda(id, titulo, descricao, prioridade, novoStatus);
    }
}
