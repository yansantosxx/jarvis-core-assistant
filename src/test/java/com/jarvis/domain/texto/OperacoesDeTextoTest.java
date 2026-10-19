package com.jarvis.domain.texto;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OperacoesDeTextoTest {

    @Test
    void invertePalavrasEFrasesLetraPorLetra() {
        assertEquals("orrohcac", OperacoesDeTexto.inverter("cachorro"));
        assertEquals("aso ie", OperacoesDeTexto.inverter("ei osa"));
    }

    @Test
    void invertePreservandoAcentosMesmoEscritosEmPartes() {
        assertEquals("o\u00e3\u00e7an", OperacoesDeTexto.inverter("na\u00e7\u00e3o"));
        // "ç" e "ã" escritos como letra + marca separada viram o caractere inteiro antes de inverter
        assertEquals("o\u00e3\u00e7an", OperacoesDeTexto.inverter("nac\u0327a\u0303o"));
    }

    @Test
    void soletraSeparandoLetrasEMantendoEspacoEntrePalavras() {
        assertEquals("c-a-s-a", OperacoesDeTexto.soletrar("casa"));
        assertEquals("o-i t-u-d-o", OperacoesDeTexto.soletrar("oi   tudo"));
    }

    @Test
    void contaLetraSemDiferenciarMaiusculaNemAcento() {
        assertEquals(3, OperacoesDeTexto.contarLetra("banana", "a"));
        assertEquals(3, OperacoesDeTexto.contarLetra("BaNaNa", "A"));
        assertEquals(2, OperacoesDeTexto.contarLetra("caça", "c")); // c e ç
        assertEquals(2, OperacoesDeTexto.contarLetra("pão e má", "a"));
        assertEquals(0, OperacoesDeTexto.contarLetra("rio", "z"));
        assertEquals(3, OperacoesDeTexto.contarLetra("morango morreu morri", "m"));
    }

    @Test
    void contarLetraExigeUmaLetra() {
        assertThrows(IllegalArgumentException.class, () -> OperacoesDeTexto.contarLetra("banana", " "));
        assertThrows(IllegalArgumentException.class, () -> OperacoesDeTexto.contarLetra("banana", null));
    }

    @Test
    void estatisticasContamPalavrasFrasesELinhas() {
        OperacoesDeTexto.Estatisticas e = OperacoesDeTexto.estatisticas("Oi, tudo bem? Sim.\nOutra linha!");
        assertEquals(6, e.palavras());
        assertEquals(3, e.frases());
        assertEquals(2, e.linhas());
        assertEquals(31, e.caracteres());
        assertEquals(26, e.caracteresSemEspacos());
        assertEquals(22, e.letras());
    }

    @Test
    void ordenaPalavrasNaOrdemDoPortuguesIgnorandoAcento() {
        assertEquals(List.of("água", "banana", "Casa", "érica"), OperacoesDeTexto.ordenarPalavras("Casa, érica banana água", false));
        assertEquals(List.of("zebra", "maçã", "abacate"), OperacoesDeTexto.ordenarPalavras("abacate maçã zebra", true));
    }

    @Test
    void reconhecePalindromosComFrasesEAcentos() {
        assertTrue(OperacoesDeTexto.palindromo("arara"));
        assertTrue(OperacoesDeTexto.palindromo("A sogra má e amargosa"));
        assertTrue(OperacoesDeTexto.palindromo("Socorram-me, subi no ônibus em Marrocos"));
        assertFalse(OperacoesDeTexto.palindromo("cachorro"));
        assertThrows(IllegalArgumentException.class, () -> OperacoesDeTexto.palindromo("?!"));
    }

    @Test
    void recusaTextoVazioOuGigante() {
        assertThrows(IllegalArgumentException.class, () -> OperacoesDeTexto.inverter(""));
        assertThrows(IllegalArgumentException.class, () -> OperacoesDeTexto.inverter(null));
        assertThrows(IllegalArgumentException.class,
                () -> OperacoesDeTexto.inverter("a".repeat(OperacoesDeTexto.MAXIMO_DE_CARACTERES + 1)));
    }
}
