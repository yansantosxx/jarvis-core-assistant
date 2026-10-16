package com.jarvis.domain.pessoa;

import java.time.Instant;
import java.util.Objects;

/**
 * Um momento entre o usuário e alguém.
 *
 * @param origem {@code conversa} (o usuário contou) ou {@code ambiente} (ouvida pela escuta ambiente)
 */
public record Interacao(Instant quando, String resumo, Tom tom, String origem) {

    public Interacao {
        Objects.requireNonNull(quando, "quando");
        Objects.requireNonNull(resumo, "resumo");
        Objects.requireNonNull(tom, "tom");
        Objects.requireNonNull(origem, "origem");
    }
}
