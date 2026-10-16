package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.diario.Anotacao;
import com.jarvis.domain.diario.DiarioRepository;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Guarda o diário em {@code data/privado/diario.json}. */
public class JsonDiarioRepository implements DiarioRepository {

    private static final TypeReference<List<Anotacao>> TIPO = new TypeReference<>() {
    };

    private final ArquivoJson arquivo;

    public JsonDiarioRepository(ObjectMapper mapper, Path caminho) {
        this.arquivo = new ArquivoJson(mapper, caminho);
    }

    @Override
    public synchronized List<Anotacao> listar() {
        return arquivo.ler(TIPO, ArrayList::new);
    }

    @Override
    public synchronized void salvar(List<Anotacao> anotacoes) {
        arquivo.escrever(anotacoes);
    }
}
