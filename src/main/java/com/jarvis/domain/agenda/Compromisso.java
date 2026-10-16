package com.jarvis.domain.agenda;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;

/**
 * Compromisso da agenda do usuário. Imutável; sempre começa e termina no mesmo dia.
 */
public record Compromisso(
        String id,
        String titulo,
        LocalDate data,
        LocalTime inicio,
        LocalTime fim,
        String local) {

    public Compromisso {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(inicio, "inicio");
        Objects.requireNonNull(fim, "fim");
        if (titulo == null || titulo.isBlank()) {
            throw new IllegalArgumentException("O título do compromisso é obrigatório.");
        }
        if (!fim.isAfter(inicio)) {
            throw new IllegalArgumentException("O horário de término deve ser depois do horário de início.");
        }
        titulo = titulo.trim();
        local = local == null ? "" : local.trim();
    }

    /** Dois compromissos conflitam se os intervalos se sobrepõem; encostar (fim = início) não conflita. */
    public boolean conflitaCom(Compromisso outro) {
        return data.equals(outro.data) && inicio.isBefore(outro.fim) && outro.inicio.isBefore(fim);
    }

    public LocalDateTime terminaEm() {
        return LocalDateTime.of(data, fim);
    }
}
