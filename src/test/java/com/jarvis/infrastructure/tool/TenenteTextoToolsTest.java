package com.jarvis.infrastructure.tool;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TenenteTextoToolsTest {

    private final TenenteTextoTools tools = new TenenteTextoTools();

    @Test
    void invertePalavraDoTesteDeInteligencia() {
        assertEquals("orrohcac", tools.inverterTexto("cachorro"));
    }

    @Test
    void contaLetraEDizOCriterioUsado() {
        String r = tools.contarLetra("banana", "a");

        assertTrue(r.contains("3 vezes") && r.contains("banana"), r);
        assertTrue(tools.contarLetra("rio", "r").contains("1 vez "), tools.contarLetra("rio", "r"));
    }

    @Test
    void soletraEOrdenaEVerificaPalindromo() {
        assertEquals("c-a-s-a", tools.soletrarTexto("casa"));
        assertEquals("água, banana, Casa", tools.ordenarPalavras("Casa banana água", false));
        assertTrue(tools.verificarPalindromo("arara").startsWith("Sim"));
        assertTrue(tools.verificarPalindromo("cachorro").startsWith("Não"));
    }

    @Test
    void entradaInvalidaViraExplicacaoEmVezDeErro() {
        String r = tools.inverterTexto("");

        assertTrue(r.startsWith("Não foi possível concluir") && r.contains("Faltou o texto"), r);
    }

    @Test
    void estatisticasResumemOTexto() {
        assertTrue(tools.estatisticasDoTexto("Oi tudo bem?").contains("3 palavras"));
    }
}
