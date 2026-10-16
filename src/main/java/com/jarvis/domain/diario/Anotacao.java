package com.jarvis.domain.diario;

import java.time.Instant;
import java.util.List;

/**
 * Uma linha do diário: quando, de onde veio ("voce" = conversa com o Jarvis, "ambiente" = captada
 * pelo microfone), quem estava na conversa e as palavras-chave. Nunca guarda frases nem áudio.
 */
public record Anotacao(Instant quando, String origem, List<String> pessoas, List<String> palavras) {

    public Anotacao {
        pessoas = pessoas == null ? List.of() : List.copyOf(pessoas);
        palavras = palavras == null ? List.of() : List.copyOf(palavras);
    }
}
