package com.jarvis.domain.memoria;

import com.jarvis.domain.texto.Textos;

import java.util.Map;

/**
 * Tipos de coisa que o Jarvis guarda sobre o usuário.
 */
public enum CategoriaMemoria {
    PREFERENCIA("Preferências"),
    FATO("Fatos"),
    ROTINA("Rotinas"),
    PESSOA("Pessoas"),
    META("Metas");

    private static final Map<String, CategoriaMemoria> SINONIMOS = Map.ofEntries(
            Map.entry("preferencia", PREFERENCIA), Map.entry("preferencias", PREFERENCIA),
            Map.entry("gosto", PREFERENCIA), Map.entry("gostos", PREFERENCIA),
            Map.entry("fato", FATO), Map.entry("fatos", FATO), Map.entry("informacao", FATO),
            Map.entry("rotina", ROTINA), Map.entry("rotinas", ROTINA), Map.entry("habito", ROTINA),
            Map.entry("habitos", ROTINA),
            Map.entry("pessoa", PESSOA), Map.entry("pessoas", PESSOA), Map.entry("familia", PESSOA),
            Map.entry("contato", PESSOA),
            Map.entry("meta", META), Map.entry("metas", META), Map.entry("objetivo", META),
            Map.entry("objetivos", META));

    private final String titulo;

    CategoriaMemoria(String titulo) {
        this.titulo = titulo;
    }

    public String titulo() {
        return titulo;
    }

    /** Aceita o nome com ou sem acento, no plural ou sinônimos comuns. Texto desconhecido vira {@link #FATO}. */
    public static CategoriaMemoria de(String texto) {
        String chave = Textos.normalizar(texto);
        return SINONIMOS.getOrDefault(chave, FATO);
    }
}
