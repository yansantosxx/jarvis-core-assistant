package com.jarvis.infrastructure.conhecimento;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.conhecimento.FalhaDeEmbeddingException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OllamaEmbedderTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newHttpClient();

    private static HttpServer servidor(int status, String corpo, AtomicReference<String> recebido) throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        servidor.createContext("/api/embed", troca -> {
            if (recebido != null) {
                recebido.set(new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            }
            byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
            troca.sendResponseHeaders(status, bytes.length);
            troca.getResponseBody().write(bytes);
            troca.close();
        });
        servidor.start();
        return servidor;
    }

    private static String url(HttpServer servidor) {
        return "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    @Test
    void enviaModeloETextoEDevolveVetorNormalizado() throws IOException {
        AtomicReference<String> recebido = new AtomicReference<>();
        HttpServer servidor = servidor(200, "{\"embeddings\":[[3.0,4.0]]}", recebido);
        try {
            float[] vetor = new OllamaEmbedder(http, mapper, url(servidor) + "/", "nomic-embed-text").vetorizar("olá, mundo");

            assertEquals(0.6, vetor[0], 0.0001);
            assertEquals(0.8, vetor[1], 0.0001);
            assertEquals("nomic-embed-text", mapper.readTree(recebido.get()).path("model").asText());
            assertEquals("olá, mundo", mapper.readTree(recebido.get()).path("input").asText());
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void modeloNaoBaixadoDizQualComandoRodar() throws IOException {
        HttpServer servidor = servidor(404, "{\"error\":\"model not found\"}", null);
        try {
            FalhaDeEmbeddingException falha = assertThrows(FalhaDeEmbeddingException.class,
                    () -> new OllamaEmbedder(http, mapper, url(servidor), "nomic-embed-text").vetorizar("x"));

            assertTrue(falha.getMessage().contains("ollama pull nomic-embed-text"));
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void respostaEstranhaEErroDoServidorViramFalhaDeEmbedding() throws IOException {
        HttpServer vazio = servidor(200, "{\"embeddings\":[]}", null);
        HttpServer quebrado = servidor(500, "boom", null);
        try {
            assertThrows(FalhaDeEmbeddingException.class,
                    () -> new OllamaEmbedder(http, mapper, url(vazio), "m").vetorizar("x"));
            assertTrue(assertThrows(FalhaDeEmbeddingException.class,
                    () -> new OllamaEmbedder(http, mapper, url(quebrado), "m").vetorizar("x")).getMessage().contains("500"));
        } finally {
            vazio.stop(0);
            quebrado.stop(0);
        }
    }

    @Test
    void ollamaDesligadoViraFalhaDeEmbedding() throws IOException {
        int porta;
        try (ServerSocket socket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            porta = socket.getLocalPort();
        }

        FalhaDeEmbeddingException falha = assertThrows(FalhaDeEmbeddingException.class,
                () -> new OllamaEmbedder(http, mapper, "http://127.0.0.1:" + porta, "m").vetorizar("x"));

        assertTrue(falha.getMessage().contains("Ollama"));
    }
}
