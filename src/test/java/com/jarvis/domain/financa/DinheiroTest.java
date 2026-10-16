package com.jarvis.domain.financa;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DinheiroTest {

    @Test
    void entendeOsJeitosBrasileirosDeEscreverValor() {
        assertEquals(3590, Dinheiro.centavos("35,90"));
        assertEquals(3590, Dinheiro.centavos("35.90"));
        assertEquals(123456, Dinheiro.centavos("R$ 1.234,56"));
        assertEquals(150000, Dinheiro.centavos("1.500"));
        assertEquals(5000, Dinheiro.centavos("50"));
        assertEquals(5, Dinheiro.centavos("0,05"));
    }

    @Test
    void recusaZeroNegativoLixoEValorAbsurdo() {
        assertThrows(IllegalArgumentException.class, () -> Dinheiro.centavos("0"));
        assertThrows(IllegalArgumentException.class, () -> Dinheiro.centavos("-5"));
        assertThrows(IllegalArgumentException.class, () -> Dinheiro.centavos("abc"));
        assertThrows(IllegalArgumentException.class, () -> Dinheiro.centavos(""));
        assertThrows(IllegalArgumentException.class, () -> Dinheiro.centavos("99999999999"));
    }

    @Test
    void formataComoReais() {
        assertEquals("R$ 1.234,56", Dinheiro.formatar(123456));
        assertEquals("R$ 0,05", Dinheiro.formatar(5));
    }
}
