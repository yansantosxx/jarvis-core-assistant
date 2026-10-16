package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.ambiente.PerfilDeVoz;
import com.jarvis.domain.ambiente.PerfilDeVozRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/** Guarda o perfil da voz do usuário em {@code data/privado/voz-usuario.json}. */
public class JsonPerfilDeVozRepository implements PerfilDeVozRepository {

    private static final TypeReference<PerfilDeVoz.Estado> TIPO = new TypeReference<>() {
    };

    private final ArquivoJson arquivo;

    public JsonPerfilDeVozRepository(ObjectMapper mapper, Path caminho) {
        this.arquivo = new ArquivoJson(mapper, caminho);
    }

    @Override
    public synchronized Optional<PerfilDeVoz.Estado> carregar() {
        if (!Files.exists(arquivo.caminho())) {
            return Optional.empty();
        }
        return Optional.ofNullable(arquivo.ler(TIPO, () -> null));
    }

    @Override
    public synchronized void salvar(PerfilDeVoz.Estado estado) {
        arquivo.escrever(estado);
    }
}
