package com.jarvis.domain.demanda;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Utilitario interno do dominio: remove acentos, aparas espacos e converte para maiusculas.
 */
final class Normalizador {

    private Normalizador() {
    }

    static String normalizar(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException("Valor nao pode ser vazio.");
        }
        String semAcento = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return semAcento.toUpperCase(Locale.ROOT);
    }
}
