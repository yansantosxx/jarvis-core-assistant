package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.ambiente.CiclosDeRotina;
import com.jarvis.domain.ambiente.CiclosRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/** Guarda os contadores de ciclos em {@code data/privado/ciclos.json}. */
public class JsonCiclosRepository implements CiclosRepository {

    private static final TypeReference<CiclosDeRotina.Estado> TIPO = new TypeReference<>() {
    };

    private final ArquivoJson arquivo;

    public JsonCiclosRepository(ObjectMapper mapper, Path caminho) {
        this.arquivo = new ArquivoJson(mapper, caminho);
    }

    @Override
    public synchronized Optional<CiclosDeRotina.Estado> carregar() {
        if (!Files.exists(arquivo.caminho())) {
            return Optional.empty();
        }
        return Optional.ofNullable(arquivo.ler(TIPO, () -> null));
    }

    @Override
    public synchronized void salvar(CiclosDeRotina.Estado estado) {
        arquivo.escrever(estado);
    }
}
