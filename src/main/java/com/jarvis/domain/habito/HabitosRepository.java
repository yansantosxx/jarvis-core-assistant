package com.jarvis.domain.habito;

import java.util.Map;

public interface HabitosRepository {

    /** Para cada assunto, 168 contadores (dia da semana × hora). */
    Map<String, int[]> carregar();

    void salvar(Map<String, int[]> contadores);
}
