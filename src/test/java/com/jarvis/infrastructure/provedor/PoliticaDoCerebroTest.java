package com.jarvis.infrastructure.provedor;

import com.jarvis.domain.provedor.Disponibilidade;
import com.jarvis.domain.provedor.Opcao;
import com.jarvis.domain.provedor.Peca;
import com.jarvis.domain.provedor.SeletorDeProvedor;
import dev.langchain4j.model.chat.ChatModel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PoliticaDoCerebroTest {

    private static SeletorDeProvedor<ChatModel> seletor(String ativo) {
        Opcao<ChatModel> local = new Opcao<>("ollama", "Ollama", "x", true, () -> null, Disponibilidade::ok);
        Opcao<ChatModel> nuvem = new Opcao<>("claude", "Claude", "x", false, () -> null, Disponibilidade::ok);
        return new SeletorDeProvedor<>(Peca.CEREBRO, List.of(local, nuvem), ativo);
    }

    @Test
    void liberaSoParaCerebroLocalPorPadrao() {
        assertTrue(new PoliticaDoCerebro(seletor("ollama"), false).dadosDePessoasPodemIrParaOCerebro());
        assertFalse(new PoliticaDoCerebro(seletor("claude"), false).dadosDePessoasPodemIrParaOCerebro());
    }

    @Test
    void acompanhaATrocaDeLampadaEmTempoReal() {
        SeletorDeProvedor<ChatModel> seletor = seletor("ollama");
        PoliticaDoCerebro politica = new PoliticaDoCerebro(seletor, false);

        seletor.selecionar("claude");

        assertFalse(politica.dadosDePessoasPodemIrParaOCerebro());
    }

    @Test
    void usuarioPodeLiberarParaANuvemPorConfiguracao() {
        assertTrue(new PoliticaDoCerebro(seletor("claude"), true).dadosDePessoasPodemIrParaOCerebro());
    }
}
