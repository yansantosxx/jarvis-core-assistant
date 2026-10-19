package com.jarvis.domain.conta;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Porcentagem, juros simples e compostos, parcela de financiamento (tabela Price) e conversão de taxa,
 * calculados com {@link BigDecimal}. As taxas entram em porcentagem (2 = 2% ao mês).
 */
public final class MatematicaFinanceira {

    private static final MathContext PRECISAO = MathContext.DECIMAL128;
    private static final BigDecimal CEM = BigDecimal.valueOf(100);
    private static final int PERIODOS_MAXIMOS = 1200;

    /** Juros compostos com aportes no fim de cada período. */
    public record Montante(BigDecimal montante, BigDecimal investido, BigDecimal juros) {
    }

    /** Uma parcela fixa de financiamento. */
    public record Financiamento(BigDecimal parcela, BigDecimal totalPago, BigDecimal juros) {
    }

    private MatematicaFinanceira() {
    }

    /** {@code percentual}% de {@code valor}: 15% de 230 = 34,5. */
    public static BigDecimal porcentagemDe(BigDecimal valor, BigDecimal percentual) {
        return valor.multiply(percentual, PRECISAO).divide(CEM, PRECISAO);
    }

    /** Variação percentual de {@code de} para {@code para}: de 80 para 100 = +25%. */
    public static BigDecimal variacao(BigDecimal de, BigDecimal para) {
        if (de.signum() == 0) {
            throw new IllegalArgumentException("Não dá para calcular variação a partir de zero.");
        }
        return para.subtract(de).multiply(CEM).divide(de.abs(), PRECISAO);
    }

    /** Quanto {@code parte} é de {@code todo}, em porcentagem: 30 de 120 = 25%. */
    public static BigDecimal quantoPorCento(BigDecimal parte, BigDecimal todo) {
        if (todo.signum() == 0) {
            throw new IllegalArgumentException("O total não pode ser zero.");
        }
        return parte.multiply(CEM).divide(todo, PRECISAO);
    }

    /** Valor com aumento (percentual positivo) ou desconto (negativo): 200 com -10% = 180. */
    public static BigDecimal aplicar(BigDecimal valor, BigDecimal percentual) {
        return valor.multiply(BigDecimal.ONE.add(percentual.divide(CEM, PRECISAO)), PRECISAO);
    }

    public static Montante jurosCompostos(BigDecimal capital, BigDecimal taxaPorPeriodo, int periodos, BigDecimal aporte) {
        validarPeriodos(periodos);
        BigDecimal i = taxaPorPeriodo.divide(CEM, PRECISAO);
        BigDecimal fator = BigDecimal.ONE.add(i).pow(periodos, PRECISAO);
        BigDecimal deAportes;
        if (aporte.signum() == 0) {
            deAportes = BigDecimal.ZERO;
        } else if (i.signum() == 0) {
            deAportes = aporte.multiply(BigDecimal.valueOf(periodos));
        } else {
            deAportes = aporte.multiply(fator.subtract(BigDecimal.ONE), PRECISAO).divide(i, PRECISAO);
        }
        BigDecimal montante = capital.multiply(fator, PRECISAO).add(deAportes);
        BigDecimal investido = capital.add(aporte.multiply(BigDecimal.valueOf(periodos)));
        return new Montante(dinheiro(montante), dinheiro(investido), dinheiro(montante.subtract(investido)));
    }

    public static Montante jurosSimples(BigDecimal capital, BigDecimal taxaPorPeriodo, int periodos) {
        validarPeriodos(periodos);
        BigDecimal juros = capital.multiply(taxaPorPeriodo, PRECISAO).multiply(BigDecimal.valueOf(periodos)).divide(CEM, PRECISAO);
        return new Montante(dinheiro(capital.add(juros)), dinheiro(capital), dinheiro(juros));
    }

    /** Tabela Price: parcela = valor * i / (1 - (1 + i)^-n). */
    public static Financiamento parcela(BigDecimal valor, BigDecimal taxaPorPeriodo, int parcelas) {
        validarPeriodos(parcelas);
        if (parcelas < 1) {
            throw new IllegalArgumentException("Precisa de pelo menos 1 parcela.");
        }
        BigDecimal i = taxaPorPeriodo.divide(CEM, PRECISAO);
        BigDecimal p;
        if (i.signum() == 0) {
            p = valor.divide(BigDecimal.valueOf(parcelas), PRECISAO);
        } else {
            BigDecimal desconto = BigDecimal.ONE.divide(BigDecimal.ONE.add(i).pow(parcelas, PRECISAO), PRECISAO);
            p = valor.multiply(i, PRECISAO).divide(BigDecimal.ONE.subtract(desconto), PRECISAO);
        }
        BigDecimal total = p.multiply(BigDecimal.valueOf(parcelas));
        return new Financiamento(dinheiro(p), dinheiro(total), dinheiro(total.subtract(valor)));
    }

    /** Taxa equivalente: 12% ao ano = 0,9489% ao mês (e o caminho inverso com {@code periodos} negativo não é aceito). */
    public static BigDecimal taxaEquivalente(BigDecimal taxa, int periodosDeOrigemNoDestino) {
        if (periodosDeOrigemNoDestino == 0) {
            throw new IllegalArgumentException("Períodos inválidos.");
        }
        double i = taxa.doubleValue() / 100.0;
        double r = periodosDeOrigemNoDestino > 0
                ? Math.pow(1 + i, periodosDeOrigemNoDestino) - 1
                : Math.pow(1 + i, 1.0 / -periodosDeOrigemNoDestino) - 1;
        return new BigDecimal(r * 100, MathContext.DECIMAL64);
    }

    private static void validarPeriodos(int periodos) {
        if (periodos < 0 || periodos > PERIODOS_MAXIMOS) {
            throw new IllegalArgumentException("Use de 0 a " + PERIODOS_MAXIMOS + " períodos.");
        }
    }

    private static BigDecimal dinheiro(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_EVEN);
    }
}
