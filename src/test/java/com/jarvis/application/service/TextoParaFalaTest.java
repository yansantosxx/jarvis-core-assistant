package com.jarvis.application.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextoParaFalaTest {

    @Test
    void removeMarcacoesDeMarkdown() {
        String limpo = TextoParaFala.limpar("## Resumo\n**Hoje** você tem `2` reuniões. Veja [o painel](https://exemplo.com/x).");

        assertEquals("Resumo. Hoje você tem 2 reuniões. Veja o painel.", limpo);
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

    @Test
    void naoLeEnderecosDeInternetNemListaDeFontes() {
        String resposta = "O próximo jogo do Santos é domingo, às 16h.\n\nFontes: ge.globo.com, espn.com.br\n"
                + "* Globo Esporte: https://ge.globo.com/sp/santos-e-regiao/futebol/times/santos/agenda-de-jogos-do-santos/\n"
                + "* FutSantos: https://www.futsantos.com.br/proximos-jogos-santos";
        String limpo = TextoParaFala.limpar(resposta);

        assertEquals("O próximo jogo do Santos é domingo, às 16h. Globo Esporte. FutSantos", limpo);
    }

    @Test
    void dominioSoltoNoMeioDaFraseViraONomeDoSite() {
        assertEquals("Segundo o Globo, o jogo é domingo.", TextoParaFala.limpar("Segundo o ge.globo.com, o jogo é domingo."));
        assertEquals("Espn", TextoParaFala.nomeDoSite("www.espn.com.br/futebol"));
    }

    @Test
    void tiraMarcadoresDeListaEEmojis() {
        assertEquals("Compre leite. Compre pão", TextoParaFala.limpar("- Compre leite\n- Compre pão 🍞"));
    }
}
