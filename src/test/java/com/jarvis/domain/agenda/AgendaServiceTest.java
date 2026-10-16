package com.jarvis.domain.agenda;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgendaServiceTest {

    /** "Agora" fixo: sexta-feira 2026-10-16, 12:00 em São Paulo. */
    private static final Clock RELOGIO = Clock.fixed(
            Instant.parse("2026-10-16T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private static final LocalDate HOJE = LocalDate.of(2026, 10, 16);

    private static final class RepositorioFalso implements AgendaRepository {
        private final List<Compromisso> itens = new ArrayList<>();

        @Override
        public List<Compromisso> listarTodos() {
            return List.copyOf(itens);
        }

        @Override
        public void salvar(Compromisso compromisso) {
            itens.add(compromisso);
        }

        @Override
        public Optional<Compromisso> remover(String id) {
            Optional<Compromisso> achado = itens.stream().filter(c -> c.id().equalsIgnoreCase(id)).findFirst();
            achado.ifPresent(itens::remove);
            return achado;
        }
    }

    private static LocalTime h(int hora, int minuto) {
        return LocalTime.of(hora, minuto);
    }

    @Test
    void agendaCompromissoSemConflito() {
        AgendaService servico = new AgendaService(new RepositorioFalso(), RELOGIO);

        Compromisso criado = servico.agendar("Dentista", HOJE, h(15, 0), h(16, 0), "Clínica");

        assertTrue(criado.id().startsWith("AGD-"));
        assertEquals(List.of(criado), servico.listarDoDia(HOJE));
    }

    @Test
    void recusaCompromissoQueSobrepoeOutro() {
        AgendaService servico = new AgendaService(new RepositorioFalso(), RELOGIO);
        servico.agendar("Reunião", HOJE, h(14, 0), h(15, 0), "");

        ConflitoDeAgendaException erro = assertThrows(ConflitoDeAgendaException.class,
                () -> servico.agendar("Outra", HOJE, h(14, 30), h(15, 30), ""));

        assertTrue(erro.getMessage().contains("Reunião"));
    }

    @Test
    void compromissosQueSoEncostamNaoConflitam() {
        AgendaService servico = new AgendaService(new RepositorioFalso(), RELOGIO);
        servico.agendar("Primeiro", HOJE, h(14, 0), h(15, 0), "");

        servico.agendar("Segundo", HOJE, h(15, 0), h(16, 0), "");

        assertEquals(2, servico.listarDoDia(HOJE).size());
    }

    @Test
    void recusaDataPassadaEHorarioInvalido() {
        AgendaService servico = new AgendaService(new RepositorioFalso(), RELOGIO);

        assertThrows(IllegalArgumentException.class,
                () -> servico.agendar("Ontem", HOJE.minusDays(1), h(10, 0), h(11, 0), ""));
        assertThrows(IllegalArgumentException.class,
                () -> servico.agendar("Invertido", HOJE, h(11, 0), h(10, 0), ""));
        assertThrows(IllegalArgumentException.class,
                () -> servico.agendar("  ", HOJE, h(10, 0), h(11, 0), ""));
    }

    @Test
    void listaDoDiaOrdenadaPorHorario() {
        AgendaService servico = new AgendaService(new RepositorioFalso(), RELOGIO);
        servico.agendar("Tarde", HOJE, h(17, 0), h(18, 0), "");
        servico.agendar("Cedo", HOJE, h(13, 0), h(14, 0), "");

        List<String> titulos = servico.listarDoDia(HOJE).stream().map(Compromisso::titulo).toList();

        assertEquals(List.of("Cedo", "Tarde"), titulos);
    }

    @Test
    void proximosIgnoraOsQueJaTerminaram() {
        RepositorioFalso repositorio = new RepositorioFalso();
        repositorio.salvar(new Compromisso("AGD-1", "Já passou", HOJE, h(9, 0), h(10, 0), ""));
        repositorio.salvar(new Compromisso("AGD-2", "Hoje à tarde", HOJE, h(14, 0), h(15, 0), ""));
        repositorio.salvar(new Compromisso("AGD-3", "Amanhã", HOJE.plusDays(1), h(9, 0), h(10, 0), ""));
        repositorio.salvar(new Compromisso("AGD-4", "Daqui a 5 dias", HOJE.plusDays(5), h(9, 0), h(10, 0), ""));
        AgendaService servico = new AgendaService(repositorio, RELOGIO);

        List<String> hoje = servico.listarProximos(1).stream().map(Compromisso::id).toList();
        List<String> tresDias = servico.listarProximos(3).stream().map(Compromisso::id).toList();

        assertEquals(List.of("AGD-2"), hoje);
        assertEquals(List.of("AGD-2", "AGD-3"), tresDias);
    }

    @Test
    void cancelaPorIdEFalhaQuandoNaoExiste() {
        AgendaService servico = new AgendaService(new RepositorioFalso(), RELOGIO);
        Compromisso criado = servico.agendar("Cancelável", HOJE, h(15, 0), h(16, 0), "");

        assertEquals(criado, servico.cancelar(criado.id().toLowerCase()));
        assertEquals(0, servico.listarDoDia(HOJE).size());
        assertThrows(IllegalArgumentException.class, () -> servico.cancelar("AGD-INEXISTENTE"));
    }
}
