package com.jarvis.application.service;

import com.jarvis.domain.agenda.Compromisso;
import com.jarvis.domain.financa.Lancamento;
import com.jarvis.domain.lembrete.Lembrete;
import com.jarvis.domain.lembrete.Recorrencia;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResumoDoDiaTest {

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    /** Segunda-feira, 19/10/2026, 07:45 em São Paulo. */
    private static final Clock MANHA = Clock.fixed(Instant.parse("2026-10-19T10:45:00Z"), SP);

    private static ResumoDoDia resumo(Path pasta, Clock relogio, List<Compromisso> agenda, List<Lembrete> lembretes,
                                      List<Lancamento> lancamentos, Optional<String> tema) {
        return new ResumoDoDia(dia -> agenda.stream().filter(c -> c.data().equals(dia)).toList(), () -> lembretes,
                mes -> lancamentos.stream().filter(l -> YearMonth.from(l.data()).equals(mes)).toList(), () -> tema,
                t -> Optional.of("Santos vence o clássico (ge.globo)"), relogio, LocalTime.of(7, 30), true, pasta.resolve("resumo.json"));
    }

    @Test
    void resumoCompletoCurtoParaFalar(@TempDir Path pasta) {
        LocalDate hoje = LocalDate.of(2026, 10, 19);
        ResumoDoDia r = resumo(pasta, MANHA,
                List.of(new Compromisso("1", "Dentista", hoje, LocalTime.of(15, 30), LocalTime.of(16, 30), ""),
                        new Compromisso("2", "Reunião", hoje, LocalTime.of(10, 0), LocalTime.of(11, 0), ""),
                        new Compromisso("3", "Amanhã", hoje.plusDays(1), LocalTime.of(9, 0), LocalTime.of(10, 0), "")),
                List.of(new Lembrete("a", "pagar a luz", LocalDateTime.of(hoje, LocalTime.of(9, 0)), Recorrencia.NENHUMA),
                        new Lembrete("b", "já passou", LocalDateTime.of(hoje, LocalTime.of(6, 0)), Recorrencia.NENHUMA)),
                List.of(new Lancamento("g1", Lancamento.Tipo.GASTO, 45210, "Mercado", "", LocalDate.of(2026, 10, 17)),
                        new Lancamento("g2", Lancamento.Tipo.GASTO, 8990, "Farmácia", "", LocalDate.of(2026, 10, 14)),
                        new Lancamento("g3", Lancamento.Tipo.GASTO, 99900, "Antigo", "", LocalDate.of(2026, 10, 1)),
                        new Lancamento("r1", Lancamento.Tipo.RECEITA, 500000, "Salário", "", LocalDate.of(2026, 10, 15))),
                Optional.of("santos"));

        String t = r.montar();

        assertTrue(t.startsWith("Bom dia! Hoje é segunda-feira, 19 de outubro."), t);
        assertTrue(t.contains("Na agenda, 2 compromissos: Reunião às 10h00, Dentista às 15h30."), t);
        assertTrue(t.contains("Lembretes: pagar a luz às 9h00."), t);
        assertFalse(t.contains("já passou"), t);
        assertTrue(t.contains("Nos últimos 7 dias você registrou R$ 542,00 em gastos, mais em Mercado (R$ 452,10)."), t);
        assertTrue(t.contains("Sobre santos: Santos vence o clássico (ge.globo)."), t);
    }

    @Test
    void diaVazioAindaDizAlgoUtilEUmaParteQueFalhaNaoDerrubaAsOutras(@TempDir Path pasta) {
        ResumoDoDia r = new ResumoDoDia(dia -> List.of(), () -> {
            throw new IllegalStateException("arquivo de lembretes estragado");
        }, mes -> List.of(), Optional::empty, t -> Optional.empty(), MANHA, LocalTime.of(7, 30), true, pasta.resolve("resumo.json"));

        assertEquals("Bom dia! Hoje é segunda-feira, 19 de outubro. Agenda livre hoje.", r.montar());
    }

    @Test
    void saiUmaVezPorManhaDepoisDoHorarioEAntesDoMeioDia(@TempDir Path pasta) {
        ResumoDoDia cedo = resumo(pasta, Clock.fixed(Instant.parse("2026-10-19T09:00:00Z"), SP), List.of(), List.of(), List.of(), Optional.empty());
        ResumoDoDia r = resumo(pasta, MANHA, List.of(), List.of(), List.of(), Optional.empty());
        ResumoDoDia tarde = resumo(pasta.resolve("outra"), Clock.fixed(Instant.parse("2026-10-19T16:00:00Z"), SP), List.of(), List.of(), List.of(),
                Optional.empty());

        assertFalse(cedo.deveFalarAgora(), "06:00 é antes do horário");
        assertFalse(tarde.deveFalarAgora(), "13:00 já passou da manhã");
        assertTrue(r.deveFalarAgora());
        r.marcarEntregue();
        assertFalse(r.deveFalarAgora(), "hoje já saiu");
        ResumoDoDia amanha = resumo(pasta, Clock.offset(MANHA, Duration.ofDays(1)), List.of(), List.of(), List.of(), Optional.empty());
        assertTrue(amanha.deveFalarAgora());
    }

    @Test
    void desligadoNuncaSaiSozinho(@TempDir Path pasta) {
        ResumoDoDia r = new ResumoDoDia(dia -> List.of(), List::of, mes -> List.of(), Optional::empty, t -> Optional.empty(), MANHA,
                LocalTime.of(7, 30), false, pasta.resolve("resumo.json"));

        assertFalse(r.deveFalarAgora());
    }
}
