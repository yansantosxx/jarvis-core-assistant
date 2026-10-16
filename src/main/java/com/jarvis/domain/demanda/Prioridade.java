package com.jarvis.domain.demanda;

import java.util.Arrays;

/**
 * Nivel de prioridade de uma demanda.
 */
public enum Prioridade {
    ALTA,
    MEDIA,
    BAIXA;

    /**
     * Converte texto livre (ex.: "alta", "Média") para o enum, ignorando caixa e acentos.
     */
    public static Prioridade fromTexto(String texto) {
        String normalizado = Normalizador.normalizar(texto);
        return Arrays.stream(values())
                .filter(p -> p.name().equals(normalizado))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Prioridade invalida: '" + texto + "'. Use ALTA, MEDIA ou BAIXA."));
    }
}
