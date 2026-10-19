package com.jarvis.domain.avaliacao;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * O resultado de uma rodada do teste.
 *
 * @param nota        0 a 100: média das áreas, ponderada pelos pesos de {@link Categoria}
 * @param porCategoria acertos por área (0 a 8)
 * @param intervaloBaixo/intervaloAlto intervalo de confiança de 95% (Wilson) do acerto simples, em pontos de 0 a 100
 */
public record Resultado(Instant quando, String modelo, int versao, double nota, Map<Categoria, Integer> porCategoria,
                        int acertos, int total, double intervaloBaixo, double intervaloAlto,
                        int rotasAcertadas, int rotasTotal, boolean interrompido, List<Falha> falhas) {

    /** Uma questão errada, com o que o modelo respondeu. */
    public record Falha(String id, String pergunta, String resposta) {
    }
}
