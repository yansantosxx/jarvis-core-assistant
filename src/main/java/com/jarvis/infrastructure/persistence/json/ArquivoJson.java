package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Supplier;

/**
 * Lê e grava um arquivo JSON inteiro. A gravação vai para um temporário e depois é movida sobre o
 * original, então uma falha no meio nunca deixa o arquivo pela metade.
 */
final class ArquivoJson {

    private final ObjectMapper mapper;
    private final Path arquivo;

    ArquivoJson(ObjectMapper mapper, Path arquivo) {
        this.mapper = mapper;
        this.arquivo = arquivo.toAbsolutePath();
    }

    Path caminho() {
        return arquivo;
    }

    /** Se o arquivo ainda não existe, devolve {@code vazio.get()}. */
    <T> T ler(TypeReference<T> tipo, Supplier<T> vazio) {
        if (!Files.exists(arquivo)) {
            return vazio.get();
        }
        try {
            T lido = mapper.readValue(arquivo.toFile(), tipo);
            return lido == null ? vazio.get() : lido;
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível ler " + arquivo + ": " + e.getMessage(), e);
        }
    }

    void escrever(Object conteudo) {
        Path pasta = arquivo.getParent();
        try {
            Files.createDirectories(pasta);
            Path temporario = Files.createTempFile(pasta, "jarvis-", ".tmp");
            try {
                mapper.writeValue(temporario.toFile(), conteudo);
                try {
                    Files.move(temporario, arquivo, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temporario, arquivo, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporario);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível gravar " + arquivo + ": " + e.getMessage(), e);
        }
    }
}
