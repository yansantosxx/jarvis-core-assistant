package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.lembrete.Lembrete;
import com.jarvis.domain.lembrete.LembreteRepository;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Guarda os lembretes em {@code data/privado/lembretes.json}. */
public class JsonLembreteRepository implements LembreteRepository {

    private static final TypeReference<List<Lembrete>> TIPO = new TypeReference<>() {
    };

    private final ArquivoJson arquivo;

    public JsonLembreteRepository(ObjectMapper mapper, Path caminho) {
        this.arquivo = new ArquivoJson(mapper, caminho);
    }

    @Override
    public synchronized List<Lembrete> listar() {
        return arquivo.ler(TIPO, ArrayList::new);
    }

    @Override
    public synchronized void salvar(List<Lembrete> lembretes) {
        arquivo.escrever(lembretes);
    }
}
