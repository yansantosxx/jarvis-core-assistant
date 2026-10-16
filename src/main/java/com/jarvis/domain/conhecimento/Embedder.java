package com.jarvis.domain.conhecimento;

/**
 * Porta que transforma texto em um vetor de significado (embedding): textos com sentido parecido
 * ficam com vetores parecidos, mesmo sem palavras em comum.
 */
public interface Embedder {

    /**
     * @return vetor normalizado (tamanho 1)
     * @throws FalhaDeEmbeddingException se o serviço de embeddings não está disponível
     */
    float[] vetorizar(String texto);
}
