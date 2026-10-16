package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.pessoa.Pessoa;
import com.jarvis.domain.pessoa.PessoaRepository;
import com.jarvis.infrastructure.persistence.json.dto.PessoaJsonDto;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Guarda as pessoas em um JSON (por padrão {@code data/privado/pessoas.json}, fora do Git).
 */
public class JsonPessoaRepository implements PessoaRepository {

    private static final TypeReference<List<PessoaJsonDto>> TIPO = new TypeReference<>() {
    };

    private final ArquivoJson arquivo;
    private final ReentrantLock trava = new ReentrantLock();

    public JsonPessoaRepository(ObjectMapper mapper, Path caminho) {
        this.arquivo = new ArquivoJson(mapper, caminho);
    }

    @Override
    public List<Pessoa> listarTodas() {
        trava.lock();
        try {
            return List.copyOf(ler());
        } finally {
            trava.unlock();
        }
    }

    @Override
    public void salvar(Pessoa pessoa) {
        trava.lock();
        try {
            List<Pessoa> pessoas = new ArrayList<>(ler());
            pessoas.removeIf(existente -> existente.id().equalsIgnoreCase(pessoa.id()));
            pessoas.add(pessoa);
            gravar(pessoas);
        } finally {
            trava.unlock();
        }
    }

    @Override
    public Optional<Pessoa> remover(String id) {
        trava.lock();
        try {
            List<Pessoa> pessoas = new ArrayList<>(ler());
            Optional<Pessoa> achada = pessoas.stream().filter(p -> p.id().equalsIgnoreCase(id)).findFirst();
            if (achada.isPresent()) {
                pessoas.remove(achada.get());
                gravar(pessoas);
            }
            return achada;
        } finally {
            trava.unlock();
        }
    }

    private void gravar(List<Pessoa> pessoas) {
        arquivo.escrever(pessoas.stream().map(PessoaJsonDto::fromDomain).toList());
    }

    private List<Pessoa> ler() {
        List<PessoaJsonDto> dtos = arquivo.ler(TIPO, List::of);
        List<Pessoa> pessoas = new ArrayList<>(dtos.size());
        for (PessoaJsonDto dto : dtos) {
            try {
                pessoas.add(dto.toDomain());
            } catch (RuntimeException e) {
                throw new IllegalStateException("Pessoa inválida em " + arquivo.caminho()
                        + " (id=" + dto.id() + "): " + e.getMessage(), e);
            }
        }
        return pessoas;
    }
}
