package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.conhecimento.ConhecimentoRepository;
import com.jarvis.domain.conhecimento.Trecho;
import com.jarvis.infrastructure.persistence.json.dto.TrechoJsonDto;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Índice dos documentos em um JSON (por padrão {@code data/privado/conhecimento.json}). O arquivo
 * é lido uma vez e fica em memória; cada alteração regrava o arquivo inteiro de forma atômica.
 */
public class JsonConhecimentoRepository implements ConhecimentoRepository {

    private static final TypeReference<List<TrechoJsonDto>> TIPO = new TypeReference<>() {
    };

    private final ArquivoJson arquivo;
    private final ReentrantLock trava = new ReentrantLock();
    private List<Trecho> cache;

    public JsonConhecimentoRepository(ObjectMapper mapper, Path caminho) {
        this.arquivo = new ArquivoJson(mapper, caminho);
    }

    @Override
    public List<Trecho> listarTodos() {
        trava.lock();
        try {
            return List.copyOf(carregado());
        } finally {
            trava.unlock();
        }
    }

    @Override
    public void substituirFonte(String fonte, List<Trecho> novos) {
        trava.lock();
        try {
            List<Trecho> atualizada = new ArrayList<>(carregado());
            atualizada.removeIf(t -> t.fonte().equals(fonte));
            atualizada.addAll(novos);
            gravar(atualizada);
        } finally {
            trava.unlock();
        }
    }

    @Override
    public int removerFonte(String fonte) {
        trava.lock();
        try {
            List<Trecho> atualizada = new ArrayList<>(carregado());
            int antes = atualizada.size();
            atualizada.removeIf(t -> t.fonte().equals(fonte));
            int removidos = antes - atualizada.size();
            if (removidos > 0) {
                gravar(atualizada);
            }
            return removidos;
        } finally {
            trava.unlock();
        }
    }

    private List<Trecho> carregado() {
        if (cache == null) {
            List<Trecho> lidos = new ArrayList<>();
            for (TrechoJsonDto dto : arquivo.ler(TIPO, List::of)) {
                lidos.add(dto.toDomain());
            }
            cache = lidos;
        }
        return cache;
    }

    private void gravar(List<Trecho> trechos) {
        arquivo.escrever(trechos.stream().map(TrechoJsonDto::fromDomain).toList());
        cache = trechos;
    }
}
