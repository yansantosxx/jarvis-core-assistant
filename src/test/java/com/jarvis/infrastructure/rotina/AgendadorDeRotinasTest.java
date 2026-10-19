package com.jarvis.infrastructure.rotina;

import com.jarvis.application.service.Avaliador;
import com.jarvis.application.service.HistoricoDeAvaliacoes;
import com.jarvis.application.service.ResumoDoDia;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgendadorDeRotinasTest {

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    private static final Clock MANHA = Clock.fixed(Instant.parse("2026-10-19T10:45:00Z"), SP);

    /** Roda na hora, na mesma thread (o de verdade é o executor do Jarvis). */
    private static final ExecutorService NA_HORA = new AbstractExecutorService() {
        @Override
        public void execute(Runnable r) {
            r.run();
        }

        @Override
        public void shutdown() {
        }

        @Override
        public List<Runnable> shutdownNow() {
            return List.of();
        }

        @Override
        public boolean isShutdown() {
            return false;
        }

        @Override
        public boolean isTerminated() {
            return false;
        }

        @Override
        public boolean awaitTermination(long t, TimeUnit u) {
            return true;
        }
    };

    @Test
    void resumoSaiUmaVezSoPeloNotificador(@TempDir Path pasta) {
        List<String> avisos = new ArrayList<>();
        ResumoDoDia resumo = new ResumoDoDia(d -> List.of(), List::of, m -> List.of(), Optional::empty, t -> Optional.empty(), MANHA,
                LocalTime.of(7, 30), true, pasta.resolve("resumo.json"));
        AgendadorDeRotinas a = new AgendadorDeRotinas(resumo, null, avisos::add, NA_HORA, () -> Instant.now(MANHA), () -> true,
                Duration.ofDays(7), MANHA);

        a.resumoDaManha();
        a.resumoDaManha();

        assertEquals(1, avisos.size());
        assertTrue(avisos.get(0).startsWith("Bom dia!"));
    }

    @Test
    void testeSemanalSoRodaComOJarvisParadoHaVinteMinutosELigado(@TempDir Path pasta) {
        AtomicInteger perguntas = new AtomicInteger();
        Avaliador avaliador = new Avaliador((i, p) -> {
            perguntas.incrementAndGet();
            return "não sei";
        }, () -> "", () -> "ollama:teste", new HistoricoDeAvaliacoes(pasta.resolve("av.jsonl")), MANHA);
        Instant[] ultimaFala = {Instant.now(MANHA).minus(Duration.ofMinutes(5))};
        boolean[] ligado = {true};
        AgendadorDeRotinas a = new AgendadorDeRotinas(null, avaliador, aviso -> { }, NA_HORA, () -> ultimaFala[0], () -> ligado[0],
                Duration.ofDays(7), MANHA);

        assertFalse(a.conferirTeste(), "falou há 5 minutos");
        assertEquals(0, perguntas.get());

        ultimaFala[0] = Instant.now(MANHA).minus(Duration.ofMinutes(30));
        ligado[0] = false;
        assertFalse(a.conferirTeste(), "desligado (ou cérebro fora do Ollama)");

        ligado[0] = true;
        assertTrue(a.conferirTeste());
        assertTrue(perguntas.get() > 40, "rodou o teste inteiro: " + perguntas.get());
    }
}
