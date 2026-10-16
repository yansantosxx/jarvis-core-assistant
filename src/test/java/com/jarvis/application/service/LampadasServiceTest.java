package com.jarvis.application.service;

import com.jarvis.application.dto.OpcaoDto;
import com.jarvis.application.dto.PecaDto;
import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.provedor.Disponibilidade;
import com.jarvis.domain.provedor.Opcao;
import com.jarvis.domain.provedor.Peca;
import com.jarvis.domain.provedor.SeletorDeProvedor;
import com.jarvis.domain.voice.SpeechToText;
import com.jarvis.domain.voice.TextToSpeech;
import dev.langchain4j.model.chat.ChatModel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LampadasServiceTest {

    private static <T> Opcao<T> opcao(String id, boolean local, T instancia, Disponibilidade situacao) {
        return new Opcao<>(id, id.toUpperCase(), "desc", local, () -> instancia, () -> situacao);
    }

    private static LampadasService servico() {
        ChatModel modelo = new ChatModel() { };
        SpeechToText ouvido = arquivo -> "";
        TextToSpeech voz = texto -> null;
        return new LampadasService(
                new SeletorDeProvedor<>(Peca.CEREBRO, List.of(
                        opcao("ollama", true, modelo, Disponibilidade.ok()),
                        opcao("claude", false, modelo, Disponibilidade.indisponivel("falta a chave"))), "ollama"),
                new SeletorDeProvedor<>(Peca.OUVIDO, List.of(
                        opcao("whisper-local", true, ouvido, Disponibilidade.ok()),
                        opcao("groq", false, ouvido, Disponibilidade.ok())), "whisper-local"),
                new SeletorDeProvedor<>(Peca.VOZ, List.of(
                        opcao("piper", true, voz, Disponibilidade.ok())), "piper"));
    }

    @Test
    void painelTrazAsTresPecasComUmaLampadaAcesaEmCada() {
        List<PecaDto> painel = servico().painel();

        assertEquals(List.of(Peca.CEREBRO, Peca.OUVIDO, Peca.VOZ), painel.stream().map(PecaDto::peca).toList());
        for (PecaDto peca : painel) {
            assertEquals(1, peca.opcoes().stream().filter(OpcaoDto::ativa).count());
        }
    }

    @Test
    void padraoEhGratuitoELocal() {
        for (PecaDto peca : servico().painel()) {
            OpcaoDto acesa = peca.opcoes().stream().filter(OpcaoDto::ativa).findFirst().orElseThrow();
            assertTrue(acesa.gratuitoLocal(), peca.peca() + " deveria abrir com a opção local");
        }
    }

    @Test
    void indisponivelVemMarcadaComOMotivo() {
        OpcaoDto claude = servico().painel().get(0).opcoes().stream()
                .filter(o -> o.id().equals("claude")).findFirst().orElseThrow();

        assertFalse(claude.disponivel());
        assertEquals("falta a chave", claude.motivo());
    }

    @Test
    void selecionarAcendeANovaEApagaAAntiga() {
        LampadasService servico = servico();

        PecaDto ouvido = servico.selecionar(Peca.OUVIDO, "groq");

        assertEquals("groq", ouvido.opcoes().stream().filter(OpcaoDto::ativa).findFirst().orElseThrow().id());
        assertEquals("GROQ", servico.acesas().get(Peca.OUVIDO));
        assertEquals("OLLAMA", servico.acesas().get(Peca.CEREBRO));
    }

    @Test
    void selecionarIndisponivelFalhaENadaMuda() {
        LampadasService servico = servico();

        assertThrows(RegraDeNegocioException.class, () -> servico.selecionar(Peca.CEREBRO, "claude"));

        assertEquals("OLLAMA", servico.acesas().get(Peca.CEREBRO));
    }
}
