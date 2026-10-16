package com.jarvis.domain.lembrete;

import java.util.function.Consumer;

/** De onde a interface recebe os avisos de lembrete. */
public interface FonteDeAvisos {

    /** Passa a receber os avisos (inclusive os que ficaram esperando antes da inscrição). */
    void ouvir(Consumer<String> ouvinte);
}
