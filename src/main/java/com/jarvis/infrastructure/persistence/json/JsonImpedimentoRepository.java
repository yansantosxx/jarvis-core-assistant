package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.impedimento.Impedimento;
import com.jarvis.domain.impedimento.ImpedimentoRepository;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Guarda os impedimentos em {@code data/privado/impedimentos.json}. */
public class JsonImpedimentoRepository implements ImpedimentoRepository {

    private static final TypeReference<List<Impedimento>> TIPO = new TypeReference<>() {
    };

    private final ArquivoJson arquivo;

    public JsonImpedimentoRepository(ObjectMapper mapper, Path caminho) {
        this.arquivo = new ArquivoJson(mapper, caminho);
    }

    @Override
    public synchronized List<Impedimento> listar() {
        return arquivo.ler(TIPO, ArrayList::new);
    }

    @Override
    public synchronized void salvar(List<Impedimento> impedimentos) {
        arquivo.escrever(impedimentos);
    }
}
