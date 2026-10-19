package com.jarvis.infrastructure.tool;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TenenteContasToolsTest {

    private final TenenteContasTools tools = new TenenteContasTools(
            Clock.fixed(Instant.parse("2026-10-19T15:00:00Z"), ZoneId.of("America/Sao_Paulo")));

    @Test
    void calculaEFormataNoJeitoBrasileiro() {
        assertEquals("1.250 * 12 / 7 = 2.142,8571428571", tools.calcular("1.250 * 12 / 7"));
    }

    @Test
    void porcentagensComDinheiroEmDuasCasas() {
        assertTrue(tools.porcentagem("de", "230", "15").endsWith("= 34,5"), tools.porcentagem("de", "230", "15"));
        assertTrue(tools.porcentagem("variacao", "80", "100").contains("+25,00%"));
        assertTrue(tools.porcentagem("desconto", "200", "10").endsWith("= 180,00"));
        assertTrue(tools.porcentagem("xyz", "1", "2").startsWith("Não foi possível concluir"));
    }

    @Test
    void jurosEParcela() {
        assertTrue(tools.juros("compostos", "10.000", "1", 12, "0").contains("montante R$ 11.268,25"));
        assertTrue(tools.parcelaDeFinanciamento("10.000", "2", 12).startsWith("12 parcelas de R$ 945,60"));
        assertTrue(tools.converterTaxa("12", "ano para mes").contains("0,9489% ao mês"));
    }

    @Test
    void datasUsamOHojeDoRelogio() {
        assertEquals("Faltam 67 dias para 25/12/2026 (sexta-feira) (49 dias úteis).", tools.diasAte("natal"));
        assertTrue(tools.diasEntreDatas("hoje", "25/12/2026").contains("67 dias"));
        assertTrue(tools.somarDias("hoje", 45).endsWith("03/12/2026 (quinta-feira)"));
        assertEquals("25/12/2026 (sexta-feira)", tools.diaDaSemana("25/12/2026"));
        assertTrue(tools.diasAte("ontem").contains("foi há 1 dias") || tools.diasAte("ontem").contains("foi há"));
        assertTrue(tools.diasAte("31/02/2026").startsWith("Não foi possível concluir"));
    }
}
