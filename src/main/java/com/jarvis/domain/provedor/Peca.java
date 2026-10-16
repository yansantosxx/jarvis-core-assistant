package com.jarvis.domain.provedor;

/**
 * As três peças do Jarvis que têm um "interruptor". Cada peça tem várias lâmpadas
 * (provedores) e só uma fica acesa por vez.
 */
public enum Peca {
    CEREBRO("Cérebro", "modelo de linguagem"),
    OUVIDO("Ouvido", "transcrição de fala"),
    VOZ("Voz", "síntese de fala");

    private final String rotulo;
    private final String funcao;

    Peca(String rotulo, String funcao) {
        this.rotulo = rotulo;
        this.funcao = funcao;
    }

    public String rotulo() {
        return rotulo;
    }

    public String funcao() {
        return funcao;
    }
}
