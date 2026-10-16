package com.jarvis.infrastructure.provedor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.provedor.Disponibilidade;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SondasTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newHttpClient();

    private static HttpServer servidor(String caminho, int status, String corpo) throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        servidor.createContext(caminho, troca -> {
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

    private static int portaLivreFechada() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        }
    }

    @Test
    void ollamaNoArComOModeloBaixadoEstaDisponivel() throws IOException {
        HttpServer servidor = servidor("/api/tags", 200,
                "{\"models\":[{\"name\":\"llama3.1:8b\"},{\"name\":\"qwen3:8b\"}]}");
        try {
            assertTrue(Sondas.ollama(http, mapper, url(servidor), "llama3.1:8b").disponivel());
            assertTrue(Sondas.ollama(http, mapper, url(servidor) + "/", "qwen3:8b").disponivel());
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void ollamaSemOModeloAvisaQualComandoRodar() throws IOException {
        HttpServer servidor = servidor("/api/tags", 200, "{\"models\":[{\"name\":\"qwen3:8b\"}]}");
        try {
            Disponibilidade situacao = Sondas.ollama(http, mapper, url(servidor), "llama3.1:8b");

            assertFalse(situacao.disponivel());
            assertTrue(situacao.motivo().contains("ollama pull llama3.1:8b"));
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void ollamaDesligadoAvisaParaAbrirOAplicativo() throws IOException {
        Disponibilidade situacao = Sondas.ollama(http, mapper, "http://127.0.0.1:" + portaLivreFechada(), "llama3.1:8b");

        assertFalse(situacao.disponivel());
        assertTrue(situacao.motivo().contains("Ollama"));
    }

    @Test
    void modeloSemEtiquetaEquivaleAoLatest() {
        assertTrue(Sondas.mesmoModelo("llama3.1:latest", "llama3.1"));
        assertFalse(Sondas.mesmoModelo("llama3.1:8b", "llama3.1:70b"));
        assertTrue(Sondas.mesmoModelo("LLAMA3.1:8B", "llama3.1:8b"));
    }

    @Test
    void servidorLocalDeVozEstaNoArComQualquerRespostaHttp() throws IOException {
        HttpServer servidor = servidor("/", 404, "nada");
        try {
            assertTrue(Sondas.servidorNoAr(http, "o servidor", Sondas.raizDe(url(servidor) + "/v1"), "inicie").disponivel());
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void servidorLocalDeVozForaDoArExplicaComoIniciar() throws IOException {
        Disponibilidade situacao = Sondas.servidorNoAr(http, "o servidor do whisper.cpp",
                "http://127.0.0.1:" + portaLivreFechada() + "/", "inicie o whisper-server");

        assertFalse(situacao.disponivel());
        assertTrue(situacao.motivo().contains("whisper-server"));
    }

    @Test
    void raizTiraOCaminhoDaUrlBase() {
        assertEquals("http://127.0.0.1:8081/", Sondas.raizDe("http://127.0.0.1:8081/v1"));
    }

    @Test
    void chavesDeNuvemExigemAVariavel() {
        assertFalse(Sondas.chave("", "GROQ_API_KEY").disponivel());
        assertTrue(Sondas.chave("", "GROQ_API_KEY").motivo().contains("GROQ_API_KEY"));
        assertTrue(Sondas.chave("abc", "GROQ_API_KEY").disponivel());
        assertFalse(Sondas.chaveEVoz("abc", "").disponivel());
        assertTrue(Sondas.chaveEVoz("abc", "voz1").disponivel());
    }

    @Test
    void piperExigeExecutavelEVozInstalados(@TempDir Path pasta) throws IOException {
        Path exe = pasta.resolve("piper.exe");
        Path voz = pasta.resolve("voz.onnx");

        assertFalse(Sondas.arquivos("o Piper", exe, voz).disponivel());
        Files.write(exe, new byte[]{1});
        assertFalse(Sondas.arquivos("o Piper", exe, voz).disponivel());
        Files.write(voz, new byte[]{1});
        assertTrue(Sondas.arquivos("o Piper", exe, voz).disponivel());
    }
}
