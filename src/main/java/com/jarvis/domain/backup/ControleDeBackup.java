package com.jarvis.domain.backup;

/** O que o resto do Jarvis pode pedir ao backup (ex.: por comando de voz). Nunca lança exceção. */
public interface ControleDeBackup {

    /** Faz um backup agora e devolve o resultado em texto. */
    String fazerAgora();

    /** Quando foi o último backup e onde estão. */
    String situacao();
}
