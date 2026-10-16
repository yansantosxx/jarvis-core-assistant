package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.financa.EstadoDasFinancas;
import com.jarvis.domain.financa.FinancaRepository;

import java.nio.file.Path;

/** Guarda gastos, receitas e limites em {@code data/privado/financas.json}. */
public class JsonFinancaRepository implements FinancaRepository {

    private static final TypeReference<EstadoDasFinancas> TIPO = new TypeReference<>() {
    };

    private final ArquivoJson arquivo;

    public JsonFinancaRepository(ObjectMapper mapper, Path caminho) {
        this.arquivo = new ArquivoJson(mapper, caminho);
    }

    @Override
    public synchronized EstadoDasFinancas carregar() {
        return arquivo.ler(TIPO, EstadoDasFinancas::vazio);
    }

    @Override
    public synchronized void salvar(EstadoDasFinancas estado) {
        arquivo.escrever(estado);
    }
}
