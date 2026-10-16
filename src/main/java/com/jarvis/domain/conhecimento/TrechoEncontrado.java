package com.jarvis.domain.conhecimento;

/** Resultado de uma busca: de onde veio, o texto e quão relevante é (0 a 1). */
public record TrechoEncontrado(String fonte, String texto, double pontuacao) {
}
