package com.jarvis.domain.avaliacao;

/** Uma pergunta fixa do teste, com o critério que a corrige. */
public record Questao(String id, Categoria categoria, String pergunta, Criterio criterio) {
}
