package com.jarvis.application.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RespostaDaWebTest {

    @Test
    void acusaCamposQueOModeloNaoPreencheu() {
        assertTrue(RespostaDaWeb.temCampoVazio("O próximo jogo do Santos é em [data e hora] contra [time adversário]."));
        assertFalse(RespostaDaWeb.temCampoVazio("O jogo é domingo, às 16h."));
        assertFalse(RespostaDaWeb.temCampoVazio("Segundo o Globo Esporte [1], é domingo."));
    }

    @Test
    void tiraEnderecosELinksDaResposta() {
        assertEquals("Veja no Globo, o jogo é domingo.",
                RespostaDaWeb.semEnderecos("Veja no [Globo](https://ge.globo.com/x), o jogo é domingo."));
        assertEquals("O jogo é domingo.", RespostaDaWeb.semEnderecos("O jogo é domingo. https://www.futsantos.com.br/proximos-jogos"));
    }
}
