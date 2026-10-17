package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.ambiente.VozesConhecidas;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Guarda as vozes das pessoas apresentadas em {@code data/privado/vozes-conhecidas.json}. */
public class JsonVozesConhecidasRepository implements VozesConhecidas.Repositorio {

    private static final TypeReference<Map<String, VozesConhecidas.Voz>> TIPO = new TypeReference<>() {
    };

    private final ArquivoJson arquivo;

    public JsonVozesConhecidasRepository(ObjectMapper mapper, Path caminho) {
        this.arquivo = new ArquivoJson(mapper, caminho);
    }

    @Override
    public synchronized Map<String, VozesConhecidas.Voz> carregar() {
        if (!Files.exists(arquivo.caminho())) {
            return Map.of();
        }
        Map<String, VozesConhecidas.Voz> lidas = arquivo.ler(TIPO, () -> Map.of());
        return lidas == null ? Map.of() : lidas;
    }

    @Override
    public synchronized void salvar(Map<String, VozesConhecidas.Voz> vozes) {
        arquivo.escrever(vozes);
    }
}
