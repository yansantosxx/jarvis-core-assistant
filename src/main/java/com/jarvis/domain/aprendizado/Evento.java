package com.jarvis.domain.aprendizado;

/**
 * Tudo o que conta como "o Jarvis aprendeu" (ou deixou de acertar). O peso mede o quanto cada coisa vale: um exemplo corrigido
 * por você ensina mais que um detalhe solto sobre alguém, e uma conversa comum não ensina nada (só mede o uso).
 */
public enum Evento {
    MEMORIA_NOVA(3, "fato novo sobre você", "fatos novos sobre você"),
    PESSOA_NOVA(3, "pessoa nova", "pessoas novas"),
    PESSOA_DETALHE(1, "detalhe sobre uma pessoa", "detalhes sobre pessoas"),
    VOZ_APRENDIDA(2, "voz aprendida", "vozes aprendidas"),
    NOTA(2, "nota ou documento", "notas ou documentos"),
    EXEMPLO_APROVADO(4, "resposta aprovada", "respostas aprovadas"),
    EXEMPLO_CORRIGIDO(5, "resposta corrigida", "respostas corrigidas"),
    /** Algo que não deu certo (registrado como impedimento). Não soma pontos: entra na taxa de falhas. */
    FALHA(0, "falha", "falhas"),
    /** Uma conversa respondida. Não soma pontos: é o denominador da taxa de falhas. */
    CONVERSA(0, "conversa", "conversas");

    private final int peso;
    private final String rotulo;
    private final String plural;

    Evento(int peso, String rotulo, String plural) {
        this.peso = peso;
        this.rotulo = rotulo;
        this.plural = plural;
    }

    /** "1 fato novo", "3 fatos novos". */
    public String quantidade(int n) {
        return n + " " + (n == 1 ? rotulo : plural);
    }

    public int peso() {
        return peso;
    }

    public String rotulo() {
        return rotulo;
    }
}
