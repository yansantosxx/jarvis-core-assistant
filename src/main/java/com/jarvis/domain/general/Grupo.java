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
    AMBIENTE("ambiente"),
    LEMBRETES("lembretes"),
    ARQUIVOS("arquivos"),
    FINANCAS("financas"),
    /** Orçamentos e propostas comerciais em PDF. */
    DOCUMENTOS("documentos"),
    /** Quanto o Jarvis está aprendendo e se vale a pena continuar o treinamento. */
    ANALISE("analise"),
    /** Pesquisa na internet e leitura de páginas. */
    WEB("web"),
    /** Executa código de verdade numa caixa isolada (Docker): sem rede, só a própria pasta. */
    SANDBOX("sandbox"),
    /** Inverter, soletrar, contar e ordenar texto com resultado exato (modelo de linguagem erra letras). */
    TEXTO("texto"),
    /** Contas, porcentagens, juros e datas com resultado exato. */
    CONTAS("contas"),
    /** Ferramentas de servidores MCP externos (e-mail, calendário, web...), só as configuradas pelo usuário. */
    EXTERNO("externo");

    private final String arquivo;

    Grupo(String arquivo) {
        this.arquivo = arquivo;
    }

    /** Nome do arquivo de regras em {@code prompts/grupos/<nome>.txt}. */
    public String arquivo() {
        return arquivo;
    }
}
