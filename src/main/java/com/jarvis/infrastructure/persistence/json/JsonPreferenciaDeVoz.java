package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.voice.PreferenciaDeVoz;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Guarda a voz escolhida em {@code data/privado/voz.json}. */
public class JsonPreferenciaDeVoz implements PreferenciaDeVoz {

    private static final TypeReference<Map<String, String>> TIPO = new TypeReference<>() {
    };
    private static final String CHAVE = "piper";

    private final ArquivoJson arquivo;

    public JsonPreferenciaDeVoz(ObjectMapper mapper, Path caminho) {
        this.arquivo = new ArquivoJson(mapper, caminho);
    }

    @Override
    public synchronized Optional<String> ler() {
        try {
            String id = arquivo.ler(TIPO, HashMap::new).get(CHAVE);
            return id == null || id.isBlank() ? Optional.empty() : Optional.of(id);
        } catch (RuntimeException e) {
            return Optional.empty(); // arquivo ilegível: volta para a voz padrão
        }
    }

    @Override
    public synchronized void gravar(String idDaVoz) {
        Map<String, String> mapa = new HashMap<>();
        mapa.put(CHAVE, idDaVoz);
        arquivo.escrever(mapa);
    }
}
