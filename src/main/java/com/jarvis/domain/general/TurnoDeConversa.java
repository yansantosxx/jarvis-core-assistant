package com.jarvis.domain.general;

import java.util.HashMap;
import java.util.Map;

/**
 * Conta quantas vezes cada ferramenta rodou na mensagem em andamento (a conversa roda numa thread
 * só). Serve para cortar o laço em que um modelo pequeno repete a mesma ferramenta sem parar.
 */
public final class TurnoDeConversa {

    public record Contagem(int daFerramenta, int total) {
    }

    private static final ThreadLocal<Map<String, Integer>> CHAMADAS = new ThreadLocal<>();

    private TurnoDeConversa() {
    }

    /** Zera a contagem; chamado ao começar cada mensagem do usuário. */
    public static void reiniciar() {
        CHAMADAS.set(new HashMap<>());
    }

    /** Fim da mensagem: sem turno em andamento nada é contado nem cortado. */
    public static void encerrar() {
        CHAMADAS.remove();
    }

    public static Contagem registrar(String ferramenta) {
        Map<String, Integer> chamadas = CHAMADAS.get();
        if (chamadas == null) {
            return new Contagem(0, 0);
        }
        int dela = chamadas.merge(ferramenta, 1, Integer::sum);
        return new Contagem(dela, chamadas.values().stream().mapToInt(Integer::intValue).sum());
    }
}
