package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.habito.HabitosRepository;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Guarda os contadores de hábitos em {@code data/privado/habitos.json}. */
public class JsonHabitosRepository implements HabitosRepository {

    private static final TypeReference<Map<String, int[]>> TIPO = new TypeReference<>() {
    };

    private final ArquivoJson arquivo;

    public JsonHabitosRepository(ObjectMapper mapper, Path caminho) {
        this.arquivo = new ArquivoJson(mapper, caminho);
    }

    @Override
    public synchronized Map<String, int[]> carregar() {
        return arquivo.ler(TIPO, HashMap::new);
    }

    @Override
    public synchronized void salvar(Map<String, int[]> contadores) {
        arquivo.escrever(contadores);
    }
}
