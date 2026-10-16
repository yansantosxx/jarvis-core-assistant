package com.jarvis.infrastructure.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.jarvis.domain.financa.FinancaService;
import com.jarvis.domain.lembrete.RelogioMutavel;
import com.jarvis.domain.privacidade.PoliticaDePrivacidade;
import com.jarvis.infrastructure.persistence.json.JsonFinancaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TenenteFinancasToolsTest {

    private static TenenteFinancasTools ferramentas(Path pasta, boolean cerebroLocal) {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule()).disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        FinancaService servico = new FinancaService(new JsonFinancaRepository(mapper, pasta.resolve("f.json")),
                new RelogioMutavel(LocalDateTime.of(2026, 10, 16, 10, 0)));
        PoliticaDePrivacidade politica = () -> cerebroLocal;
        return new TenenteFinancasTools(servico, politica);
    }

    @Test
    void registraResumeELimita(@TempDir Path pasta) {
        TenenteFinancasTools t = ferramentas(pasta, true);

        assertTrue(t.definirLimiteDaCategoria("mercado", "100").contains("Limite definido"));
        assertTrue(t.registrarReceita("1500", "salário", "").contains("Receita registrada"));
        String gasto = t.registrarGasto("85,50", "mercado", "feira", "ontem");
        String resumo = t.resumoDoMes("");
        String lista = t.listarLancamentos("2026-10");

        assertTrue(gasto.contains("R$ 85,50") && gasto.contains("2026-10-15"), gasto);
        assertTrue(gasto.contains("85"), gasto);
        assertTrue(resumo.contains("saldo R$ 1.414,50"), resumo);
        assertTrue(lista.contains("FIN-0001") && lista.contains("FIN-0002"), lista);
        assertTrue(t.removerLancamento("FIN-0002").startsWith("Removido"));
    }

    @Test
    void consultasFicamBloqueadasComCerebroNaNuvemMasRegistrarContinua(@TempDir Path pasta) {
        TenenteFinancasTools t = ferramentas(pasta, false);

        assertTrue(t.registrarGasto("10", "lazer", "", "").contains("registrado"));
        assertTrue(t.resumoDoMes("").contains("nuvem"));
        assertTrue(t.listarLancamentos("").contains("nuvem"));
        assertFalse(t.resumoDoMes("").contains("R$"));
    }

    @Test
    void entradasRuinsViramMensagensClaras(@TempDir Path pasta) {
        TenenteFinancasTools t = ferramentas(pasta, true);

        assertTrue(t.registrarGasto("muito", "x", "", "").toLowerCase().contains("valor"));
        assertTrue(t.registrarGasto("10", "x", "", "semana passada").contains("AAAA-MM-DD"));
        assertTrue(t.resumoDoMes("outubro").contains("AAAA-MM"));
        assertTrue(t.removerLancamento("FIN-9999").contains("Não encontrei"));
    }
}
