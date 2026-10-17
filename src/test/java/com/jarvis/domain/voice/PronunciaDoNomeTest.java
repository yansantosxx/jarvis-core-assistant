package com.jarvis.domain.voice;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PronunciaDoNomeTest {

    @Test
    void acentuaOANoNomeEmQualquerCaixa() {
        assertEquals("Oi, sou o Járvis.", PronunciaDoNome.paraFala("Oi, sou o Jarvis."));
        assertEquals("Járvis, Járvis e Járvis", PronunciaDoNome.paraFala("jarvis, JARVIS e Jarvis"));
    }

    @Test
    void naoMexeEmOutrasPalavrasNemEmNulo() {
        assertEquals("Marvis e jarvisiano", PronunciaDoNome.paraFala("Marvis e jarvisiano"));
        assertEquals("", PronunciaDoNome.paraFala(null));
    }
}
