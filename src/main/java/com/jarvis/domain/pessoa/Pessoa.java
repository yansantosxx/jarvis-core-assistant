package com.jarvis.domain.pessoa;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Uma pessoa do universo do usuário (ou o próprio usuário, a PROTAGONISTA). Cada pessoa tem o
 * seu "universo": o que vive e o que a move, independentemente do usuário.
 *
 * @param universo  o que essa pessoa vive e quer, em uma ou duas frases
 * @param tracos    como ela é (curtos)
 * @param costumes  hábitos aprendidos, especialmente os que aparecem na relação com o usuário
 */
public record Pessoa(String id, String nome, Relacao relacao, Papel papel, Arquetipo arquetipo, String universo,
                     List<String> tracos, List<String> costumes, List<Interacao> interacoes,
                     Instant criadaEm) {

    public Pessoa {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(nome, "nome");
        Objects.requireNonNull(relacao, "relacao");
        Objects.requireNonNull(papel, "papel");
        Objects.requireNonNull(arquetipo, "arquetipo");
        Objects.requireNonNull(criadaEm, "criadaEm");
        if (id.isBlank() || nome.isBlank()) {
            throw new IllegalArgumentException("Pessoa precisa de id e nome.");
        }
        universo = universo == null ? "" : universo;
        tracos = List.copyOf(tracos == null ? List.of() : tracos);
        costumes = List.copyOf(costumes == null ? List.of() : costumes);
        interacoes = List.copyOf(interacoes == null ? List.of() : interacoes);
    }

    public boolean protagonista() {
        return relacao == Relacao.PROTAGONISTA;
    }

    public Pessoa comRelacao(Relacao nova) {
        return new Pessoa(id, nome, nova, papel, arquetipo, universo, tracos, costumes, interacoes, criadaEm);
    }

    public Pessoa comPapel(Papel novo) {
        return new Pessoa(id, nome, relacao, novo, arquetipo, universo, tracos, costumes, interacoes, criadaEm);
    }

    public Pessoa comArquetipo(Arquetipo novo) {
        return new Pessoa(id, nome, relacao, papel, novo, universo, tracos, costumes, interacoes, criadaEm);
    }

    public Pessoa comUniverso(String novo) {
        return new Pessoa(id, nome, relacao, papel, arquetipo, novo, tracos, costumes, interacoes, criadaEm);
    }

    public Pessoa comTraco(String traco, int maximo) {
        return new Pessoa(id, nome, relacao, papel, arquetipo, universo, acrescentar(tracos, traco, maximo), costumes, interacoes, criadaEm);
    }

    public Pessoa comCostume(String costume, int maximo) {
        return new Pessoa(id, nome, relacao, papel, arquetipo, universo, tracos, acrescentar(costumes, costume, maximo), interacoes, criadaEm);
    }

    public Pessoa comInteracao(Interacao interacao, int maximo) {
        List<Interacao> novas = new ArrayList<>(interacoes);
        novas.add(interacao);
        while (novas.size() > maximo) {
            novas.remove(0);
        }
        return new Pessoa(id, nome, relacao, papel, arquetipo, universo, tracos, costumes, novas, criadaEm);
    }

    private static List<String> acrescentar(List<String> lista, String item, int maximo) {
        List<String> nova = new ArrayList<>(lista);
        nova.add(item);
        while (nova.size() > maximo) {
            nova.remove(0);
        }
        return nova;
    }
}
