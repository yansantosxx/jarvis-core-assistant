package com.jarvis.domain.lembrete;

import java.time.LocalDateTime;

/** Um aviso marcado para uma data e hora (no relógio local), que pode se repetir. */
public record Lembrete(String id, String texto, LocalDateTime quando, Recorrencia recorrencia) {

    public Lembrete {
        recorrencia = recorrencia == null ? Recorrencia.NENHUMA : recorrencia;
    }

    public Lembrete em(LocalDateTime novoQuando) {
        return new Lembrete(id, texto, novoQuando, recorrencia);
    }
}
