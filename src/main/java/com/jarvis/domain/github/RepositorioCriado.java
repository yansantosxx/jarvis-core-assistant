package com.jarvis.domain.github;

/**
 * Resultado de uma criação bem-sucedida de repositório.
 */
public record RepositorioCriado(String nomeCompleto, String url, boolean privado) {
}
