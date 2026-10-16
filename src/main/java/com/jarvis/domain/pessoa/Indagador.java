package com.jarvis.domain.pessoa;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Escolhe quais perguntas o Jarvis pode fazer agora sem encher o usuário: no máximo algumas por
 * vez, as mais importantes primeiro, e a mesma pergunta só volta depois do intervalo.
 */
public class Indagador {

    private final Clock clock;
    private final Duration intervalo;
    private final Map<String, Instant> ultimaVez = new HashMap<>();

    public Indagador(Clock clock, Duration intervalo) {
        this.clock = clock;
        this.intervalo = intervalo;
    }

    /** Devolve até {@code maximo} perguntas liberadas e marca todas como feitas agora. */
    public synchronized List<Pergunta> proximas(List<Pergunta> candidatas, int maximo) {
        Instant agora = Instant.now(clock);
        List<Pergunta> liberadas = new ArrayList<>();
        List<Pergunta> ordenadas = new ArrayList<>(candidatas);
        ordenadas.sort(Comparator.comparingInt(Pergunta::prioridade).thenComparing(Pergunta::chave));
        for (Pergunta pergunta : ordenadas) {
            if (liberadas.size() >= maximo) {
                break;
            }
            Instant anterior = ultimaVez.get(pergunta.chave());
            if (anterior != null && Duration.between(anterior, agora).compareTo(intervalo) < 0) {
                continue;
            }
            ultimaVez.put(pergunta.chave(), agora);
            liberadas.add(pergunta);
        }
        return liberadas;
    }
}
