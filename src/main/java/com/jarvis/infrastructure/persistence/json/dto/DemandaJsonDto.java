package com.jarvis.infrastructure.persistence.json.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.jarvis.domain.demanda.Demanda;
import com.jarvis.domain.demanda.Prioridade;
import com.jarvis.domain.demanda.StatusDemanda;

/**
 * DTO de persistencia: espelha exatamente um item do arquivo {@code demandas.json}.
 * Fica na infraestrutura para que o dominio nao dependa de Jackson nem do formato do arquivo.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonPropertyOrder({"id", "titulo", "descricao", "prioridade", "status"})
public record DemandaJsonDto(
        String id,
        String titulo,
        String descricao,
        String prioridade,
        String status) {

    public Demanda toDomain() {
        return new Demanda(
                id,
                titulo,
                descricao,
                Prioridade.fromTexto(prioridade),
                StatusDemanda.fromTexto(status));
    }

    public static DemandaJsonDto fromDomain(Demanda demanda) {
        return new DemandaJsonDto(
                demanda.id(),
                demanda.titulo(),
                demanda.descricao(),
                demanda.prioridade().name(),
                demanda.status().name());
    }
}
