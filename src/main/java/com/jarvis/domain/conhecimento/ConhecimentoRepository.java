package com.jarvis.domain.conhecimento;

import java.util.List;

/**
 * Porta de persistência dos trechos indexados.
 */
public interface ConhecimentoRepository {

    List<Trecho> listarTodos();

    /** Troca todos os trechos da fonte pelos novos (vazio apaga a fonte). */
    void substituirFonte(String fonte, List<Trecho> novos);

    /** Remove a fonte e devolve quantos trechos tinha. */
    int removerFonte(String fonte);
}
