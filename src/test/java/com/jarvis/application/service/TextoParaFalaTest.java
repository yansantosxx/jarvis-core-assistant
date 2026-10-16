package com.jarvis.application.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextoParaFalaTest {

    @Test
    void removeMarcacoesDeMarkdown() {
        String limpo = TextoParaFala.limpar("## Resumo\n**Hoje** você tem `2` reuniões. Veja [o painel](https://exemplo.com/x).");

        assertEquals("Resumo Hoje você tem 2 reuniões. Veja o painel.", limpo);
    }

    @Test
    void trocaSublinhadoPorEspacoParaNaoSoletrarOStatus() {
        assertEquals("Status EM ANDAMENTO", TextoParaFala.limpar("Status EM_ANDAMENTO"));
    }

    @Test
    void textoNuloOuVazioViraVazio() {
        assertEquals("", TextoParaFala.limpar(null));
        assertEquals("", TextoParaFala.limpar("  \n "));
    }

    @Test
    void textoLongoEhCortadoNoFimDeUmaFrase() {
        String frase = "Esta é uma frase de teste. ";
        String longo = frase.repeat(200);

        String limpo = TextoParaFala.limpar(longo);

        assertTrue(limpo.length() <= TextoParaFala.LIMITE_DE_CARACTERES);
        assertTrue(limpo.endsWith("."));
    }
}
