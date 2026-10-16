package com.jarvis.infrastructure.general;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** Lê os arquivos de {@code resources/prompts/<nome>.txt}. */
public final class LeitorDePrompts {

    private LeitorDePrompts() {
    }

    public static String ler(String nome) {
        String caminho = "prompts/" + nome + ".txt";
        try (InputStream in = LeitorDePrompts.class.getClassLoader().getResourceAsStream(caminho)) {
            if (in == null) {
                throw new IllegalStateException("Arquivo de prompt não encontrado: " + caminho);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Não consegui ler " + caminho, e);
        }
    }
}
