package com.jarvis.domain.ambiente;

import java.util.Optional;

/** Porta de persistência dos ciclos (segundos de fala por dia da semana e hora). */
public interface CiclosRepository {

    Optional<CiclosDeRotina.Estado> carregar();

    void salvar(CiclosDeRotina.Estado estado);
}
