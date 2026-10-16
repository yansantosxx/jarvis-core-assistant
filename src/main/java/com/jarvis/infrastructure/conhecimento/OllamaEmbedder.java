package com.jarvis.infrastructure.conhecimento;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.conhecimento.Embedder;
import com.jarvis.domain.conhecimento.FalhaDeEmbeddingException;
import com.jarvis.domain.conhecimento.Similaridade;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;

/**
 * Embeddings locais pelo Ollama ({@code POST /api/embed}), por padrão com o modelo
 * {@code nomic-embed-text}. Gratuito, sem chave e sem sair da máquina.
 */
public class OllamaEmbedder implements Embedder {

    private static final Duration TEMPO_LIMITE = Duration.ofSeconds(30);
    private static final int TAMANHO_MAXIMO_DO_TEXTO = 6000;

    private final HttpClient http;
    private final ObjectMapper mapper;
    private final String urlBase;
    private final String modelo;

    public OllamaEmbedder(HttpClient http, ObjectMapper mapper, String urlBase, String modelo) {
        this.http = Objects.requireNonNull(http, "http");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.urlBase = urlBase.endsWith("/") ? urlBase.substring(0, urlBase.length() - 1) : urlBase;
        this.modelo = modelo;
    }

    @Override
    public float[] vetorizar(String texto) {
        String entrada = texto.length() > TAMANHO_MAXIMO_DO_TEXTO ? texto.substring(0, TAMANHO_MAXIMO_DO_TEXTO) : texto;
        try {
            String corpo = mapper.writeValueAsString(Map.of("model", modelo, "input", entrada));
            HttpRequest requisicao = HttpRequest.newBuilder(URI.create(urlBase + "/api/embed"))
                    .timeout(TEMPO_LIMITE)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(corpo, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> resposta = http.send(requisicao, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resposta.statusCode() == 404) {
                throw new FalhaDeEmbeddingException("O modelo de embeddings '" + modelo
                        + "' não foi baixado. Rode: ollama pull " + modelo);
            }
            if (resposta.statusCode() / 100 != 2) {
                throw new FalhaDeEmbeddingException("O Ollama respondeu HTTP " + resposta.statusCode() + " aos embeddings.");
            }
            JsonNode vetores = mapper.readTree(resposta.body()).path("embeddings");
            if (!vetores.isArray() || vetores.isEmpty() || !vetores.get(0).isArray() || vetores.get(0).isEmpty()) {
                throw new FalhaDeEmbeddingException("Resposta de embeddings inesperada do Ollama.");
            }
            JsonNode numeros = vetores.get(0);
            float[] vetor = new float[numeros.size()];
            for (int i = 0; i < vetor.length; i++) {
                vetor[i] = (float) numeros.get(i).asDouble();
            }
            return Similaridade.normalizar(vetor);
        } catch (IOException e) {
            throw new FalhaDeEmbeddingException("Não foi possível falar com o Ollama em " + urlBase + ".", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FalhaDeEmbeddingException("Embedding interrompido.", e);
        }
    }
}
