package com.jarvis.domain.voice;

import java.util.List;
import java.util.Optional;

/** As vozes que o Jarvis pode usar para falar (as instaladas no computador) e a escolhida. */
public interface CatalogoDeVozes {

    /** Uma voz instalada: {@code id} estável (ex.: pt_BR-cadu-medium) e {@code nome} para mostrar. */
    record VozLocal(String id, String nome) {
    }

    List<VozLocal> listar();

    Optional<VozLocal> atual();

    /**
     * Escolhe a voz por id ou por nome (ou pedaço do nome) e guarda a escolha para as próximas vezes.
     *
     * @throws com.jarvis.domain.RegraDeNegocioException se nenhuma voz instalada combinar; a mensagem lista as que existem
     */
    VozLocal escolher(String referencia);
}
