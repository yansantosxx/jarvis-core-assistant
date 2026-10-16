package com.jarvis.infrastructure.voice;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.voice.AudioFala;
import com.jarvis.domain.voice.FalhaDeVozException;
import com.jarvis.infrastructure.voice.elevenlabs.ElevenLabsTextToSpeech;
import com.jarvis.infrastructure.voice.whisper.MultipartFormData;
import com.jarvis.infrastructure.voice.whisper.WhisperSpeechToText;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Testa os clientes de Whisper e ElevenLabs contra um servidor HTTP local falso (JDK),
 * sem rede externa e sem chaves reais.
 */
class VozHttpTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newHttpClient();

    private static HttpServer iniciarServidor() throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        servidor.start();
        return servidor;
    }

    private static String urlBase(HttpServer servidor) {
        return "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    @Test
    void multipartContemCamposArquivoEDelimitadorFinal() {
        MultipartFormData formulario = new MultipartFormData()
                .campo("model", "whisper-1")
                .arquivo("file", "fala.wav", "audio/wav", new byte[]{1, 2, 3});

        String corpo = new String(formulario.bytes(), StandardCharsets.ISO_8859_1);
        String delimitador = formulario.contentType().substring(formulario.contentType().indexOf("boundary=") + 9);

        assertTrue(corpo.contains("name=\"model\"\r\n\r\nwhisper-1\r\n"));
        assertTrue(corpo.contains("name=\"file\"; filename=\"fala.wav\""));
        assertTrue(corpo.contains("Content-Type: audio/wav"));
        assertTrue(corpo.endsWith("--" + delimitador + "--\r\n"));
    }

    @Test
    void whisperEnviaChaveEArquivoEDevolveOTextoLimpo(@TempDir Path pasta) throws IOException {
        AtomicReference<String> autorizacao = new AtomicReference<>();
        AtomicReference<String> tipo = new AtomicReference<>();
        AtomicReference<String> corpoRecebido = new AtomicReference<>();
        HttpServer servidor = iniciarServidor();
        try {
            servidor.createContext("/audio/transcriptions", troca -> {
                autorizacao.set(troca.getRequestHeaders().getFirst("Authorization"));
                tipo.set(troca.getRequestHeaders().getFirst("Content-Type"));
                corpoRecebido.set(new String(troca.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1));
                byte[] resposta = "{\"text\": \"  olá, Jarvis  \"}".getBytes(StandardCharsets.UTF_8);
                troca.getResponseHeaders().add("Content-Type", "application/json");
                troca.sendResponseHeaders(200, resposta.length);
                troca.getResponseBody().write(resposta);
                troca.close();
            });
            Path wav = Files.write(pasta.resolve("fala.wav"), new byte[]{9, 8, 7});
            WhisperSpeechToText whisper = new WhisperSpeechToText(
                    http, mapper, "chave-de-teste", urlBase(servidor) + "/", "whisper-1", "pt");

            String texto = whisper.transcrever(wav);

            assertEquals("olá, Jarvis", texto);
            assertEquals("Bearer chave-de-teste", autorizacao.get());
            assertTrue(tipo.get().startsWith("multipart/form-data; boundary="));
            assertTrue(corpoRecebido.get().contains("name=\"language\"\r\n\r\npt"));
            assertTrue(corpoRecebido.get().contains("filename=\"fala.wav\""));
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void whisperTraduzErroDaApiSemVazarAChave(@TempDir Path pasta) throws IOException {
        HttpServer servidor = iniciarServidor();
        try {
            servidor.createContext("/audio/transcriptions", troca -> {
                byte[] erro = "{\"error\": {\"message\": \"Incorrect API key provided\"}}".getBytes(StandardCharsets.UTF_8);
                troca.sendResponseHeaders(401, erro.length);
                troca.getResponseBody().write(erro);
                troca.close();
            });
            Path wav = Files.write(pasta.resolve("fala.wav"), new byte[]{1});
            WhisperSpeechToText whisper = new WhisperSpeechToText(
                    http, mapper, "segredo-123", urlBase(servidor), "whisper-1", "pt");

            FalhaDeVozException falha = assertThrows(FalhaDeVozException.class, () -> whisper.transcrever(wav));

            assertTrue(falha.getMessage().contains("HTTP 401"));
            assertTrue(falha.getMessage().contains("Incorrect API key provided"));
            assertTrue(!falha.getMessage().contains("segredo-123"));
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void whisperSemChaveFalhaComMensagemClara(@TempDir Path pasta) throws IOException {
        WhisperSpeechToText whisper = new WhisperSpeechToText(
                http, mapper, "", "http://127.0.0.1:1", "whisper-1", "pt");
        Path wav = Files.write(pasta.resolve("fala.wav"), new byte[]{1});

        FalhaDeVozException falha = assertThrows(FalhaDeVozException.class, () -> whisper.transcrever(wav));

        assertTrue(falha.getMessage().contains("OPENAI_API_KEY"));
    }

    @Test
    void elevenLabsPedePcmComAChaveEDevolveAudioNaTaxaCerta() throws IOException {
        AtomicReference<String> chave = new AtomicReference<>();
        AtomicReference<String> consulta = new AtomicReference<>();
        AtomicReference<String> corpoRecebido = new AtomicReference<>();
        HttpServer servidor = iniciarServidor();
        try {
            servidor.createContext("/text-to-speech/voz123", troca -> {
                chave.set(troca.getRequestHeaders().getFirst("xi-api-key"));
                consulta.set(troca.getRequestURI().getQuery());
                corpoRecebido.set(new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] audio = {1, 0, 2, 0, 3, 0};
                troca.sendResponseHeaders(200, audio.length);
                troca.getResponseBody().write(audio);
                troca.close();
            });
            ElevenLabsTextToSpeech tts = new ElevenLabsTextToSpeech(
                    http, mapper, "chave-el", urlBase(servidor), "voz123", "eleven_multilingual_v2", "pcm_24000");

            AudioFala audio = tts.sintetizar("Bom dia, senhor.");

            assertEquals(24000, audio.taxaDeAmostragemHz());
            assertEquals(6, audio.pcm().length);
            assertEquals("chave-el", chave.get());
            assertEquals("output_format=pcm_24000", consulta.get());
            assertEquals("eleven_multilingual_v2", mapper.readTree(corpoRecebido.get()).path("model_id").asText());
            assertEquals("Bom dia, senhor.", mapper.readTree(corpoRecebido.get()).path("text").asText());
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void elevenLabsTraduzErroDeDetalhe() throws IOException {
        HttpServer servidor = iniciarServidor();
        try {
            servidor.createContext("/text-to-speech/voz123", troca -> {
                byte[] erro = "{\"detail\": {\"status\": \"invalid_api_key\", \"message\": \"Invalid API key\"}}"
                        .getBytes(StandardCharsets.UTF_8);
                troca.sendResponseHeaders(401, erro.length);
                troca.getResponseBody().write(erro);
                troca.close();
            });
            ElevenLabsTextToSpeech tts = new ElevenLabsTextToSpeech(
                    http, mapper, "x", urlBase(servidor), "voz123", "eleven_multilingual_v2", "pcm_24000");

            FalhaDeVozException falha = assertThrows(FalhaDeVozException.class, () -> tts.sintetizar("Olá"));

            assertTrue(falha.getMessage().contains("HTTP 401: Invalid API key"));
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void elevenLabsExigeChaveVozEFormatoPcm() {
        ElevenLabsTextToSpeech semChave = new ElevenLabsTextToSpeech(
                http, mapper, "", "http://127.0.0.1:1", "voz", "m", "pcm_24000");
        ElevenLabsTextToSpeech semVoz = new ElevenLabsTextToSpeech(
                http, mapper, "k", "http://127.0.0.1:1", "", "m", "pcm_24000");

        assertTrue(assertThrows(FalhaDeVozException.class, () -> semChave.sintetizar("oi"))
                .getMessage().contains("ELEVENLABS_API_KEY"));
        assertTrue(assertThrows(FalhaDeVozException.class, () -> semVoz.sintetizar("oi"))
                .getMessage().contains("ELEVENLABS_VOICE_ID"));
        assertThrows(IllegalArgumentException.class, () -> new ElevenLabsTextToSpeech(
                http, mapper, "k", "http://127.0.0.1:1", "voz", "m", "mp3_44100_128"));
    }

    @Test
    void whisperLocalNaoPedeChaveENaoEnviaAutorizacao(@TempDir Path pasta) throws IOException {
        AtomicReference<String> autorizacao = new AtomicReference<>("(nao chamou)");
        HttpServer servidor = iniciarServidor();
        try {
            servidor.createContext("/v1/audio/transcriptions", troca -> {
                autorizacao.set(String.valueOf(troca.getRequestHeaders().getFirst("Authorization")));
                troca.getRequestBody().readAllBytes();
                byte[] resposta = "{\"text\": \"ola local\"}".getBytes(StandardCharsets.UTF_8);
                troca.sendResponseHeaders(200, resposta.length);
                troca.getResponseBody().write(resposta);
                troca.close();
            });
            Path wav = Files.write(pasta.resolve("fala.wav"), new byte[]{1});
            WhisperSpeechToText local = new WhisperSpeechToText(
                    http, mapper, "", urlBase(servidor) + "/v1", "whisper-1", "pt", false, "");

            assertEquals("ola local", local.transcrever(wav));
            assertEquals("null", autorizacao.get());
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void whisperDeNuvemCitaAVariavelDeAmbienteCerta(@TempDir Path pasta) throws IOException {
        WhisperSpeechToText groq = new WhisperSpeechToText(
                http, mapper, "", "http://127.0.0.1:1", "whisper-large-v3-turbo", "pt", true, "GROQ_API_KEY");
        Path wav = Files.write(pasta.resolve("fala.wav"), new byte[]{1});

        FalhaDeVozException falha = assertThrows(FalhaDeVozException.class, () -> groq.transcrever(wav));

        assertTrue(falha.getMessage().contains("GROQ_API_KEY"));
    }
}
