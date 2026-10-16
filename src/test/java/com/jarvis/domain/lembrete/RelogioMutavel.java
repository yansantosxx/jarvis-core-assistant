package com.jarvis.domain.lembrete;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Relógio de teste que o teste pode avançar. */
public final class RelogioMutavel extends Clock {

    private Instant agora;

    public RelogioMutavel(LocalDateTime inicio) {
        this.agora = inicio.toInstant(ZoneOffset.UTC);
    }

    public void avancar(Duration d) {
        agora = agora.plus(d);
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }

    @Override
    public Instant instant() {
        return agora;
    }
}
