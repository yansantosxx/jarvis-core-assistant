package com.jarvis.infrastructure.rotina;

import com.jarvis.application.service.Avaliador;
import com.jarvis.application.service.ResumoDoDia;
import com.jarvis.domain.lembrete.Notificador;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * As rotinas que o Jarvis faz sozinho: o resumo do dia de manhã e o teste de inteligência semanal. O trabalho pesado
 * (web, modelo) roda no executor do Jarvis, nunca na thread do agendador (que também confere os lembretes).
 */
public class AgendadorDeRotinas {

    private static final Logger log = LoggerFactory.getLogger(AgendadorDeRotinas.class);
    /** O teste só roda com o Jarvis parado há pelo menos este tempo, para não disputar a placa de vídeo com você. */
    static final Duration PARADO_PARA_O_TESTE = Duration.ofMinutes(20);

    private final ResumoDoDia resumo;
    private final Avaliador avaliador;
    private final Notificador notificador;
    private final ExecutorService executor;
    private final Supplier<Instant> ultimaAtividade;
    private final BooleanSupplier testeSemanalLigado;
    private final Duration intervaloDoTeste;
    private final Clock relogio;
    private final AtomicBoolean testando = new AtomicBoolean();

    public AgendadorDeRotinas(ResumoDoDia resumo, Avaliador avaliador, Notificador notificador, ExecutorService executor,
                              Supplier<Instant> ultimaAtividade, BooleanSupplier testeSemanalLigado, Duration intervaloDoTeste, Clock relogio) {
        this.resumo = resumo;
        this.avaliador = avaliador;
        this.notificador = notificador;
        this.executor = executor;
        this.ultimaAtividade = ultimaAtividade;
        this.testeSemanalLigado = testeSemanalLigado;
        this.intervaloDoTeste = intervaloDoTeste;
        this.relogio = relogio;
    }

    @Scheduled(initialDelay = 20_000, fixedDelay = 60_000)
    public void resumoDaManha() {
        if (resumo == null || !resumo.deveFalarAgora()) {
            return;
        }
        resumo.marcarEntregue();
        executor.execute(() -> {
            try {
                notificador.avisar(resumo.montar());
            } catch (RuntimeException e) {
                log.warn("O resumo do dia falhou: {}", e.getMessage());
            }
        });
    }

    @Scheduled(initialDelay = 15 * 60_000, fixedDelay = 15 * 60_000)
    public void testeSemanal() {
        conferirTeste();
    }

    /** Devolve se disparou o teste agora (para os testes). */
    boolean conferirTeste() {
        if (avaliador == null || !testeSemanalLigado.getAsBoolean()) {
            return false;
        }
        if (Duration.between(ultimaAtividade.get(), Instant.now(relogio)).compareTo(PARADO_PARA_O_TESTE) < 0) {
            return false;
        }
        if (!testando.compareAndSet(false, true)) {
            return false;
        }
        executor.execute(() -> {
            try {
                avaliador.rodarSeVenceu(intervaloDoTeste).ifPresent(notificador::avisar);
            } catch (RuntimeException e) {
                log.warn("O teste semanal falhou: {}", e.getMessage());
            } finally {
                testando.set(false);
            }
        });
        return true;
    }
}
