package com.jarvis.domain.demanda;

import java.util.Arrays;

/**
 * Situacao de uma demanda no fluxo de trabalho.
 */
public enum StatusDemanda {
    PENDENTE,
    EM_ANDAMENTO,
    CONCLUIDA,
    CANCELADA;

    /**
     * Converte texto livre (ex.: "em andamento", "Concluída") para o enum.
     */
    public static StatusDemanda fromTexto(String texto) {
        String normalizado = Normalizador.normalizar(texto).replace(' ', '_');
        return Arrays.stream(values())
                .filter(s -> s.name().equals(normalizado))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Status invalido: '" + texto
                                + "'. Use PENDENTE, EM_ANDAMENTO, CONCLUIDA ou CANCELADA."));
    }
}
