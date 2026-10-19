package com.jarvis.domain.conta;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalculadoraTest {

    private static void conta(String esperado, String expressao) {
        assertEquals(0, new BigDecimal(esperado).compareTo(Calculadora.calcular(expressao)), expressao + " deu " + Calculadora.calcular(expressao));
    }

    @Test
    void respeitaAPrecedenciaEOsParenteses() {
        conta("8", "2+2*3");
        conta("12", "(2+2)*3");
        conta("2", "-3 + 5");
        conta("2.5", "10 / 4");
        conta("512", "2^3^2");
        conta("1024", "2**10");
    }

    @Test
    void entendeNumerosNoJeitoBrasileiroENoAmericano() {
        conta("24000", "(1.250,50 + 749,50) * 12");
        conta("1235", "1234.56 + 0.44");
        conta("6", "2 x 3");
        conta("1.5", "6 ÷ 4");
    }

    @Test
    void contaGrandeSaiExataSemArredondarDigitos() {
        conta("121932631112635269", "123456789 * 987654321");
        conta("0.3", "0.1 + 0.2");
    }

    @Test
    void porcentagemEFuncoes() {
        conta("34.5", "15% * 230");
        conta("4", "raiz(144) / 3");
        conta("0.67", "arredondar(2/3; 2)");
        conta("4", "max(3; 7) - min(3; 7)");
        conta("3", "abs(-3)");
        conta("2", "log(100)");
    }

    @Test
    void contasImpossiveisViramExplicacao() {
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Calculadora.calcular("1/0")).getMessage().contains("zero"));
        assertThrows(IllegalArgumentException.class, () -> Calculadora.calcular("2 +"));
        assertThrows(IllegalArgumentException.class, () -> Calculadora.calcular("abc(2)"));
        assertThrows(IllegalArgumentException.class, () -> Calculadora.calcular("raiz(-1)"));
        assertThrows(IllegalArgumentException.class, () -> Calculadora.calcular("(2+3"));
        assertThrows(IllegalArgumentException.class, () -> Calculadora.calcular(""));
        assertThrows(IllegalArgumentException.class, () -> Calculadora.calcular("1+".repeat(300) + "1"));
    }

    @Test
    void formataNoJeitoBrasileiro() {
        assertEquals("1.234.567,5", Calculadora.formatar(new BigDecimal("1234567.5")));
        assertEquals("34,50", Calculadora.formatarFixo(new BigDecimal("34.5"), 2));
        assertEquals("0,3333333333", Calculadora.formatar(Calculadora.calcular("1/3")));
    }

    @Test
    void leNumerosEscritosPeloUsuario() {
        assertEquals(0, new BigDecimal("1234.56").compareTo(Calculadora.numero("R$ 1.234,56")));
        assertEquals(0, new BigDecimal("1.5").compareTo(Calculadora.numero("1,5")));
        assertEquals(0, new BigDecimal("1234").compareTo(Calculadora.numero("1.234")));
        assertEquals(0, new BigDecimal("10").compareTo(Calculadora.numero("10%")));
        assertThrows(IllegalArgumentException.class, () -> Calculadora.numero("dez"));
    }
}
