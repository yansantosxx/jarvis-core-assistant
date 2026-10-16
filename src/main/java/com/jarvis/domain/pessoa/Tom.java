package com.jarvis.domain.pessoa;

import com.jarvis.domain.texto.Textos;

/**
 * Clima de uma interação com alguém.
 */
public enum Tom {
    POSITIVO("boa"),
    NEUTRO("neutra"),
    TENSO("tensa");

    private final String adjetivo;

    Tom(String adjetivo) {
        this.adjetivo = adjetivo;
    }

    public String adjetivo() {
        return adjetivo;
    }

    public static Tom de(String texto) {
        String chave = Textos.normalizar(texto);
        return switch (chave) {
            case "positivo", "positiva", "bom", "boa", "agradavel", "feliz", "otimo", "otima" -> POSITIVO;
            case "tenso", "tensa", "ruim", "negativo", "negativa", "conflito", "briga", "discussao", "dificil" -> TENSO;
            default -> NEUTRO;
        };
    }
}
