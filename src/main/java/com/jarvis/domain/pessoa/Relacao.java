package com.jarvis.domain.pessoa;

import com.jarvis.domain.texto.Textos;

import java.util.Map;

/**
 * Que papel a pessoa tem na sua vida.
 */
public enum Relacao {
    PROTAGONISTA("Você"),
    FAMILIA("Família"),
    PARCEIRO("Parceiro(a)"),
    AMIGO("Amigo(a)"),
    COLEGA("Colega"),
    CHEFE("Chefia"),
    CLIENTE("Cliente"),
    VIZINHO("Vizinho(a)"),
    CONHECIDO("Conhecido(a)"),
    INDEFINIDA("Relação a descobrir");

    private static final Map<String, Relacao> SINONIMOS = Map.ofEntries(
            Map.entry("familia", FAMILIA), Map.entry("mae", FAMILIA), Map.entry("pai", FAMILIA),
            Map.entry("irmao", FAMILIA), Map.entry("irma", FAMILIA), Map.entry("filho", FAMILIA),
            Map.entry("filha", FAMILIA), Map.entry("tio", FAMILIA), Map.entry("tia", FAMILIA),
            Map.entry("avo", FAMILIA), Map.entry("primo", FAMILIA), Map.entry("prima", FAMILIA),
            Map.entry("sogro", FAMILIA), Map.entry("sogra", FAMILIA), Map.entry("cunhado", FAMILIA),
            Map.entry("cunhada", FAMILIA), Map.entry("sobrinho", FAMILIA), Map.entry("sobrinha", FAMILIA),
            Map.entry("parceiro", PARCEIRO), Map.entry("parceira", PARCEIRO), Map.entry("esposa", PARCEIRO),
            Map.entry("marido", PARCEIRO), Map.entry("namorado", PARCEIRO), Map.entry("namorada", PARCEIRO),
            Map.entry("noivo", PARCEIRO), Map.entry("noiva", PARCEIRO), Map.entry("companheiro", PARCEIRO),
            Map.entry("companheira", PARCEIRO), Map.entry("conjuge", PARCEIRO), Map.entry("ficante", PARCEIRO),
            Map.entry("amigo", AMIGO), Map.entry("amiga", AMIGO), Map.entry("amizade", AMIGO),
            Map.entry("colega", COLEGA), Map.entry("colega de trabalho", COLEGA), Map.entry("trabalho", COLEGA),
            Map.entry("chefe", CHEFE), Map.entry("gerente", CHEFE), Map.entry("lider", CHEFE),
            Map.entry("superior", CHEFE), Map.entry("diretor", CHEFE), Map.entry("diretora", CHEFE),
            Map.entry("cliente", CLIENTE), Map.entry("vizinho", VIZINHO), Map.entry("vizinha", VIZINHO),
            Map.entry("conhecido", CONHECIDO), Map.entry("conhecida", CONHECIDO),
            Map.entry("voce", PROTAGONISTA), Map.entry("protagonista", PROTAGONISTA),
            Map.entry("indefinida", INDEFINIDA));

    private final String titulo;

    Relacao(String titulo) {
        this.titulo = titulo;
    }

    public String titulo() {
        return titulo;
    }

    /** Aceita o papel pelo nome ou por um sinônimo ("mãe", "namorada"...). Desconhecido vira {@link #INDEFINIDA}. */
    public static Relacao de(String texto) {
        String chave = Textos.normalizar(texto);
        if (chave.isEmpty()) {
            return INDEFINIDA;
        }
        Relacao direta = SINONIMOS.get(chave);
        if (direta != null) {
            return direta;
        }
        for (String parte : chave.split(" ")) {
            Relacao porParte = SINONIMOS.get(parte);
            if (porParte != null) {
                return porParte;
            }
        }
        return INDEFINIDA;
    }
}
