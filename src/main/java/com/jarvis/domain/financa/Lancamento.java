package com.jarvis.domain.financa;

import java.time.LocalDate;

/** Um gasto ou uma receita. {@code centavos} é sempre positivo; o {@code tipo} diz o sentido. */
public record Lancamento(String id, Tipo tipo, long centavos, String categoria, String descricao, LocalDate data) {

    public enum Tipo { GASTO, RECEITA }
}
