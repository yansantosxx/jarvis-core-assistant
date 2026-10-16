package com.jarvis.domain.agenda;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Regras de negócio da agenda: consulta por dia, próximos compromissos, agendamento sem
 * conflito de horário e cancelamento.
 */
public class AgendaService {

    private static final int MAXIMO_DIAS_DE_CONSULTA = 30;
    private static final Comparator<Compromisso> POR_DATA_E_HORA =
            Comparator.comparing(Compromisso::data).thenComparing(Compromisso::inicio);

    private final AgendaRepository repository;
    private final Clock clock;

    public AgendaService(AgendaRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public LocalDate hoje() {
        return LocalDate.now(clock);
    }

    public List<Compromisso> listarDoDia(LocalDate data) {
        Objects.requireNonNull(data, "data");
        return repository.listarTodos().stream()
                .filter(compromisso -> compromisso.data().equals(data))
                .sorted(POR_DATA_E_HORA)
                .toList();
    }

    /**
     * Compromissos de hoje até {@code dias} dias à frente (limitado a 30) que ainda não terminaram.
     */
    public List<Compromisso> listarProximos(int dias) {
        int janela = Math.max(1, Math.min(dias, MAXIMO_DIAS_DE_CONSULTA));
        LocalDate inicioDaJanela = hoje();
        LocalDate fimDaJanela = inicioDaJanela.plusDays(janela - 1L);
        LocalDateTime agora = LocalDateTime.now(clock);
        return repository.listarTodos().stream()
                .filter(c -> !c.data().isBefore(inicioDaJanela) && !c.data().isAfter(fimDaJanela))
                .filter(c -> c.terminaEm().isAfter(agora))
                .sorted(POR_DATA_E_HORA)
                .toList();
    }

    public synchronized Compromisso agendar(
            String titulo, LocalDate data, LocalTime inicio, LocalTime fim, String local) {
        Objects.requireNonNull(data, "data");
        if (data.isBefore(hoje())) {
            throw new IllegalArgumentException("Não é possível agendar em uma data passada (" + data + ").");
        }
        Compromisso novo = new Compromisso(novoId(), titulo, data, inicio, fim, local);
        repository.listarTodos().stream()
                .filter(novo::conflitaCom)
                .findFirst()
                .ifPresent(existente -> {
                    throw new ConflitoDeAgendaException(existente);
                });
        repository.salvar(novo);
        return novo;
    }

    public synchronized Compromisso cancelar(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Informe o ID do compromisso.");
        }
        return repository.remover(id.trim())
                .orElseThrow(() -> new IllegalArgumentException("Compromisso '" + id.trim() + "' não encontrado."));
    }

    private static String novoId() {
        return "AGD-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
    }
}
