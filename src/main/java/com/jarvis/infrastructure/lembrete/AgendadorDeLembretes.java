package com.jarvis.infrastructure.lembrete;

import com.jarvis.domain.lembrete.AvisadorDeLembretes;
import org.springframework.scheduling.annotation.Scheduled;

/** Confere os lembretes a cada 30 segundos (e logo ao abrir, para avisar os que ficaram atrasados). */
public class AgendadorDeLembretes {

    private final AvisadorDeLembretes avisador;

    public AgendadorDeLembretes(AvisadorDeLembretes avisador) {
        this.avisador = avisador;
    }

    @Scheduled(initialDelay = 5000, fixedDelay = 30000)
    public void conferir() {
        avisador.verificar();
    }
}
