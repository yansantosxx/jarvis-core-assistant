package com.jarvis.domain.ambiente;

/**
 * Medidas simples de uma fala: tom fundamental (f0, em Hz), "brilho" (taxa de cruzamentos de
 * zero), volume e a fração dos quadros com voz de verdade. Não dá para reconstruir a voz a
 * partir disso; servem só para distinguir você de outra pessoa.
 */
public record Caracteristicas(double f0, double zcr, double rms, double fracaoVozeada) {
}
