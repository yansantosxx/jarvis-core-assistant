package com.jarvis.infrastructure.arquivos;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.RegraDeNegocioException;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.imageio.ImageIO;

/**
 * Lê prints e fotos com um modelo de visão do Ollama ({@code POST /api/chat} com a imagem), por padrão o
 * qwen2.5vl:7b. A imagem é reduzida para no máximo {@value #LADO_MAXIMO} pixels no lado maior (texto de tela
 * continua legível e cabe na placa de vídeo). Pede {@code keep_alive} curto: numa placa de 8 GB o modelo de
 * visão e o de conversa não cabem juntos, e assim o de conversa volta logo.
 */
public class LeitorDeImagem {

    static final int LADO_MAXIMO = 1600;
    private static final int BYTES_MAXIMOS = 25 * 1024 * 1024;

    static final String PEDIDO = "Transcreva todo o texto visível nesta imagem, na ordem de leitura, sem inventar nada. "
            + "Depois, em até 3 frases em português, diga o que ela mostra. Se for boleto, conta ou nota, destaque valor, vencimento, "
            + "quem recebe e a linha digitável. Se alguma parte estiver ilegível, diga que está ilegível.";

    private final HttpClient http;
    private final ObjectMapper json;
    private final String urlBase;
    private final String modelo;
    private final Duration tempoLimite;

    public LeitorDeImagem(HttpClient http, ObjectMapper json, String urlBase, String modelo, Duration tempoLimite) {
        this.http = Objects.requireNonNull(http, "http");
        this.json = Objects.requireNonNull(json, "json");
        this.urlBase = urlBase.endsWith("/") ? urlBase.substring(0, urlBase.length() - 1) : urlBase;
        this.modelo = modelo;
        this.tempoLimite = tempoLimite;
    }

    public String modelo() {
        return modelo;
    }

    /** A transcrição e a descrição da imagem, pelo modelo de visão. */
    public String ler(byte[] imagem) {
        if (imagem == null || imagem.length == 0) {
            throw new RegraDeNegocioException("A imagem está vazia.");
        }
        if (imagem.length > BYTES_MAXIMOS) {
            throw new RegraDeNegocioException("A imagem é grande demais (máximo " + BYTES_MAXIMOS / (1024 * 1024) + " MB).");
        }
        String base64 = Base64.getEncoder().encodeToString(reduzir(imagem));
        try {
            String corpo = json.writeValueAsString(Map.of(
                    "model", modelo,
                    "stream", false,
                    "keep_alive", "1m",
                    "options", Map.of("temperature", 0.1, "num_ctx", 8192),
                    "messages", List.of(Map.of("role", "user", "content", PEDIDO, "images", List.of(base64)))));
            HttpRequest pedido = HttpRequest.newBuilder(URI.create(urlBase + "/api/chat"))
                    .timeout(tempoLimite)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(corpo, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> resposta = http.send(pedido, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resposta.statusCode() == 404) {
                throw new RegraDeNegocioException("O modelo de visão " + modelo + " não está baixado. Rode: ollama pull " + modelo);
            }
            if (resposta.statusCode() / 100 != 2) {
                String erro = json.readTree(resposta.body()).path("error").asText("");
                throw new RegraDeNegocioException("O Ollama não leu a imagem (HTTP " + resposta.statusCode() + (erro.isBlank() ? "" : ": " + erro) + ").");
            }
            JsonNode conteudo = json.readTree(resposta.body()).path("message").path("content");
            String texto = conteudo.asText("").replaceAll("(?s)<think>.*?</think>", "").strip();
            if (texto.isEmpty()) {
                throw new RegraDeNegocioException("O modelo de visão não devolveu nada para esta imagem.");
            }
            return texto;
        } catch (IOException e) {
            String motivo = e instanceof HttpTimeoutException
                    ? "o modelo de visão demorou mais de " + tempoLimite.toSeconds() + " segundos (na primeira vez ele carrega na placa; tente de novo)"
                    : "não consegui falar com o Ollama em " + urlBase + " (ele está aberto?)";
            throw new RegraDeNegocioException("Não li a imagem: " + motivo + ".");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RegraDeNegocioException("A leitura da imagem foi interrompida.");
        }
    }

    /** Reduz para no máximo {@link #LADO_MAXIMO} no lado maior e devolve PNG; se não for uma imagem que o Java lê, manda como veio. */
    static byte[] reduzir(byte[] imagem) {
        try {
            BufferedImage original = ImageIO.read(new ByteArrayInputStream(imagem));
            if (original == null) {
                return imagem;
            }
            int maior = Math.max(original.getWidth(), original.getHeight());
            if (maior <= LADO_MAXIMO) {
                return imagem;
            }
            double k = LADO_MAXIMO / (double) maior;
            int w = Math.max(1, (int) Math.round(original.getWidth() * k));
            int h = Math.max(1, (int) Math.round(original.getHeight() * k));
            BufferedImage menor = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = menor.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(original, 0, 0, w, h, null);
            g.dispose();
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(menor, "png", png);
            return png.toByteArray();
        } catch (IOException | RuntimeException e) {
            return imagem;
        }
    }
}
