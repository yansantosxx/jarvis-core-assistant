package com.jarvis.domain.financa;

import java.util.List;
import java.util.Map;

/** Tudo o que o Tenente Finanças guarda: os lançamentos e os limites mensais por categoria (em centavos). */
public record EstadoDasFinancas(List<Lancamento> lancamentos, Map<String, Long> limites) {

    public EstadoDasFinancas {
        lancamentos = lancamentos == null ? List.of() : List.copyOf(lancamentos);
        limites = limites == null ? Map.of() : Map.copyOf(limites);
    }

    public static EstadoDasFinancas vazio() {
        return new EstadoDasFinancas(List.of(), Map.of());
    }
}
