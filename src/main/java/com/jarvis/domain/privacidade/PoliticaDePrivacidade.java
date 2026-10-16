package com.jarvis.domain.privacidade;

/**
 * Decide se dados sobre OUTRAS pessoas (quem são, como agem, rotinas captadas pelo microfone)
 * podem ser lidos pelo cérebro do Jarvis. Com um cérebro na nuvem, tudo o que o modelo lê sai do
 * seu computador; por isso, por padrão, esses dados só vão para um cérebro local.
 */
public interface PoliticaDePrivacidade {

    boolean dadosDePessoasPodemIrParaOCerebro();

    /** Mensagem curta para explicar a recusa. */
    default String motivoDaRecusa() {
        return "O cérebro atual está na nuvem. Os dados sobre as pessoas ao seu redor ficam só neste computador; "
                + "acenda o cérebro local (Ollama) para eu poder usá-los.";
    }
}
