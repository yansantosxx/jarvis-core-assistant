package com.jarvis.domain.ambiente;

import java.util.Optional;

/** Repositórios que não guardam nada, para testes que não olham a persistência. */
public final class RepositoriosNulos {

    private RepositoriosNulos() {
    }

    public static PerfilDeVozRepository perfil() {
        return new PerfilDeVozRepository() {
            public Optional<PerfilDeVoz.Estado> carregar() {
                return Optional.empty();
            }

            public void salvar(PerfilDeVoz.Estado estado) {
            }
        };
    }

    public static CiclosRepository ciclos() {
        return new CiclosRepository() {
            public Optional<CiclosDeRotina.Estado> carregar() {
                return Optional.empty();
            }

            public void salvar(CiclosDeRotina.Estado estado) {
            }
        };
    }
}
