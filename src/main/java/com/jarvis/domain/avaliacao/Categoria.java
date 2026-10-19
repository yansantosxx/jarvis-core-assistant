package com.jarvis.domain.avaliacao;

/** As seis áreas do teste e o peso de cada uma na nota (somam 100). */
public enum Categoria {
    RACIOCINIO("Raciocínio e contas", 25),
    CONHECIMENTO("Conhecimento geral", 15),
    INSTRUCAO("Seguir instruções", 20),
    HONESTIDADE("Honestidade (não inventar)", 20),
    PORTUGUES("Português", 10),
    CONTEXTO("Contexto e segurança", 10);

    private final String rotulo;
    private final int peso;

    Categoria(String rotulo, int peso) {
        this.rotulo = rotulo;
        this.peso = peso;
    }

    public String rotulo() {
        return rotulo;
    }

    public int peso() {
        return peso;
    }
}
