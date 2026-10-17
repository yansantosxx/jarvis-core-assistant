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
    public record Voz(double f0, double zcr, int amostras, double[] timbre) {

        public Voz(double f0, double zcr, int amostras) {
            this(f0, zcr, amostras, null);
        }
    }

    /** Uma voz parecida: {@code distancia} até 1 = dentro da tolerância (menor = mais parecida). */
    public record Parecido(String nome, double distancia) {
    }

    /** Onde as vozes ficam guardadas. */
    public interface Repositorio {
        Map<String, Voz> carregar();

        void salvar(Map<String, Voz> vozes);
    }

    static final double TOLERANCIA_F0 = 0.10;
    static final double TOLERANCIA_ZCR = 0.035;
    static final double TOLERANCIA_TIMBRE = 0.60;   // frases curtas variam bastante, então a tolerância é larga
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
    public Optional<String> reconhecer(Caracteristicas c) {
        return parecido(c).map(Parecido::nome);
    }

    public synchronized Optional<Parecido> parecido(Caracteristicas c) {
        if (c.fracaoVozeada() < 0.3 || c.f0() <= 0) {
            return Optional.empty();
        }
        Parecido melhor = null;
        for (Map.Entry<String, Voz> e : vozes.entrySet()) {
            double df0 = Math.abs(c.f0() - e.getValue().f0()) / e.getValue().f0() / TOLERANCIA_F0;
            double dz = Math.abs(c.zcr() - e.getValue().zcr()) / TOLERANCIA_ZCR;
            double dt = Caracteristicas.distanciaDeTimbre(c.timbre(), e.getValue().timbre());
            double distancia = Math.max(df0, dz);
            if (dt >= 0) {
                distancia = Math.max(distancia, dt / TOLERANCIA_TIMBRE);
            }
            if (distancia <= 1 && (melhor == null || distancia < melhor.distancia())) {
                melhor = new Parecido(e.getKey(), distancia);
            }
        }
        return Optional.ofNullable(melhor);
    }

    /** Guarda (ou afina) a voz de uma pessoa e grava em disco. */
    public void memorizar(String nome, double f0, double zcr) {
        memorizar(nome, f0, zcr, null);
    }

    public synchronized void memorizar(String nome, double f0, double zcr, double[] timbre) {
        if (nome == null || nome.isBlank() || f0 <= 0) {
            return;
        }
        String chave = nome.strip();
        Voz atual = vozes.get(chave);
        if (atual == null) {
            if (vozes.size() >= MAXIMO_DE_PESSOAS) {
                return;
            }
            vozes.put(chave, new Voz(f0, zcr, 1, timbre == null ? null : timbre.clone()));
        } else {
            int n = Math.min(atual.amostras() + 1, PESO_MAXIMO);
            double[] t = atual.timbre();
            if (timbre != null) {
                if (t == null || t.length != timbre.length) {
                    t = timbre.clone();
                } else {
                    t = t.clone();
                    for (int i = 0; i < t.length; i++) {
                        t[i] += (timbre[i] - t[i]) / n;
                    }
                }
            }
            vozes.put(chave, new Voz(atual.f0() + (f0 - atual.f0()) / n, atual.zcr() + (zcr - atual.zcr()) / n, n, t));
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
