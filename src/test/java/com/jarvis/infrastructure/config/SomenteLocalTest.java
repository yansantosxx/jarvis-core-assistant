package com.jarvis.infrastructure.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SomenteLocalTest {

    @Test
    void aceitaSoEnderecosDaPropriaMaquina() {
        assertTrue(SomenteLocal.ehLocal("http://localhost:11434"));
        assertTrue(SomenteLocal.ehLocal("http://127.0.0.1:8081/v1"));
        assertTrue(SomenteLocal.ehLocal("http://127.1.2.3:1"));
        assertTrue(SomenteLocal.ehLocal("http://[::1]:11434"));
        assertFalse(SomenteLocal.ehLocal("https://api.groq.com/openai/v1"));
        assertFalse(SomenteLocal.ehLocal("https://api.anthropic.com"));
        assertFalse(SomenteLocal.ehLocal("http://192.168.0.10:11434"));
        assertFalse(SomenteLocal.ehLocal("http://localhost.evil.com:11434"));
        assertFalse(SomenteLocal.ehLocal("http://127.0.0.1.evil.com"));
        assertFalse(SomenteLocal.ehLocal(""));
        assertFalse(SomenteLocal.ehLocal(null));
    }

    @Test
    void recusaAbrirComServicoDeIaForaDoComputador() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> SomenteLocal.exigir("https://api.openai.com/v1", "o ouvido"));
        assertTrue(e.getMessage().contains("nunca saiam daqui"), e.getMessage());
        SomenteLocal.exigir("http://localhost:11434", "o Ollama");
    }

    @Test
    void noModoPrivadoSoAOpcaoLocalPodeEstarAcesa() {
        SomenteLocal.exigirOpcaoLocal("ollama", "ollama", "o cérebro");
        SomenteLocal.exigirOpcaoLocal(null, "ollama", "o cérebro");
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> SomenteLocal.exigirOpcaoLocal("claude", "ollama", "o cérebro"));
        assertTrue(e.getMessage().contains("só aceita a opção local"), e.getMessage());
    }
}
