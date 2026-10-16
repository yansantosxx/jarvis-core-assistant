package com.jarvis.domain.voice;

/**
 * Abaixa o volume dos OUTROS programas do computador (música, vídeo) enquanto o Jarvis ouve ou
 * responde, e devolve ao normal depois. As duas operações são idempotentes e nunca lançam exceção:
 * se não der para atenuar, a conversa segue normalmente.
 */
public interface AtenuadorDeVolume {

    void abaixar();

    void restaurar();
}
