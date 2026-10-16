package com.jarvis.domain.financa;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.lembrete.RelogioMutavel;
import com.jarvis.infrastructure.persistence.json.JsonFinancaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FinancaServiceTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 10, 16);

    private static FinancaService servico(Path pasta) {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule()).disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return new FinancaService(new JsonFinancaRepository(mapper, pasta.resolve("financas.json")),
                new RelogioMutavel(LocalDateTime.of(2026, 10, 16, 12, 0)));
    }

    @Test
    void registraPersisteERemove(@TempDir Path pasta) {
        FinancaService s = servico(pasta);

        FinancaService.Registro r = s.registrar(Lancamento.Tipo.GASTO, "35,90", "mercado", "pão e leite", HOJE);
        String id = r.lancamento().id();

        assertEquals("FIN-0001", id);
        assertEquals(1, servico(pasta).lancamentosDo(YearMonth.of(2026, 10)).size()); // leu do arquivo
        assertEquals(id, s.remover(id.toLowerCase()).id());
        assertThrows(RegraDeNegocioException.class, () -> s.remover(id));
    }

    @Test
    void recusaValorInvalidoDataFuturaESegredo(@TempDir Path pasta) {
        FinancaService s = servico(pasta);

        assertThrows(RegraDeNegocioException.class, () -> s.registrar(Lancamento.Tipo.GASTO, "abc", "x", "", HOJE));
        assertThrows(RegraDeNegocioException.class, () -> s.registrar(Lancamento.Tipo.GASTO, "10", "x", "", HOJE.plusDays(10)));
        assertThrows(RegraDeNegocioException.class, () -> s.registrar(Lancamento.Tipo.GASTO, "10", "x", "cartão 4111 1111 1111 1111", HOJE));
    }

    @Test
    void avisaPertoDoLimiteEQuandoPassa(@TempDir Path pasta) {
        FinancaService s = servico(pasta);
        s.definirLimite("mercado", "100");

        String a = s.registrar(Lancamento.Tipo.GASTO, "50", "mercado", "", HOJE).aviso();
        String b = s.registrar(Lancamento.Tipo.GASTO, "35", "mercado", "", HOJE).aviso();
        String c = s.registrar(Lancamento.Tipo.GASTO, "30", "mercado", "", HOJE).aviso();

        assertEquals("", a);
        assertTrue(b.contains("85"), b);
        assertTrue(c.contains("acima do limite"), c);
    }

    @Test
    void resumoSomaAgrupaEComparaComOMesAnterior(@TempDir Path pasta) {
        FinancaService s = servico(pasta);
        s.registrar(Lancamento.Tipo.RECEITA, "2000", "", "salário", HOJE);
        s.registrar(Lancamento.Tipo.GASTO, "300", "mercado", "", HOJE);
        s.registrar(Lancamento.Tipo.GASTO, "100", "transporte", "", HOJE);
        s.registrar(Lancamento.Tipo.GASTO, "250", "mercado", "", LocalDate.of(2026, 9, 20));

        String resumo = s.resumo(YearMonth.of(2026, 10));

        assertTrue(resumo.contains("gastos R$ 400,00"), resumo);
        assertTrue(resumo.contains("receitas R$ 2.000,00"), resumo);
        assertTrue(resumo.contains("saldo R$ 1.600,00"), resumo);
        assertTrue(resumo.contains("Mercado R$ 300,00") || resumo.contains("mercado R$ 300,00"), resumo);
        assertTrue(resumo.contains("R$ 150,00 a mais"), resumo);
        assertEquals("Não há lançamentos em janeiro de 2020.", s.resumo(YearMonth.of(2020, 1)));
    }
}
