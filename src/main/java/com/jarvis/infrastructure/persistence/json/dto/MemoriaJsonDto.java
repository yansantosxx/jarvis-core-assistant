package com.jarvis.infrastructure.persistence.json.dto;

import com.jarvis.domain.memoria.CategoriaMemoria;
import com.jarvis.domain.memoria.Memoria;

import java.time.Instant;

/** Formato da memória no arquivo JSON. */
public record MemoriaJsonDto(String id, String texto, String categoria, String criadaEm) {

    public static MemoriaJsonDto fromDomain(Memoria m) {
        return new MemoriaJsonDto(m.id(), m.texto(), m.categoria().name(), m.criadaEm().toString());
    }

    public Memoria toDomain() {
        return new Memoria(id, texto, CategoriaMemoria.valueOf(categoria), Instant.parse(criadaEm));
    }
}
