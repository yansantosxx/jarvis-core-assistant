package com.jarvis.infrastructure.voice.whisper;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.voice.FalhaDeVozException;
import com.jarvis.domain.voice.SpeechToText;
import com.jarvis.infrastructure.voice.ErroHttp;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;

/**
 * Transcrição de fala pela API OpenAI Whisper ({@code POST /audio/transcriptions}).
 */
public class WhisperSpeechToText implements SpeechToText {

    private static final Duration TEMPO_LIMITE = Duration.ofSeconds(60);

    private final HttpClient http;
    private final ObjectMapper mapper;
    private final String chaveDaApi;
    private final String urlBase;
    private final String modelo;
    private final String idioma;

    public WhisperSpeechToText(HttpClient http, ObjectMapper mapper, String chaveDaApi,
                               String urlBase, String modelo, String idioma) {
        this.http = Objects.requireNonNull(http, "http");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.chaveDaApi = chaveDaApi == null ? "" : chaveDaApi.trim();
        this.urlBase = urlBase.endsWith("/") ? urlBase.substring(0, urlBase.length() - 1) : urlBase;
        this.modelo = modelo;
        this.idioma = idioma == null ? "" : idioma.trim();
    }

    @Override
    public String transcrever(Path arquivoWav) {
        if (chaveDaApi.isEmpty()) {
            throw new FalhaDeVozException(
                    "OPENAI_API_KEY não configurada. Defina a variável de ambiente e reinicie o Jarvis.");
        }
        try {
            MultipartFormData formulario = new MultipartFormData()
                    .campo("model", modelo)
                    .campo("response_format", "json");
            if (!idioma.isEmpty()) {
                formulario.campo("language", idioma);
            }
            formulario.arquivo("file", arquivoWav.getFileName().toString(), "audio/wav",
                    Files.readAllBytes(arquivoWav));

            HttpRequest requisicao = HttpRequest.newBuilder(URI.create(urlBase + "/audio/transcriptions"))
                    .timeout(TEMPO_LIMITE)
                    .header("Authorization", "Bearer " + chaveDaApi)
                    .header("Content-Type", formulario.contentType())
                    .POST(HttpRequest.BodyPublishers.ofByteArray(formulario.bytes()))
                    .build();

            HttpResponse<String> resposta =
                    http.send(requisicao, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resposta.statusCode() / 100 != 2) {
                throw new FalhaDeVozException("Falha na transcrição (Whisper) - "
                        + ErroHttp.descrever(mapper, resposta.statusCode(), resposta.body()));
            }
            return mapper.readTree(resposta.body()).path("text").asText("").trim();
        } catch (IOException e) {
            throw new FalhaDeVozException("Erro de comunicação com o Whisper: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FalhaDeVozException("Transcrição interrompida.", e);
        }
    }
}
