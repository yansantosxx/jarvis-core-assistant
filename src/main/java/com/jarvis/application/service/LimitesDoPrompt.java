package com.jarvis.application.service;

/**
 * Quanto do que o Jarvis sabe entra no prompt a cada mensagem.
 *
 * @param caracteresDoPerfil    tamanho máximo do resumo da memória do usuário
 * @param trechosDeDocumentos   quantos trechos de documentos (RAG) no máximo
 * @param caracteresDoContexto  tamanho máximo do texto desses trechos
 */
public record LimitesDoPrompt(int caracteresDoPerfil, int trechosDeDocumentos, int caracteresDoContexto) {
}
