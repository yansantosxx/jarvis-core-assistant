package com.jarvis.infrastructure.conhecimento;

import com.jarvis.domain.conhecimento.Embedder;
import com.jarvis.domain.conhecimento.FalhaDeEmbeddingException;

/** Usado quando {@code jarvis.conhecimento.embedding.ativo=false}: a busca fica só com o vetor lexical. */
public class EmbedderDesligado implements Embedder {

    @Override
    public float[] vetorizar(String texto) {
        throw new FalhaDeEmbeddingException("Embeddings desligados na configuração.");
    }
}
