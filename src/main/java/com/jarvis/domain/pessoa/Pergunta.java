package com.jarvis.domain.pessoa;

/**
 * Algo que o Jarvis quer saber para entender melhor o usuário e as pessoas ao redor.
 *
 * @param chave      identifica a pergunta (para não repetir cedo demais)
 * @param prioridade menor = mais importante
 */
public record Pergunta(String chave, int prioridade, String texto) {
}
