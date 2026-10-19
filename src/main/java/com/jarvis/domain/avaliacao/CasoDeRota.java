package com.jarvis.domain.avaliacao;

import com.jarvis.domain.general.Grupo;

import java.util.Set;

/** Um pedido e os grupos de ferramentas que o roteador (sem modelo) deve escolher; vazio = só conversa. */
public record CasoDeRota(String mensagem, Set<Grupo> esperado) {

    /**
     * Acerta quem escolhe todos os grupos esperados e no máximo um a mais (o modelo escolhe entre dois sem se perder);
     * "só conversa" exige zero grupos.
     */
    public boolean aprova(Set<Grupo> escolhidos) {
        return esperado.isEmpty() ? escolhidos.isEmpty() : escolhidos.containsAll(esperado) && escolhidos.size() <= esperado.size() + 1;
    }
}
