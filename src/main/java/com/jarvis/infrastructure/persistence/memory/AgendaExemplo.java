package com.jarvis.infrastructure.persistence.memory;

import com.jarvis.domain.agenda.Compromisso;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Compromissos de exemplo (mock) para a agenda em memória, sempre relativos a "hoje".
 */
public final class AgendaExemplo {

    private AgendaExemplo() {
    }

    public static List<Compromisso> criar(Clock clock) {
        LocalDate hoje = LocalDate.now(clock);
        return List.of(
                new Compromisso("AGD-001", "Daily do time", hoje,
                        LocalTime.of(9, 0), LocalTime.of(9, 30), "Google Meet"),
                new Compromisso("AGD-002", "Revisão da arquitetura do Jarvis", hoje,
                        LocalTime.of(14, 0), LocalTime.of(15, 0), "Sala 2"),
                new Compromisso("AGD-003", "Academia", hoje,
                        LocalTime.of(18, 30), LocalTime.of(19, 30), ""),
                new Compromisso("AGD-004", "Alinhamento com o cliente", hoje.plusDays(1),
                        LocalTime.of(10, 0), LocalTime.of(11, 0), "Videochamada"),
                new Compromisso("AGD-005", "Planejamento da sprint", hoje.plusDays(2),
                        LocalTime.of(16, 0), LocalTime.of(17, 0), "Sala 1"));
    }
}
