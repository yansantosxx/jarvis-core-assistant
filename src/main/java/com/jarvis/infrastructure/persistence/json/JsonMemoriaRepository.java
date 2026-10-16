package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.memoria.Memoria;
import com.jarvis.domain.memoria.MemoriaRepository;
import com.jarvis.infrastructure.persistence.json.dto.MemoriaJsonDto;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Guarda a memória de longo prazo em um JSON (por padrão {@code data/privado/memoria.json}, fora do Git).
 */
public class JsonMemoriaRepository implements MemoriaRepository {

    private static final TypeReference<List<MemoriaJsonDto>> TIPO = new TypeReference<>() {
    };

    private final ArquivoJson arquivo;
    private final ReentrantLock trava = new ReentrantLock();

    public JsonMemoriaRepository(ObjectMapper mapper, Path caminho) {
        this.arquivo = new ArquivoJson(mapper, caminho);
    }

    @Override
    public List<Memoria> listarTodas() {
        trava.lock();
        try {
            return List.copyOf(ler());
        } finally {
            trava.unlock();
        }
    }

    @Override
    public void salvar(Memoria memoria) {
        trava.lock();
        try {
            List<Memoria> memorias = new ArrayList<>(ler());
            memorias.removeIf(existente -> existente.id().equalsIgnoreCase(memoria.id()));
            memorias.add(memoria);
            arquivo.escrever(memorias.stream().map(MemoriaJsonDto::fromDomain).toList());
        } finally {
            trava.unlock();
        }
    }

    @Override
    public Optional<Memoria> remover(String id) {
        trava.lock();
        try {
            List<Memoria> memorias = new ArrayList<>(ler());
            Optional<Memoria> achada = memorias.stream().filter(m -> m.id().equalsIgnoreCase(id)).findFirst();
            if (achada.isPresent()) {
                memorias.remove(achada.get());
                arquivo.escrever(memorias.stream().map(MemoriaJsonDto::fromDomain).toList());
            }
            return achada;
        } finally {
            trava.unlock();
        }
    }

    private List<Memoria> ler() {
        List<MemoriaJsonDto> dtos = arquivo.ler(TIPO, List::of);
        List<Memoria> memorias = new ArrayList<>(dtos.size());
        for (MemoriaJsonDto dto : dtos) {
            try {
                memorias.add(dto.toDomain());
            } catch (RuntimeException e) {
                throw new IllegalStateException("Memória inválida em " + arquivo.caminho()
                        + " (id=" + dto.id() + "): " + e.getMessage(), e);
            }
        }
        return memorias;
    }
}
