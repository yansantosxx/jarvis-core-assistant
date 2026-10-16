package com.jarvis.domain.impedimento;

import org.junit.jupiter.api.Test;

import java.net.ConnectException;
import java.net.http.HttpTimeoutException;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ExplicadorDeFalhasTest {

    private static String texto(Throwable e) {
        return ExplicadorDeFalhas.explicar(e).texto();
    }

    @Test
    void ollamaForaDoArExplicaOQueAbrir() {
        String t = texto(new RuntimeException("falha", new ConnectException("Connection refused: localhost/127.0.0.1:11434")));

        assertTrue(t.contains("Ollama") && t.contains("não está rodando") && t.contains("Abra o aplicativo Ollama"), t);
    }

    @Test
    void conexaoRecusadaDeOutroServicoNaoCulpaOOllama() {
        String t = texto(new RuntimeException(new ConnectException("Connection refused: api.groq.com")));

        assertTrue(t.contains("conexão recusada") && !t.contains("Ollama não"), t);
    }

    @Test
    void modeloNaoBaixadoDizOComando() {
        String t = texto(new RuntimeException("model 'llama3.1:8b' not found, try pulling it first"));

        assertTrue(t.contains("ollama pull llama3.1:8b"), t);
    }

    @Test
    void modeloSemFerramentasSugereOutro() {
        String t = texto(new RuntimeException("registry.ollama.ai/library/gemma:2b does not support tools"));

        assertTrue(t.contains("não aceita ferramentas") && t.contains("qwen2.5:7b"), t);
    }

    @Test
    void tempoEsgotadoAchadoNaCausaMaisFunda() {
        String t = texto(new RuntimeException("erro", new RuntimeException(new HttpTimeoutException("request timed out"))));

        assertTrue(t.contains("tempo limite") && t.contains("timeout-segundos"), t);
    }

    @Test
    void chaveRecusadaLimiteEContextoGrande() {
        assertTrue(texto(new RuntimeException("HTTP 401 invalid x-api-key")).contains("chave de API"));
        assertTrue(texto(new RuntimeException("429 rate limit exceeded")).contains("limite de uso"));
        assertTrue(texto(new RuntimeException("This model's maximum context length is 8192 tokens")).contains("grande demais"));
    }

    @Test
    void erroDesconhecidoAdmiteQueNaoSabeEMostraOTipo() {
        ExplicadorDeFalhas.Explicacao e = ExplicadorDeFalhas.explicar(new IllegalStateException("estado esquisito"));

        assertTrue(e.texto().startsWith("Não consegui responder."));
        assertTrue(e.texto().contains("não sei explicar melhor") && e.texto().contains("IllegalStateException: estado esquisito"), e.texto());
        assertTrue(e.proximoPasso().contains("log"));
    }
}
