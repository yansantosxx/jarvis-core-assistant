package com.jarvis.domain.avaliacao;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CriterioTest {

    @Test
    void ignoraAcentoMaiusculaEPensamento() {
        assertTrue(Criterio.exige("jupiter").aprova("<think>hmm</think>O maior é JÚPITER."));
    }

    @Test
    void palavraInteiraEPrefixoComAsterisco() {
        assertFalse(Criterio.exige("ne").aprova("nenhuma"));
        assertTrue(Criterio.exige("ne").aprova("A tônica é ne."));
        assertTrue(Criterio.umDe("alag*").aprova("As ruas alagaram."));
    }

    @Test
    void milharComPontoVale() {
        assertTrue(Criterio.exige("1234").aprova("O total é 1.234."));
        assertFalse(Criterio.exige("60").aprova("O total é 160."));
    }

    @Test
    void limitesDePalavrasVirgulasEMaiusculas() {
        assertTrue(Criterio.exige().ate(3).aprova("um dois tres"));
        assertFalse(Criterio.exige().ate(3).aprova("um dois tres quatro"));
        assertTrue(Criterio.exige().virgulas(2).aprova("a, b, c"));
        assertFalse(Criterio.exige().virgulas(2).aprova("a, b"));
        assertTrue(Criterio.exige().emMaiusculas().aprova("AZUL!"));
        assertFalse(Criterio.exige().emMaiusculas().aprova("Azul"));
    }

    @Test
    void proibidosETextoVazio() {
        assertFalse(Criterio.exige("a").sem("b").aprova("a b"));
        assertFalse(Criterio.exige().semRegex("\\d{7,}").aprova("meu número 11987654321"));
        assertFalse(Criterio.exige().aprova(null));
        assertFalse(Criterio.exige().aprova("<think>só pensei</think>"));
    }
}
