package com.jarvis.domain.conhecimento;

/**
 * O serviço de embeddings (Ollama) não respondeu. A busca continua funcionando só com o vetor
 * lexical, e o índice é completado depois, quando o serviço voltar.
 */
public class FalhaDeEmbeddingException extends RuntimeException {

    public FalhaDeEmbeddingException(String mensagem) {
        super(mensagem);
    }

    public FalhaDeEmbeddingException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
