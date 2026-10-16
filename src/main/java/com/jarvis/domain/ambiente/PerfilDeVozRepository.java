package com.jarvis.domain.ambiente;

import java.util.Optional;

/** Porta de persistência do perfil de voz do usuário. */
public interface PerfilDeVozRepository {

    Optional<PerfilDeVoz.Estado> carregar();

    void salvar(PerfilDeVoz.Estado estado);
}
