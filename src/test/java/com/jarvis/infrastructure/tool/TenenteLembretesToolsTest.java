package com.jarvis.infrastructure.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.jarvis.domain.general.Grupo;
import com.jarvis.domain.habito.HabitosDeUso;
import com.jarvis.domain.lembrete.LembreteService;
import com.jarvis.domain.lembrete.RelogioMutavel;
import com.jarvis.infrastructure.persistence.json.JsonHabitosRepository;
import com.jarvis.infrastructure.persistence.json.JsonLembreteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertTrue;

class TenenteLembretesToolsTest {

    private static TenenteLembretesTools ferramentas(Path pasta) {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule()).disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        RelogioMutavel relogio = new RelogioMutavel(LocalDateTime.of(2026, 10, 16, 10, 0));
        return new TenenteLembretesTools(
                new LembreteService(new JsonLembreteRepository(mapper, pasta.resolve("l.json")), relogio),
                new HabitosDeUso(new JsonHabitosRepository(mapper, pasta.resolve("h.json")), relogio));
    }

    @Test
    void criaListaAdiaECancela(@TempDir Path pasta) {
        TenenteLembretesTools t = ferramentas(pasta);

        String criado = t.criarLembrete("Tomar remédio", "hoje", "15:30", "diaria");
        String em = t.criarLembreteEm("Tirar o bolo do forno", 20);
        String lista = t.listarLembretes();
        String adiado = t.adiarLembrete("LEM-002", 45);
        String cancelado = t.cancelarLembrete("LEM-001");

        assertTrue(criado.contains("LEM-001") && criado.contains("16/10/2026 15:30") && criado.contains("todo dia"), criado);
        assertTrue(em.contains("10:20"), em);
        assertTrue(lista.indexOf("LEM-002") < lista.indexOf("LEM-001"), lista); // em ordem de horário
        assertTrue(adiado.contains("10:45"), adiado);
        assertTrue(cancelado.contains("cancelado"), cancelado);
    }

    @Test
    void amanhaEDataExplicitaFuncionam(@TempDir Path pasta) {
        TenenteLembretesTools t = ferramentas(pasta);

        assertTrue(t.criarLembrete("A", "amanha", "08:00", "").contains("17/10/2026 08:00"));
        assertTrue(t.criarLembrete("B", "2026-12-24", "20:00", "nenhuma").contains("24/12/2026 20:00"));
    }

    @Test
    void errosViramTextoParaOGeneralExplicar(@TempDir Path pasta) {
        TenenteLembretesTools t = ferramentas(pasta);

        assertTrue(t.criarLembrete("A", "semana que vem", "08:00", "").contains("AAAA-MM-DD"));
        assertTrue(t.criarLembrete("A", "hoje", "8 da manhã", "").contains("HH:mm"));
        assertTrue(t.criarLembrete("A", "hoje", "09:00", "").toLowerCase().contains("passou"));
        assertTrue(t.criarLembreteEm("A", 0).contains("1 a 1440"));
        assertTrue(t.cancelarLembrete("LEM-999").contains("Não encontrei"));
        assertTrue(t.listarLembretes().contains("Não há lembretes"));
    }

    @Test
    void habitosExplicamQuandoFaltamDados(@TempDir Path pasta) {
        TenenteLembretesTools t = ferramentas(pasta);

        assertTrue(t.consultarHabitos().contains("Ainda não tenho"), t.consultarHabitos());
    }
}
