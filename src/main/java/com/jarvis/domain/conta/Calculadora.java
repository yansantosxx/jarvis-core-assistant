package com.jarvis.domain.conta;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Faz contas exatas a partir de uma expressão escrita ("(1.250,50 + 3,5%) * 12", "raiz(144) / 3", "2^10").
 * Um modelo de linguagem erra contas grandes porque adivinha os dígitos; aqui eles são calculados.
 *
 * <p>Aceita: + - * / (também x, ×, ÷), ^ ou ** (potência), parênteses, % depois de um número (divide por 100),
 * números no jeito brasileiro (1.234,56) ou no americano (1234.56) e as funções raiz, sqrt, abs, ln, log
 * (base 10), arredondar(x; casas), min, max. Soma, subtração, multiplicação, divisão e potência inteira usam
 * {@link BigDecimal} com 34 dígitos; raiz, logaritmo e potência fracionária usam {@code double}.
 */
public final class Calculadora {

    private static final MathContext PRECISAO = MathContext.DECIMAL128;
    private static final int TAMANHO_MAXIMO = 500;
    private static final int EXPOENTE_MAXIMO = 10_000;

    private final String texto;
    private int pos;

    private Calculadora(String texto) {
        this.texto = texto;
    }

    /** O resultado exato da expressão; lança {@link IllegalArgumentException} com uma explicação se ela não fizer sentido. */
    public static BigDecimal calcular(String expressao) {
        if (expressao == null || expressao.isBlank()) {
            throw new IllegalArgumentException("Faltou a conta.");
        }
        if (expressao.length() > TAMANHO_MAXIMO) {
            throw new IllegalArgumentException("A conta é longa demais (máximo " + TAMANHO_MAXIMO + " caracteres).");
        }
        String limpa = expressao.strip()
                .replace('×', '*').replace('÷', '/').replace('−', '-').replace("**", "^")
                .replaceAll("(?i)(?<=[\\d)\\s])x(?=[\\s\\d(])", "*")
                .replaceAll("\\s+", " ");
        Calculadora c = new Calculadora(limpa);
        BigDecimal r = c.soma();
        c.espacos();
        if (c.pos < c.texto.length()) {
            throw new IllegalArgumentException("Não entendi a conta a partir de \"" + c.texto.substring(c.pos) + "\".");
        }
        return r.stripTrailingZeros();
    }

    /** Número no jeito brasileiro, com até 10 casas: 1234567.5 vira "1.234.567,5". */
    public static String formatar(BigDecimal valor) {
        return formatar(valor, 10);
    }

    public static String formatar(BigDecimal valor, int casas) {
        DecimalFormat f = new DecimalFormat("#,##0." + "#".repeat(Math.max(1, casas)), DecimalFormatSymbols.getInstance(Locale.forLanguageTag("pt-BR")));
        f.setRoundingMode(RoundingMode.HALF_EVEN);
        String s = f.format(valor);
        return s.equals("-0") ? "0" : s;
    }

    /** Com casas fixas, como dinheiro: 34.5 vira "34,50". */
    public static String formatarFixo(BigDecimal valor, int casas) {
        DecimalFormat f = new DecimalFormat("#,##0." + "0".repeat(Math.max(1, casas)), DecimalFormatSymbols.getInstance(Locale.forLanguageTag("pt-BR")));
        f.setRoundingMode(RoundingMode.HALF_EVEN);
        return f.format(valor);
    }

    /** Lê um número escrito pelo usuário ("1.234,56", "1234.56", "1,5", "R$ 30") para BigDecimal. */
    public static BigDecimal numero(String escrito) {
        if (escrito == null || escrito.isBlank()) {
            throw new IllegalArgumentException("Faltou o número.");
        }
        String s = escrito.strip().replaceAll("(?i)r\\$|reais|real|%", "").replace(" ", "");
        try {
            return new BigDecimal(normalizarNumero(s));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("\"" + escrito + "\" não é um número que eu entenda.");
        }
    }

    /** "1.234,56" → "1234.56"; "1,5" → "1.5"; "1234.56" → "1234.56"; "1.234" → "1234". */
    static String normalizarNumero(String s) {
        boolean temVirgula = s.indexOf(',') >= 0;
        boolean temPonto = s.indexOf('.') >= 0;
        if (temVirgula && temPonto) {
            return s.lastIndexOf(',') > s.lastIndexOf('.') ? s.replace(".", "").replace(',', '.') : s.replace(",", "");
        }
        if (temVirgula) {
            return s.matches("-?\\d{1,3}(,\\d{3})+") && s.chars().filter(ch -> ch == ',').count() > 1 ? s.replace(",", "") : s.replace(',', '.');
        }
        if (temPonto && s.matches("-?\\d{1,3}(\\.\\d{3})+")) {
            return s.replace(".", "");   // 1.234 ou 1.234.567: milhar no jeito brasileiro
        }
        return s;
    }

    // --- Análise recursiva: soma > produto > potência > unário > primário ----------------------------------------

    private BigDecimal soma() {
        BigDecimal r = produto();
        while (true) {
            espacos();
            if (aceita('+')) {
                r = r.add(produto(), PRECISAO);
            } else if (aceita('-')) {
                r = r.subtract(produto(), PRECISAO);
            } else {
                return r;
            }
        }
    }

    private BigDecimal produto() {
        BigDecimal r = potencia();
        while (true) {
            espacos();
            if (aceita('*')) {
                r = r.multiply(potencia(), PRECISAO);
            } else if (aceita('/')) {
                BigDecimal d = potencia();
                if (d.signum() == 0) {
                    throw new IllegalArgumentException("Divisão por zero.");
                }
                r = r.divide(d, PRECISAO);
            } else {
                return r;
            }
        }
    }

    private BigDecimal potencia() {
        BigDecimal base = unario();
        espacos();
        if (aceita('^')) {
            BigDecimal expoente = potencia();   // à direita: 2^3^2 = 2^9
            return elevar(base, expoente);
        }
        return base;
    }

    private BigDecimal unario() {
        espacos();
        if (aceita('-')) {
            return unario().negate();
        }
        if (aceita('+')) {
            return unario();
        }
        BigDecimal v = primario();
        espacos();
        while (aceita('%')) {
            v = v.divide(BigDecimal.valueOf(100), PRECISAO);
            espacos();
        }
        return v;
    }

    private BigDecimal primario() {
        espacos();
        if (aceita('(')) {
            BigDecimal v = soma();
            exigir(')');
            return v;
        }
        if (pos < texto.length() && Character.isLetter(texto.charAt(pos))) {
            return funcao();
        }
        return lerNumero();
    }

    private BigDecimal funcao() {
        int inicio = pos;
        while (pos < texto.length() && Character.isLetter(texto.charAt(pos))) {
            pos++;
        }
        String nome = texto.substring(inicio, pos).toLowerCase(Locale.ROOT);
        if (nome.equals("pi")) {
            return new BigDecimal("3.14159265358979323846264338327950288");
        }
        espacos();
        exigir('(');
        BigDecimal a = soma();
        BigDecimal b = null;
        espacos();
        if (aceita(';') || aceita(',')) {
            b = soma();
        }
        exigir(')');
        return switch (nome) {
            case "raiz", "sqrt" -> {
                if (a.signum() < 0) {
                    throw new IllegalArgumentException("Não existe raiz quadrada real de número negativo.");
                }
                yield a.sqrt(PRECISAO);
            }
            case "abs" -> a.abs();
            case "ln" -> BigDecimal.valueOf(Math.log(positivo(a, "ln")));
            case "log" -> BigDecimal.valueOf(Math.log10(positivo(a, "log")));
            case "arredondar", "round" -> a.setScale(b == null ? 0 : b.intValue(), RoundingMode.HALF_UP);
            case "min" -> b == null ? a : a.min(b);
            case "max" -> b == null ? a : a.max(b);
            default -> throw new IllegalArgumentException("Não conheço a função \"" + nome + "\". Uso: raiz, abs, ln, log, arredondar, min, max.");
        };
    }

    private static double positivo(BigDecimal v, String funcao) {
        if (v.signum() <= 0) {
            throw new IllegalArgumentException(funcao + " só existe para número positivo.");
        }
        return v.doubleValue();
    }

    private BigDecimal lerNumero() {
        int inicio = pos;
        while (pos < texto.length() && (Character.isDigit(texto.charAt(pos)) || texto.charAt(pos) == '.' || texto.charAt(pos) == ',')) {
            // vírgula seguida de espaço separa argumentos de função, não é casa decimal
            if (texto.charAt(pos) == ',' && (pos + 1 >= texto.length() || !Character.isDigit(texto.charAt(pos + 1)))) {
                break;
            }
            pos++;
        }
        if (inicio == pos) {
            throw new IllegalArgumentException(pos < texto.length()
                    ? "Esperava um número em \"" + texto.substring(pos) + "\"."
                    : "A conta terminou no meio.");
        }
        String s = texto.substring(inicio, pos);
        try {
            return new BigDecimal(normalizarNumero(s));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("\"" + s + "\" não é um número.");
        }
    }

    private static BigDecimal elevar(BigDecimal base, BigDecimal expoente) {
        if (expoente.stripTrailingZeros().scale() <= 0 && expoente.abs().compareTo(BigDecimal.valueOf(EXPOENTE_MAXIMO)) <= 0) {
            int n = expoente.intValueExact();
            if (n < 0) {
                if (base.signum() == 0) {
                    throw new IllegalArgumentException("Zero elevado a expoente negativo não existe.");
                }
                return BigDecimal.ONE.divide(base.pow(-n, PRECISAO), PRECISAO);
            }
            return base.pow(n, PRECISAO);
        }
        if (base.signum() < 0) {
            throw new IllegalArgumentException("Potência fracionária de número negativo não é real.");
        }
        double r = Math.pow(base.doubleValue(), expoente.doubleValue());
        if (Double.isInfinite(r) || Double.isNaN(r)) {
            throw new IllegalArgumentException("O resultado é grande demais.");
        }
        return new BigDecimal(r, MathContext.DECIMAL64);
    }

    private void espacos() {
        while (pos < texto.length() && texto.charAt(pos) == ' ') {
            pos++;
        }
    }

    private boolean aceita(char c) {
        if (pos < texto.length() && texto.charAt(pos) == c) {
            pos++;
            return true;
        }
        return false;
    }

    private void exigir(char c) {
        espacos();
        if (!aceita(c)) {
            throw new IllegalArgumentException("Faltou \"" + c + "\" na conta.");
        }
    }
}
