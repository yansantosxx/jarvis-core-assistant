package com.jarvis.domain.conta;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MatematicaFinanceiraTest {

    private static BigDecimal n(String v) {
        return new BigDecimal(v);
    }

    private static void igual(String esperado, BigDecimal valor) {
        assertEquals(0, n(esperado).compareTo(valor), "esperado " + esperado + " mas foi " + valor);
    }

    @Test
    void porcentagens() {
        igual("34.5", MatematicaFinanceira.porcentagemDe(n("230"), n("15")));
        igual("25", MatematicaFinanceira.variacao(n("80"), n("100")));
        igual("-20", MatematicaFinanceira.variacao(n("100"), n("80")));
        igual("25", MatematicaFinanceira.quantoPorCento(n("30"), n("120")));
        igual("180", MatematicaFinanceira.aplicar(n("200"), n("-10")));
        igual("220", MatematicaFinanceira.aplicar(n("200"), n("10")));
        assertThrows(IllegalArgumentException.class, () -> MatematicaFinanceira.variacao(n("0"), n("5")));
    }

    @Test
    void jurosCompostosComESemAporte() {
        MatematicaFinanceira.Montante m = MatematicaFinanceira.jurosCompostos(n("10000"), n("1"), 12, BigDecimal.ZERO);
        igual("11268.25", m.montante());
        igual("1268.25", m.juros());

        MatematicaFinanceira.Montante comAporte = MatematicaFinanceira.jurosCompostos(n("10000"), n("1"), 12, n("100"));
        igual("12536.50", comAporte.montante());
        igual("11200", comAporte.investido());
        igual("1336.50", comAporte.juros());
    }

    @Test
    void jurosSimples() {
        MatematicaFinanceira.Montante m = MatematicaFinanceira.jurosSimples(n("1000"), n("2"), 10);
        igual("1200", m.montante());
        igual("200", m.juros());
    }

    @Test
    void parcelaPelaTabelaPrice() {
        MatematicaFinanceira.Financiamento f = MatematicaFinanceira.parcela(n("10000"), n("2"), 12);
        igual("945.60", f.parcela());
        igual("11347.15", f.totalPago());
        igual("1347.15", f.juros());
        igual("1000", MatematicaFinanceira.parcela(n("12000"), BigDecimal.ZERO, 12).parcela());
        assertThrows(IllegalArgumentException.class, () -> MatematicaFinanceira.parcela(n("100"), n("1"), 0));
    }

    @Test
    void taxaEquivalente() {
        assertEquals(0.94888, MatematicaFinanceira.taxaEquivalente(n("12"), -12).doubleValue(), 1e-4);
        assertEquals(12.6825, MatematicaFinanceira.taxaEquivalente(n("1"), 12).doubleValue(), 1e-3);
    }
}
