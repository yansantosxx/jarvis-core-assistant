package com.jarvis.infrastructure.voice.elevenlabs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.voice.AudioFala;
import com.jarvis.domain.voice.FalhaDeVozException;
import com.jarvis.domain.voice.TextToSpeech;
import com.jarvis.infrastructure.voice.ErroHttp;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Síntese de fala pela API ElevenLabs ({@code POST /text-to-speech/{voice_id}}).
 * O formato de saída precisa ser PCM ({@code pcm_16000}, {@code pcm_22050}, {@code pcm_24000}...)
 * para que o áudio toque direto pelo {@code javax.sound}, sem decodificador de MP3.
 */
public class ElevenLabsTextToSpeech implements TextToSpeech {

    private static final Pattern FORMATO_PCM = Pattern.compile("pcm_(\\d{4,6})");
    private static final Duration TEMPO_LIMITE = Duration.ofSeconds(60);

    private final HttpClient http;
    private final ObjectMapper mapper;
    private final String chaveDaApi;
    private final String urlBase;
    private final String idDaVoz;
    private final String modelo;
    private final String formatoDeSaida;
    private final int taxaDeAmostragemHz;

    public ElevenLabsTextToSpeech(HttpClient http, ObjectMapper mapper, String chaveDaApi, String urlBase,
                                  String idDaVoz, String modelo, String formatoDeSaida) {
        this.http = Objects.requireNonNull(http, "http");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.chaveDaApi = chaveDaApi == null ? "" : chaveDaApi.trim();
        this.urlBase = urlBase.endsWith("/") ? urlBase.substring(0, urlBase.length() - 1) : urlBase;
        this.idDaVoz = idDaVoz == null ? "" : idDaVoz.trim();
        this.modelo = modelo;
        this.formatoDeSaida = formatoDeSaida;
        Matcher formato = FORMATO_PCM.matcher(formatoDeSaida);
        if (!formato.matches()) {
            throw new IllegalArgumentException("jarvis.elevenlabs.output-format deve ser PCM (ex.: pcm_24000), mas é '"
                    + formatoDeSaida + "'.");
        }
        this.taxaDeAmostragemHz = Integer.parseInt(formato.group(1));
    }

    @Override
    public AudioFala sintetizar(String texto) {
        if (chaveDaApi.isEmpty()) {
            throw new FalhaDeVozException(
                    "ELEVENLABS_API_KEY não configurada. Defina a variável de ambiente e reinicie o Jarvis.");
        }
        if (idDaVoz.isEmpty()) {
            throw new FalhaDeVozException(
                    "ELEVENLABS_VOICE_ID não configurado. Defina a variável de ambiente e reinicie o Jarvis.");
        }
        if (texto == null || texto.isBlank()) {
            throw new FalhaDeVozException("Não há texto para sintetizar.");
        }
        try {
            String corpo = mapper.writeValueAsString(Map.of("text", texto, "model_id", modelo));
            URI endereco = URI.create(urlBase + "/text-to-speech/"
                    + URLEncoder.encode(idDaVoz, StandardCharsets.UTF_8) + "?output_format=" + formatoDeSaida);
            HttpRequest requisicao = HttpRequest.newBuilder(endereco)
                    .timeout(TEMPO_LIMITE)
                    .header("xi-api-key", chaveDaApi)
                    .header("Content-Type", "application/json")
                    .header("Accept", "*/*")
                    .POST(HttpRequest.BodyPublishers.ofString(corpo, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<byte[]> resposta = http.send(requisicao, HttpResponse.BodyHandlers.ofByteArray());
            if (resposta.statusCode() / 100 != 2) {
                String erro = new String(resposta.body(), StandardCharsets.UTF_8);
                throw new FalhaDeVozException("Falha na síntese de voz (ElevenLabs) - "
                        + ErroHttp.descrever(mapper, resposta.statusCode(), erro));
            }
            if (resposta.body().length == 0) {
                throw new FalhaDeVozException("A ElevenLabs devolveu um áudio vazio.");
            }
            return new AudioFala(resposta.body(), taxaDeAmostragemHz);
        } catch (IOException e) {
            throw new FalhaDeVozException("Erro de comunicação com a ElevenLabs: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FalhaDeVozException("Síntese de voz interrompida.", e);
        }
    }
}
