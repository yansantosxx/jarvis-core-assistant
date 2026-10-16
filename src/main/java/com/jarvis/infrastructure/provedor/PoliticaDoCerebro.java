package com.jarvis.infrastructure.provedor;

import com.jarvis.domain.privacidade.PoliticaDePrivacidade;
import com.jarvis.domain.provedor.SeletorDeProvedor;
import dev.langchain4j.model.chat.ChatModel;

/**
 * Libera os dados de pessoas só quando a lâmpada do cérebro é local (Ollama), a menos que o
 * usuário tenha escolhido liberar também para a nuvem ({@code jarvis.pessoas.enviar-para-nuvem}).
 */
public class PoliticaDoCerebro implements PoliticaDePrivacidade {

    private final SeletorDeProvedor<ChatModel> cerebro;
    private final boolean permitirNuvem;

    public PoliticaDoCerebro(SeletorDeProvedor<ChatModel> cerebro, boolean permitirNuvem) {
        this.cerebro = cerebro;
        this.permitirNuvem = permitirNuvem;
    }

    @Override
    public boolean dadosDePessoasPodemIrParaOCerebro() {
        return permitirNuvem || cerebro.ativo().gratuitoLocal();
    }
}
