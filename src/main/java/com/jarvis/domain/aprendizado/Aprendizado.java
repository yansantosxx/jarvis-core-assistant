package com.jarvis.domain.aprendizado;

/** Quem quiser avisar que algo foi aprendido chama {@link #ocorreu(Evento)}; {@link #NENHUM} não faz nada. */
@FunctionalInterface
public interface Aprendizado {

    Aprendizado NENHUM = evento -> {
    };

    void ocorreu(Evento evento);
}
