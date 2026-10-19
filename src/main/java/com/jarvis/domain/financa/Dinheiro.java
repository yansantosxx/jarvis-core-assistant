package com.jarvis.domain.financa;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/** Valores em reais guardados em centavos (inteiros), para nunca errar conta com vírgula flutuante. */
public final class Dinheiro {

    public static final long MAXIMO_EM_CENTAVOS = 1_000_000_000L; // R$ 10 milhões

    private Dinheiro() {
    }

    /**
     * Lê "35,90", "R$ 1.234,56", "35.90", "1500" ou "R$ 12". Ponto e vírgula juntos: o último é o decimal.
     * Um único ponto seguido de exatamente 3 dígitos é milhar ("1.500"); com 1 ou 2 dígitos é decimal.
     */
    public static long centavos(String texto) {
        if (texto == null) {
            throw new IllegalArgumentException("Informe o valor.");
        }
        String limpo = texto.toLowerCase(Locale.ROOT).replace("r$", "").replace("reais", "").replace("real", "")
                .replaceAll("\\s+", "");
        if (!limpo.matches("[0-9.,]+") || limpo.chars().noneMatch(Character::isDigit)) {
            throw new IllegalArgumentException("Valor inválido '" + texto + "'. Use algo como 35,90.");
        }
        int ultimaVirgula = limpo.lastIndexOf(',');
        int ultimoPonto = limpo.lastIndexOf('.');
        String normalizado;
        if (ultimaVirgula >= 0 && ultimoPonto >= 0) {
            char decimal = ultimaVirgula > ultimoPonto ? ',' : '.';
            char milhar = decimal == ',' ? '.' : ',';
            normalizado = limpo.replace(String.valueOf(milhar), "").replace(decimal, '.');
        } else if (ultimaVirgula >= 0) {
            normalizado = limpo.indexOf(',') == ultimaVirgula ? limpo.replace(',', '.') : limpo.replace(",", "");
        } else if (ultimoPonto >= 0) {
            boolean unico = limpo.indexOf('.') == ultimoPonto;
            boolean milhar = !unico || limpo.length() - ultimoPonto - 1 == 3;
            normalizado = milhar ? limpo.replace(".", "") : limpo;
        } else {
            normalizado = limpo;
        }
        try {
            BigDecimal valor = new BigDecimal(normalizado).setScale(2, RoundingMode.HALF_UP);
            long centavos = valor.movePointRight(2).longValueExact();
            if (centavos <= 0) {
                throw new IllegalArgumentException("O valor precisa ser maior que zero.");
            }
            if (centavos > MAXIMO_EM_CENTAVOS) {
                throw new IllegalArgumentException("Valor alto demais (máximo R$ 10.000.000,00).");
            }
            return centavos;
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException("Valor inválido '" + texto + "'. Use algo como 35,90.");
        }
    }

    /** 123456 vira "R$ 1.234,56". */
    public static String formatar(long centavos) {
        boolean negativo = centavos < 0;
        long abs = Math.abs(centavos);
        String inteiro = Long.toString(abs / 100);
        StringBuilder milhares = new StringBuilder();
        for (int i = 0; i < inteiro.length(); i++) {
            if (i > 0 && (inteiro.length() - i) % 3 == 0) {
                milhares.append('.');
            }
            milhares.append(inteiro.charAt(i));
        }
        return (negativo ? "-R$ " : "R$ ") + milhares + "," + "%02d".formatted(abs % 100);
    }
}
