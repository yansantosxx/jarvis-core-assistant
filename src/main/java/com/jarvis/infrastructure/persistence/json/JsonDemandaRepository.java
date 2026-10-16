package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.demanda.Demanda;
import com.jarvis.domain.demanda.DemandaRepository;
import com.jarvis.infrastructure.persistence.json.dto.DemandaJsonDto;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Persiste as demandas em um arquivo JSON (por padrão {@code data/demandas.json}) usando Jackson.
 * A cada gravação o arquivo inteiro é reescrito em um temporário e movido sobre o original,
 * para que uma falha no meio nunca deixe o arquivo pela metade.
 */
public class JsonDemandaRepository implements DemandaRepository {

    private static final TypeReference<List<DemandaJsonDto>> TIPO_LISTA = new TypeReference<>() {
    };

    private final ObjectMapper mapper;
    private final Path arquivo;
    private final ReentrantLock trava = new ReentrantLock();

    public JsonDemandaRepository(ObjectMapper mapper, Path arquivo) {
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.arquivo = Objects.requireNonNull(arquivo, "arquivo").toAbsolutePath();
    }

    @Override
    public List<Demanda> listarTodas() {
        trava.lock();
        try {
            return List.copyOf(ler());
        } finally {
            trava.unlock();
        }
    }

    @Override
    public Optional<Demanda> buscarPorId(String id) {
        String procurado = id == null ? "" : id.trim();
        trava.lock();
        try {
            return ler().stream()
                    .filter(demanda -> demanda.id().equalsIgnoreCase(procurado))
                    .findFirst();
        } finally {
            trava.unlock();
        }
    }

    @Override
    public void salvar(Demanda demanda) {
        Objects.requireNonNull(demanda, "demanda");
        trava.lock();
        try {
            List<Demanda> demandas = new ArrayList<>(ler());
            boolean substituida = false;
            for (int i = 0; i < demandas.size(); i++) {
                if (demandas.get(i).id().equalsIgnoreCase(demanda.id())) {
                    demandas.set(i, demanda);
                    substituida = true;
                    break;
                }
            }
            if (!substituida) {
                demandas.add(demanda);
            }
            escrever(demandas);
        } finally {
            trava.unlock();
        }
    }

    /** Se o arquivo ainda não existe, a base está vazia. */
    private List<Demanda> ler() {
        if (!Files.exists(arquivo)) {
            return List.of();
        }
        try {
            List<DemandaJsonDto> dtos = mapper.readValue(arquivo.toFile(), TIPO_LISTA);
            if (dtos == null) {
                return List.of();
            }
            List<Demanda> demandas = new ArrayList<>(dtos.size());
            for (DemandaJsonDto dto : dtos) {
                try {
                    demandas.add(dto.toDomain());
                } catch (IllegalArgumentException | NullPointerException e) {
                    throw new IllegalStateException(
                            "Demanda inválida em " + arquivo + " (id=" + dto.id() + "): " + e.getMessage(), e);
                }
            }
            return demandas;
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível ler " + arquivo + ": " + e.getMessage(), e);
        }
    }

    private void escrever(List<Demanda> demandas) {
        List<DemandaJsonDto> dtos = demandas.stream().map(DemandaJsonDto::fromDomain).toList();
        Path pasta = arquivo.getParent();
        try {
            Files.createDirectories(pasta);
            Path temporario = Files.createTempFile(pasta, "demandas-", ".tmp");
            try {
                mapper.writerWithDefaultPrettyPrinter().writeValue(temporario.toFile(), dtos);
                try {
                    Files.move(temporario, arquivo,
                            StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temporario, arquivo, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporario);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível gravar " + arquivo + ": " + e.getMessage(), e);
        }
    }
}
