package com.jarvis.domain.texto;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextosTest {

    @Test
    void normalizarTiraAcentosCaixaEPontuacao() {
        assertEquals("reuniao de equipe as 15h", Textos.normalizar("  Reunião, de EQUIPE às 15h!  "));
        assertEquals("", Textos.normalizar(null));
    }

    @Test
    void palavrasIgnoramCurtasEComuns() {
        Set<String> palavras = Textos.palavras("O contrato com a empresa é para a próxima semana");

        assertEquals(Set.of("contrato", "empresa", "proxima", "semana"), palavras);
    }

    @Test
    void jaccardMedeAParecenca() {
        assertEquals(1.0, Textos.jaccard(Set.of("a1", "b2"), Set.of("a1", "b2")), 0.0001);
        assertEquals(0.0, Textos.jaccard(Set.of("a1"), Set.of("b2")), 0.0001);
        assertEquals(1.0 / 3, Textos.jaccard(Set.of("a1", "b2"), Set.of("b2", "c3")), 0.0001);
        assertTrue(Textos.jaccard(Set.of(), Set.of("x")) == 0.0);
    }

    @Test
    void pluralESingularViramAMesmaPalavra() {
        assertEquals(Textos.palavras("reuniões"), Textos.palavras("reunião"));
        assertEquals(Textos.palavras("documentos"), Textos.palavras("documento"));
        assertEquals(Textos.palavras("papéis importantes"), Textos.palavras("papel importante"));
        assertEquals(Textos.palavras("mulheres"), Textos.palavras("mulher"));
        assertEquals(1, Textos.palavras("pais").size());
    }
}
