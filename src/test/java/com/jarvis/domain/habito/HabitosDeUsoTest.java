package com.jarvis.domain.habito;

import com.jarvis.domain.general.Grupo;
import com.jarvis.domain.lembrete.RelogioMutavel;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HabitosDeUsoTest {

    private static final class Memoria implements HabitosRepository {
        Map<String, int[]> dados = new HashMap<>();

        @Override
        public Map<String, int[]> carregar() {
            return dados;
        }

        @Override
        public void salvar(Map<String, int[]> contadores) {
            dados = contadores;
        }
    }

    /** Registra um pedido por dia útil às 8h, durante as semanas pedidas, começando numa segunda. */
    private static void diasUteisDeManha(HabitosDeUso h, RelogioMutavel relogio, int semanas) {
        for (int semana = 0; semana < semanas; semana++) {
            for (int dia = 0; dia < 7; dia++) {
                if (dia < 5) {
                    h.registrar(EnumSet.of(Grupo.AGENDA));
                }
                relogio.avancar(Duration.ofDays(1));
            }
        }
    }

    @Test
    void comPoucosPedidosNaoInventaPadrao() {
        RelogioMutavel relogio = new RelogioMutavel(LocalDateTime.of(2026, 10, 12, 8, 0));
        HabitosDeUso h = new HabitosDeUso(new Memoria(), relogio);
        for (int i = 0; i < HabitosDeUso.AMOSTRAS_MINIMAS - 1; i++) {
            h.registrar(EnumSet.of(Grupo.AGENDA));
            relogio.avancar(Duration.ofDays(1));
        }

        assertEquals("", h.resumo());
        assertEquals(HabitosDeUso.AMOSTRAS_MINIMAS - 1, h.totalDePedidos());
    }

    @Test
    void umDiaDeMuitaConversaNaoViraHabito() {
        RelogioMutavel relogio = new RelogioMutavel(LocalDateTime.of(2026, 10, 12, 8, 0));
        HabitosDeUso h = new HabitosDeUso(new Memoria(), relogio);
        for (int i = 0; i < 40; i++) {
            h.registrar(EnumSet.of(Grupo.AGENDA));
        }
        relogio.avancar(Duration.ofDays(30));
        h.registrar(EnumSet.of(Grupo.AGENDA)); // dois dias só, mesmo com histórico longo

        assertEquals("", h.resumo());
    }

    @Test
    void historicoCurtoNaoViraHabitoMesmoComDiasDiferentes() {
        RelogioMutavel relogio = new RelogioMutavel(LocalDateTime.of(2026, 10, 12, 8, 0));
        HabitosDeUso h = new HabitosDeUso(new Memoria(), relogio);
        for (int dia = 0; dia < 10; dia++) { // 10 dias seguidos: poucos dias para chamar de hábito
            h.registrar(EnumSet.of(Grupo.AGENDA));
            h.registrar(EnumSet.of(Grupo.AGENDA));
            relogio.avancar(Duration.ofDays(1));
        }

        assertEquals("", h.resumo());
    }

    @Test
    void percebeHorarioEDiasUteisSoComSemanasDeHistorico() {
        RelogioMutavel relogio = new RelogioMutavel(LocalDateTime.of(2026, 10, 12, 8, 0)); // segunda
        HabitosDeUso h = new HabitosDeUso(new Memoria(), relogio);
        diasUteisDeManha(h, relogio, 3);

        String resumo = h.resumo();

        assertTrue(resumo.contains("Agenda"), resumo);
        assertTrue(resumo.contains("15 pedidos em 15 dias diferentes"), resumo);
        assertTrue(resumo.contains("entre 7h e 10h"), resumo);
        assertTrue(resumo.contains("dias úteis"), resumo);
    }

    @Test
    void habitoAntigoSemPedidoRecenteDeixaDeSerCitado() {
        RelogioMutavel relogio = new RelogioMutavel(LocalDateTime.of(2026, 10, 12, 8, 0));
        HabitosDeUso h = new HabitosDeUso(new Memoria(), relogio);
        diasUteisDeManha(h, relogio, 3);
        assertFalse(h.resumo().isEmpty());

        relogio.avancar(Duration.ofDays(60));

        assertEquals("", h.resumo());
    }

    @Test
    void contadoresAntigosSemDatasNaoViramHabito() {
        Memoria antiga = new Memoria();
        int[] contadores = new int[168];
        contadores[8] = 50; // segunda, 8h: muitos pedidos, mas sem nenhuma data guardada
        antiga.dados.put("agenda", contadores);
        RelogioMutavel relogio = new RelogioMutavel(LocalDateTime.of(2026, 10, 12, 8, 0));
        HabitosDeUso h = new HabitosDeUso(antiga, relogio);

        assertEquals("", h.resumo());
        assertEquals(50, h.totalDePedidos());
    }

    @Test
    void horarioEspalhadoNaoGanhaFaixaDeHora() {
        RelogioMutavel relogio = new RelogioMutavel(LocalDateTime.of(2026, 10, 12, 0, 0));
        HabitosDeUso h = new HabitosDeUso(new Memoria(), relogio);
        for (int i = 0; i < 24; i++) { // um pedido por dia, em horas bem diferentes
            h.registrar(EnumSet.of(Grupo.AGENDA));
            relogio.avancar(Duration.ofHours(25));
        }

        String resumo = h.resumo();

        assertTrue(resumo.contains("Agenda"), resumo);
        assertFalse(resumo.contains("quase sempre"), resumo);
    }

    @Test
    void conversaLivreTambemContaEFalhaDoDiscoNaoQuebra() {
        HabitosRepository quebrado = new HabitosRepository() {
            @Override
            public Map<String, int[]> carregar() {
                return new HashMap<>();
            }

            @Override
            public void salvar(Map<String, int[]> contadores) {
                throw new IllegalStateException("disco cheio");
            }
        };
        HabitosDeUso h = new HabitosDeUso(quebrado, new RelogioMutavel(LocalDateTime.of(2026, 10, 12, 8, 0)));

        h.registrar(EnumSet.noneOf(Grupo.class)); // não lança
    }
}
