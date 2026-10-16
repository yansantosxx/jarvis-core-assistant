package com.jarvis.domain.general;

/**
 * Os grupos de ferramentas do General, um por Tenente. Cada mensagem recebe só os grupos de que
 * precisa: um modelo local pequeno escolhe bem entre 3 a 8 ferramentas, mas erra entre 24.
 */
public enum Grupo {
    AGENDA("agenda"),
    DEMANDAS("demandas"),
    GITHUB("github"),
    MEMORIA("memoria"),
    CONHECIMENTO("conhecimento"),
    PESSOAS("pessoas"),
    AMBIENTE("ambiente");

    private final String arquivo;

    Grupo(String arquivo) {
        this.arquivo = arquivo;
    }

    /** Nome do arquivo de regras em {@code prompts/grupos/<nome>.txt}. */
    public String arquivo() {
        return arquivo;
    }
}
