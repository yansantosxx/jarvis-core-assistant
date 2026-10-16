package com.jarvis.domain.voice;

import java.util.Optional;

/** Guarda em disco qual voz o usuário escolheu, para valer na próxima vez que abrir o Jarvis. */
public interface PreferenciaDeVoz {

    Optional<String> ler();

    void gravar(String idDaVoz);
}
