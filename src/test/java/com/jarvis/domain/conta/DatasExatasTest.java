package com.jarvis.domain.conta;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.Period;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DatasExatasTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 10, 19);   // segunda-feira

    @Test
    void entendeOsJeitosComunsDeEscreverData() {
        LocalDate natal = LocalDate.of(2026, 12, 25);
        assertEquals(natal, DatasExatas.ler("25/12", HOJE));
        assertEquals(natal, DatasExatas.ler("25/12/2026", HOJE));
        assertEquals(natal, DatasExatas.ler("25/12/26", HOJE));
        assertEquals(natal, DatasExatas.ler("2026-12-25", HOJE));
        assertEquals(natal, DatasExatas.ler("25 de dezembro", HOJE));
        assertEquals(natal, DatasExatas.ler("25 de Dezembro de 2026", HOJE));
        assertEquals(natal, DatasExatas.ler("Natal", HOJE));
        assertEquals(LocalDate.of(2026, 3, 10), DatasExatas.ler("10 de março de 2026", HOJE));
        assertEquals(HOJE, DatasExatas.ler("hoje", HOJE));
        assertEquals(HOJE.plusDays(1), DatasExatas.ler("amanhã", HOJE));
        assertEquals(HOJE.minusDays(1), DatasExatas.ler("ontem", HOJE));
    }

    @Test
    void semAnoValeAProximaVez() {
        assertEquals(LocalDate.of(2027, 1, 1), DatasExatas.ler("01/01", HOJE));
        assertEquals(HOJE, DatasExatas.ler("19/10", HOJE), "hoje conta como a próxima vez");
        assertEquals(LocalDate.of(2027, 10, 18), DatasExatas.ler("18/10", HOJE));
        assertEquals(LocalDate.of(2028, 2, 29), DatasExatas.ler("29/02", HOJE), "pula para o próximo ano bissexto");
    }

    @Test
    void dataQueNaoExisteViraExplicacao() {
        assertThrows(IllegalArgumentException.class, () -> DatasExatas.ler("31/02/2026", HOJE));
        assertThrows(IllegalArgumentException.class, () -> DatasExatas.ler("32/01", HOJE));
        assertThrows(IllegalArgumentException.class, () -> DatasExatas.ler("semana que vem talvez", HOJE));
    }

    @Test
    void diasEDiasUteisEntreDuasDatas() {
        DatasExatas.Intervalo i = DatasExatas.entre(HOJE, LocalDate.of(2026, 12, 25));
        assertEquals(67, i.dias());
        assertEquals(49, i.diasUteis());
        assertEquals(Period.of(0, 2, 6), i.periodo());

        DatasExatas.Intervalo invertido = DatasExatas.entre(LocalDate.of(2026, 12, 25), HOJE);
        assertEquals(67, invertido.dias());
    }

    @Test
    void diaDaSemanaEmPortugues() {
        assertEquals("sexta-feira", DatasExatas.diaDaSemana(LocalDate.of(2026, 12, 25)));
        assertEquals("03/12/2026 (quinta-feira)", DatasExatas.descrever(HOJE.plusDays(45)));
    }

    @Test
    void periodoPorExtenso() {
        assertEquals("1 ano, 2 meses e 3 dias", DatasExatas.descrever(Period.of(1, 2, 3)));
        assertEquals("1 dia", DatasExatas.descrever(Period.ofDays(1)));
        assertEquals("2 meses e 6 dias", DatasExatas.descrever(Period.of(0, 2, 6)));
        assertEquals("0 dias", DatasExatas.descrever(Period.ZERO));
    }
}
