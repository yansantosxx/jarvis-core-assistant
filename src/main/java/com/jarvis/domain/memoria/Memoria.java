package com.jarvis.domain.memoria;

import java.time.Instant;
import java.util.Objects;

/**
 * Uma coisa que o Jarvis aprendeu sobre o usuário.
 */
public record Memoria(String id, String texto, CategoriaMemoria categoria, Instant criadaEm) {

    public Memoria {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(texto, "texto");
        Objects.requireNonNull(categoria, "categoria");
        Objects.requireNonNull(criadaEm, "criadaEm");
        if (id.isBlank() || texto.isBlank()) {
            throw new IllegalArgumentException("Memória precisa de id e texto.");
        }
    }
}
