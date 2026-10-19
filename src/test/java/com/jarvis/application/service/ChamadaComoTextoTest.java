package com.jarvis.application.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChamadaComoTextoTest {

    @Test
    void reconheceOJsonDeChamadaQueOModeloEscreveEmVezDeExecutar() {
        assertTrue(JarvisApplicationService.pareceChamadaDeFerramentaEscritaComoTexto(
                "{\"name\": \"identificarVoz\", \"parameters\": {\"quem\": \"namorada\"}};;;;"));
        assertTrue(JarvisApplicationService.pareceChamadaDeFerramentaEscritaComoTexto("  {\"name\":\"x\",\"arguments\":{}}"));
    }

    @Test
    void respostaNormalNuncaEhConfundidaComChamada() {
        assertFalse(JarvisApplicationService.pareceChamadaDeFerramentaEscritaComoTexto("Tudo bem! Como posso ajudar?"));
        assertFalse(JarvisApplicationService.pareceChamadaDeFerramentaEscritaComoTexto("Seu nome (\"name\") está salvo."));
        assertFalse(JarvisApplicationService.pareceChamadaDeFerramentaEscritaComoTexto(null));
    }

    @Test
    void tiraOBlocoDePensamentoDoQwen() {
        assertEquals("A prova é produzida pelas partes.", JarvisApplicationService.semPensamento(
                "<think>\nvou pensar...\n</think>\n\nA prova é produzida pelas partes."));
        assertEquals("Oi", JarvisApplicationService.semPensamento("pensando sem abrir</think>Oi"));
        assertEquals("", JarvisApplicationService.semPensamento(null));
    }
}
