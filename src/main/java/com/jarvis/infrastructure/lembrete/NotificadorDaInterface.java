package com.jarvis.infrastructure.lembrete;

import com.jarvis.domain.lembrete.FonteDeAvisos;
import com.jarvis.domain.lembrete.Notificador;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Entrega os avisos a quem estiver ouvindo (a janela do Jarvis). Se ainda não há ninguém ouvindo
 * (o aviso saiu antes de a janela abrir), guarda os últimos e entrega quando alguém se inscrever.
 */
public class NotificadorDaInterface implements Notificador, FonteDeAvisos {

    private static final Logger log = LoggerFactory.getLogger(NotificadorDaInterface.class);
    private static final int MAXIMO_PENDENTE = 20;

    private final List<Consumer<String>> ouvintes = new CopyOnWriteArrayList<>();
    private final Deque<String> pendentes = new ArrayDeque<>();

    @Override
    public synchronized void avisar(String texto) {
        log.info("Aviso entregue ({} caracteres)", texto == null ? 0 : texto.length());
        if (ouvintes.isEmpty()) {
            if (pendentes.size() >= MAXIMO_PENDENTE) {
                pendentes.removeFirst();
            }
            pendentes.addLast(texto);
            return;
        }
        entregar(texto);
    }

    @Override
    public synchronized void ouvir(Consumer<String> ouvinte) {
        ouvintes.add(ouvinte);
        while (!pendentes.isEmpty()) {
            entregar(pendentes.removeFirst());
        }
    }

    private void entregar(String texto) {
        for (Consumer<String> ouvinte : ouvintes) {
            try {
                ouvinte.accept(texto);
            } catch (RuntimeException e) {
                log.warn("Um ouvinte de avisos falhou: {}", e.getMessage());
            }
        }
    }
}
