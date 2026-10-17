package com.jarvis.domain.voice;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CorretorDoNomeNaFalaTest {

    @Test
    void variantesQueSoPodemSerOoNomeSaoTrocadas() {
        assertEquals("Jarvis, me avise em 1 minuto.", CorretorDoNomeNaFala.corrigir("Jarves, me avise em 1 minuto."));
        assertEquals("Oi, Jarvis!", CorretorDoNomeNaFala.corrigir("Oi, Gárvis!"));
        assertEquals("Jarvis, que horas são?", CorretorDoNomeNaFala.corrigir("Jar vis, que horas são?"));
    }

    @Test
    void jaAvisouSoViraNomeQuandoEhChamadaNoComecoComVirgula() {
        assertEquals("Jarvis, me avise para beber água.", CorretorDoNomeNaFala.corrigir("Já avisou, me avise para beber água."));
        assertEquals("Ei, Jarvis, tudo bem?", CorretorDoNomeNaFala.corrigir("Ei, já avisou, tudo bem?"));
        assertEquals("Já avisou o João sobre a reunião?", CorretorDoNomeNaFala.corrigir("Já avisou o João sobre a reunião?"));
        assertEquals("Eu já avisou, não é?", CorretorDoNomeNaFala.corrigir("Eu já avisou, não é?"));
    }

    @Test
    void textoNormalVazioENuloNaoMudam() {
        assertEquals("Jarvis, olá", CorretorDoNomeNaFala.corrigir("Jarvis, olá"));
        assertEquals("", CorretorDoNomeNaFala.corrigir(""));
        assertEquals("", CorretorDoNomeNaFala.corrigir(null));
    }

    @Test
    void jaAvisouNoComecoSeguidoDePedidoViraONomeMesmoSemVirgula() {
        assertEquals("Jarvis que eu tenho uma agenda hoje.", CorretorDoNomeNaFala.corrigir("Já avisou que eu tenho uma agenda hoje."));
        assertEquals("Jarvis o que você sabe sobre mim.", CorretorDoNomeNaFala.corrigir("Já avisou o que você sabe sobre mim."));
        assertEquals("Jarvis você já conhece o tom da minha voz?", CorretorDoNomeNaFala.corrigir("Já viu você já conhece o tom da minha voz?"));
        assertEquals("Jarvis me avise em 1 minuto", CorretorDoNomeNaFala.corrigir("Já avisou me avise em 1 minuto"));
    }
}
