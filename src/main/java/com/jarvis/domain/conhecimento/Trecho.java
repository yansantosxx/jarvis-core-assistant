package com.jarvis.domain.conhecimento;

import java.util.Objects;

/**
 * Um pedaço de um documento, com os vetores usados na busca.
 *
 * @param semantico embedding do Ollama; {@code null} se o serviço estava fora do ar na indexação
 */
public record Trecho(String fonte, String hashDaFonte, int indice, String texto, float[] lexico, float[] semantico) {

    public Trecho {
        Objects.requireNonNull(fonte, "fonte");
        Objects.requireNonNull(hashDaFonte, "hashDaFonte");
        Objects.requireNonNull(texto, "texto");
        Objects.requireNonNull(lexico, "lexico");
    }
}
