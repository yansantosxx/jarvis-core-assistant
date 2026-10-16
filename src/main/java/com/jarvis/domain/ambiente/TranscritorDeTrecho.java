package com.jarvis.domain.ambiente;

/**
 * Porta que transforma um trecho de áudio em texto, usando o ouvido ativo.
 */
public interface TranscritorDeTrecho {

    /** @return o texto, ou vazio se nada foi entendido */
    String transcrever(Trecho trecho);
}
