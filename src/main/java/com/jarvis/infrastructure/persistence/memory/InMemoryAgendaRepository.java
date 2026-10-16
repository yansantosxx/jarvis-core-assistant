package com.jarvis.infrastructure.persistence.memory;

import com.jarvis.domain.agenda.AgendaRepository;
import com.jarvis.domain.agenda.Compromisso;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Agenda em memória: os dados vivem enquanto o Jarvis estiver aberto.
 */
public class InMemoryAgendaRepository implements AgendaRepository {

    private final List<Compromisso> compromissos;

    public InMemoryAgendaRepository(List<Compromisso> iniciais) {
        this.compromissos = new CopyOnWriteArrayList<>(iniciais);
    }

    @Override
    public List<Compromisso> listarTodos() {
        return List.copyOf(compromissos);
    }

    @Override
    public synchronized void salvar(Compromisso compromisso) {
        compromissos.removeIf(existente -> existente.id().equalsIgnoreCase(compromisso.id()));
        compromissos.add(compromisso);
    }

    @Override
    public synchronized Optional<Compromisso> remover(String id) {
        Optional<Compromisso> existente = compromissos.stream()
                .filter(compromisso -> compromisso.id().equalsIgnoreCase(id))
                .findFirst();
        existente.ifPresent(compromissos::remove);
        return existente;
    }
}
