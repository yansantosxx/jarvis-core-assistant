package com.jarvis.infrastructure.voice.whisper;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.voice.CorretorDoNomeNaFala;
import com.jarvis.domain.voice.FalhaDeVozException;
import com.jarvis.domain.voice.SpeechToText;
import com.jarvis.domain.voice.VocabularioDeFala;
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
 * Transcrição de fala por qualquer servidor compatível com a API de transcrição da OpenAI
 * ({@code POST {base}/audio/transcriptions}): OpenAI, Groq ou o servidor local do whisper.cpp.
 * Os servidores locais não exigem chave.
 */
public class WhisperSpeechToText implements SpeechToText {

    private static final Duration TEMPO_LIMITE = Duration.ofSeconds(60);

    private final HttpClient http;
    private final ObjectMapper mapper;
    private final String chaveDaApi;
    private final String urlBase;
    private final String modelo;
    private final String idioma;
    private final boolean exigeChave;
    private final String nomeDaVariavel;
    private String dica = "";
    private VocabularioDeFala vocabulario;

    /** Versão para a API da OpenAI: exige {@code OPENAI_API_KEY}. */
    public WhisperSpeechToText(HttpClient http, ObjectMapper mapper, String chaveDaApi,
                               String urlBase, String modelo, String idioma) {
        this(http, mapper, chaveDaApi, urlBase, modelo, idioma, true, "OPENAI_API_KEY");
    }

    /**
     * @param exigeChave     {@code false} para servidor local (whisper.cpp): sem chave, sem cabeçalho de autorização
     * @param nomeDaVariavel variável de ambiente citada na mensagem quando a chave falta
     */
    public WhisperSpeechToText(HttpClient http, ObjectMapper mapper, String chaveDaApi,
                               String urlBase, String modelo, String idioma,
                               boolean exigeChave, String nomeDaVariavel) {
        this.exigeChave = exigeChave;
        this.nomeDaVariavel = nomeDaVariavel;
        this.http = Objects.requireNonNull(http, "http");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.chaveDaApi = chaveDaApi == null ? "" : chaveDaApi.trim();
        this.urlBase = urlBase.endsWith("/") ? urlBase.substring(0, urlBase.length() - 1) : urlBase;
        this.modelo = modelo;
        this.idioma = idioma == null ? "" : idioma.trim();
    }

    /** Texto de apoio enviado ao Whisper (campo {@code prompt}): ajuda a acertar nomes como "Jarvis". */
    public WhisperSpeechToText comDica(String texto) {
        this.dica = texto == null ? "" : texto.trim();
        return this;
    }

    /** Vocabulário do dono: a dica passa a incluir os nomes e termos dele, e o texto sai com eles corrigidos. */
    public WhisperSpeechToText comVocabulario(VocabularioDeFala vocabulario) {
        this.vocabulario = vocabulario;
        return this;
    }

    @Override
    public String transcrever(Path arquivoWav) {
        if (exigeChave && chaveDaApi.isEmpty()) {
            throw new FalhaDeVozException(
                    nomeDaVariavel + " não configurada. Defina a variável de ambiente e reinicie o Jarvis.");
        }
        try {
            MultipartFormData formulario = new MultipartFormData()
                    .campo("model", modelo)
                    .campo("response_format", "json")
                    .campo("temperature", "0");   // sem sorteio: a mesma fala dá sempre o mesmo texto
            if (!idioma.isEmpty()) {
                formulario.campo("language", idioma);
            }
            String apoio = vocabulario != null ? vocabulario.dica() : dica;
            if (!apoio.isEmpty()) {
                formulario.campo("prompt", apoio);
            }
            formulario.arquivo("file", arquivoWav.getFileName().toString(), "audio/wav",
                    Files.readAllBytes(arquivoWav));

            HttpRequest.Builder construtor = HttpRequest.newBuilder(URI.create(urlBase + "/audio/transcriptions"))
                    .timeout(TEMPO_LIMITE)
                    .header("Content-Type", formulario.contentType())
                    .POST(HttpRequest.BodyPublishers.ofByteArray(formulario.bytes()));
            if (!chaveDaApi.isEmpty()) {
                construtor.header("Authorization", "Bearer " + chaveDaApi);
            }
            HttpRequest requisicao = construtor.build();

            HttpResponse<String> resposta =
                    http.send(requisicao, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resposta.statusCode() / 100 != 2) {
                throw new FalhaDeVozException("Falha na transcrição - "
                        + ErroHttp.descrever(mapper, resposta.statusCode(), resposta.body()));
            }
            String texto = mapper.readTree(resposta.body()).path("text").asText("").trim();
            return vocabulario != null ? vocabulario.corrigir(texto) : CorretorDoNomeNaFala.corrigir(texto);
        } catch (IOException e) {
            throw new FalhaDeVozException("Erro de comunicação com o Whisper: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FalhaDeVozException("Transcrição interrompida.", e);
        }
    }
}
