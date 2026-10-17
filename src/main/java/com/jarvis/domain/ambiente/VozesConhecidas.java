package com.jarvis.domain.ambiente;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * As vozes das pessoas que o usuário já apresentou ao Jarvis ("era a Natalia"): para cada nome,
 * o tom médio (f0) e o brilho (zcr). Ficam em disco, então o Jarvis reconhece a pessoa de novo
 * mesmo depois de fechar e abrir o aplicativo. São só dois números por pessoa, nunca áudio.
 */
public class VozesConhecidas {

    /** Estado persistível de uma pessoa. */
    public record Voz(double f0, double zcr, int amostras) {
    }

    /** Onde as vozes ficam guardadas. */
    public interface Repositorio {
        Map<String, Voz> carregar();

        void salvar(Map<String, Voz> vozes);
    }

    static final double TOLERANCIA_F0 = 0.10;
    static final double TOLERANCIA_ZCR = 0.035;
    private static final int PESO_MAXIMO = 60;
    private static final int MAXIMO_DE_PESSOAS = 30;

    private final Repositorio repositorio;
    private final Map<String, Voz> vozes = new LinkedHashMap<>();

    public VozesConhecidas(Repositorio repositorio) {
        this.repositorio = repositorio;
        Map<String, Voz> salvas = repositorio.carregar();
        if (salvas != null) {
            vozes.putAll(salvas);
        }
    }

    /** Quem tem a voz mais parecida com estas medidas, se alguém estiver dentro da tolerância. */
    public synchronized Optional<String> reconhecer(Caracteristicas c) {
        if (c.fracaoVozeada() < 0.3 || c.f0() <= 0) {
            return Optional.empty();
        }
        String melhor = null;
        double menor = Double.MAX_VALUE;
        for (Map.Entry<String, Voz> e : vozes.entrySet()) {
            double df0 = Math.abs(c.f0() - e.getValue().f0()) / e.getValue().f0();
            double dz = Math.abs(c.zcr() - e.getValue().zcr());
            if (df0 <= TOLERANCIA_F0 && dz <= TOLERANCIA_ZCR && df0 + dz < menor) {
                menor = df0 + dz;
                melhor = e.getKey();
            }
        }
        return Optional.ofNullable(melhor);
    }

    /** Guarda (ou afina) a voz de uma pessoa e grava em disco. */
    public synchronized void memorizar(String nome, double f0, double zcr) {
        if (nome == null || nome.isBlank() || f0 <= 0) {
            return;
        }
        String chave = nome.strip();
        Voz atual = vozes.get(chave);
        if (atual == null) {
            if (vozes.size() >= MAXIMO_DE_PESSOAS) {
                return;
            }
            vozes.put(chave, new Voz(f0, zcr, 1));
        } else {
            int n = Math.min(atual.amostras() + 1, PESO_MAXIMO);
            vozes.put(chave, new Voz(atual.f0() + (f0 - atual.f0()) / n, atual.zcr() + (zcr - atual.zcr()) / n, n));
        }
        repositorio.salvar(new LinkedHashMap<>(vozes));
    }

    public synchronized int quantas() {
        return vozes.size();
    }

    public synchronized boolean conhece(String nome) {
        return nome != null && vozes.containsKey(nome.strip());
    }
}
