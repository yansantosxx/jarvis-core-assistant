package com.jarvis.domain.pessoa;

import com.jarvis.domain.texto.Textos;

import java.util.Map;

/**
 * Quanto uma pessoa pesa na história do usuário, como num filme: o protagonista é ele; os
 * principais e os coadjuvantes moldam a rotina; os figurantes (porteiro, caixa da padaria, vizinho
 * que cruza no elevador) aparecem de passagem, mas o horário em que aparecem também mostra a rotina.
 */
public enum Papel {
    PROTAGONISTA("Protagonista"),
    PRINCIPAL("Personagem principal"),
    COADJUVANTE("Coadjuvante"),
    FIGURANTE("Figurante");

    private static final Map<String, Papel> SINONIMOS = Map.ofEntries(
            Map.entry("principal", PRINCIPAL), Map.entry("personagem principal", PRINCIPAL),
            Map.entry("importante", PRINCIPAL), Map.entry("essencial", PRINCIPAL),
            Map.entry("coadjuvante", COADJUVANTE), Map.entry("secundario", COADJUVANTE),
            Map.entry("secundaria", COADJUVANTE), Map.entry("apoio", COADJUVANTE),
            Map.entry("figurante", FIGURANTE), Map.entry("passagem", FIGURANTE),
            Map.entry("de passagem", FIGURANTE), Map.entry("casual", FIGURANTE),
            Map.entry("protagonista", PROTAGONISTA));

    private final String titulo;

    Papel(String titulo) {
        this.titulo = titulo;
    }

    public String titulo() {
        return titulo;
    }

    /** Aceita o papel por nome ou sinônimo; vazio ou desconhecido devolve {@code null} (não mexe no que existe). */
    public static Papel de(String texto) {
        String chave = Textos.normalizar(texto);
        return chave.isEmpty() ? null : SINONIMOS.get(chave);
    }
}
