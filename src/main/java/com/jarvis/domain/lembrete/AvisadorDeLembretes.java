package com.jarvis.domain.lembrete;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.format.DateTimeFormatter;

/** Verifica os lembretes vencidos e avisa o usuário. Chamado de tempos em tempos por um agendador. */
public class AvisadorDeLembretes {

    private static final Logger log = LoggerFactory.getLogger(AvisadorDeLembretes.class);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DIA_E_HORA = DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm");

    private final LembreteService lembretes;
    private final Notificador notificador;

    public AvisadorDeLembretes(LembreteService lembretes, Notificador notificador) {
        this.lembretes = lembretes;
        this.notificador = notificador;
    }

    public void verificar() {
        try {
            for (LembreteService.Disparo d : lembretes.vencidos()) {
                Lembrete l = d.lembrete();
                String texto = d.atrasado()
                        ? "Lembrete atrasado (era " + DIA_E_HORA.format(l.quando()) + "): " + l.texto()
                        : "Lembrete das " + HORA.format(l.quando()) + ": " + l.texto();
                notificador.avisar(texto);
            }
        } catch (RuntimeException e) {
            log.warn("Não consegui verificar os lembretes: {}", e.getMessage());
        }
    }
}
