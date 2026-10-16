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

    @Test
    void comPoucosPedidosNaoInventaPadrao() {
        RelogioMutavel relogio = new RelogioMutavel(LocalDateTime.of(2026, 10, 12, 8, 0));
        HabitosDeUso h = new HabitosDeUso(new Memoria(), relogio);
        for (int i = 0; i < HabitosDeUso.AMOSTRAS_MINIMAS - 1; i++) {
            h.registrar(EnumSet.of(Grupo.AGENDA));
        }

        assertEquals("", h.resumo());
        assertEquals(HabitosDeUso.AMOSTRAS_MINIMAS - 1, h.totalDePedidos());
    }

    @Test
    void percebeHorarioEDiasUteis() {
        RelogioMutavel relogio = new RelogioMutavel(LocalDateTime.of(2026, 10, 12, 8, 0)); // segunda
        HabitosDeUso h = new HabitosDeUso(new Memoria(), relogio);
        for (int dia = 0; dia < 5; dia++) {
            h.registrar(EnumSet.of(Grupo.AGENDA));
            relogio.avancar(Duration.ofDays(1));
        }

        String resumo = h.resumo();

        assertTrue(resumo.contains("Agenda"), resumo);
        assertTrue(resumo.contains("5 pedidos"), resumo);
        assertTrue(resumo.contains("entre 7h e 10h"), resumo);
        assertTrue(resumo.contains("dias"), resumo);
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
