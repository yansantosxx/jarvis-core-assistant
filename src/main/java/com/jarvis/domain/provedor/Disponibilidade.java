package com.jarvis.domain.provedor;

import java.util.Objects;

/**
 * Resultado da verificação de uma lâmpada: pode ser acesa agora? Se não, diz o motivo
 * em linguagem simples (ex.: "Ollama não está rodando em http://localhost:11434").
 */
public record Disponibilidade(boolean disponivel, String motivo) {

    public Disponibilidade {
        Objects.requireNonNull(motivo, "motivo");
    }

    public static Disponibilidade ok() {
        return new Disponibilidade(true, "");
    }

    public static Disponibilidade indisponivel(String motivo) {
        return new Disponibilidade(false, motivo);
    }
}
