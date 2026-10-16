package com.jarvis.infrastructure.backup;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.Executor;

/**
 * Quando o backup roda sozinho: no horário do cron, ao abrir o Jarvis se o último estiver velho
 * (o computador pode ter ficado desligado no horário) e ao fechar. Nunca derruba o Jarvis.
 */
public class AgendadorDeBackup {

    private static final Logger log = LoggerFactory.getLogger(AgendadorDeBackup.class);

    private final ServicoDeBackup servico;
    private final boolean aoFechar;
    private final Duration idadeMaxima;
    private final Executor executor;
    private final boolean ativo;

    public AgendadorDeBackup(ServicoDeBackup servico, boolean aoFechar, Duration idadeMaxima, Executor executor, boolean ativo) {
        this.ativo = ativo;
        this.servico = servico;
        this.aoFechar = aoFechar;
        this.idadeMaxima = idadeMaxima;
        this.executor = executor;
    }

    /** No horário do cron ({@code jarvis.backup.cron}). */
    @Scheduled(cron = "${jarvis.backup.cron:0 0 21 * * *}")
    public void noHorario() {
        if (ativo) {
            tentar("agendado");
        }
    }

    /** Ao abrir: se o último backup é velho e há mudanças, faz um em segundo plano. */
    public void aoAbrir() {
        if (!ativo) {
            return;
        }
        executor.execute(() -> {
            if (servico.precisaDeBackup(idadeMaxima)) {
                tentar("ao abrir");
            }
        });
    }

    @PreDestroy
    public void aoEncerrar() {
        if (aoFechar) {
            tentar("ao fechar");
        }
    }

    private void tentar(String motivo) {
        try {
            ServicoDeBackup.Resultado r = servico.executar(false);
            if (r.semMudancas()) {
                log.debug("Backup {}: nada mudou desde o último.", motivo);
            }
        } catch (IOException | RuntimeException e) {
            log.warn("Backup {} falhou: {}", motivo, e.getMessage());
        }
    }
}
