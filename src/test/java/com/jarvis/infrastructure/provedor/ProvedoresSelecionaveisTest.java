package com.jarvis.infrastructure.provedor;

import com.jarvis.domain.provedor.Disponibilidade;
import com.jarvis.domain.provedor.Opcao;
import com.jarvis.domain.provedor.Peca;
import com.jarvis.domain.provedor.SeletorDeProvedor;
import com.jarvis.domain.voice.AudioFala;
import com.jarvis.domain.voice.SpeechToText;
import com.jarvis.domain.voice.TextToSpeech;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** O interruptor de verdade: a chamada do General (ou da voz) chega na lâmpada acesa. */
class ProvedoresSelecionaveisTest {

    private static <T> Opcao<T> opcao(String id, T instancia) {
        return new Opcao<>(id, id, "", false, () -> instancia, Disponibilidade::ok);
    }

    @Test
    void cerebroRepassaAConversaParaOModeloDaLampadaAcesa() {
        List<String> chamadas = new ArrayList<>();
        ChatModel local = new ChatModel() {
            @Override
            public ChatResponse chat(ChatRequest requisicao) {
                chamadas.add("local");
                return null;
            }
        };
        ChatModel nuvem = new ChatModel() {
            @Override
            public ChatResponse chat(ChatRequest requisicao) {
                chamadas.add("nuvem");
                return null;
            }
        };
        SeletorDeProvedor<ChatModel> seletor = new SeletorDeProvedor<>(Peca.CEREBRO,
                List.of(opcao("local", local), opcao("nuvem", nuvem)), "local");
        ChatModel cerebro = new ChatModelSelecionavel(seletor);

        cerebro.chat((ChatRequest) null);
        seletor.selecionar("nuvem");
        cerebro.chat((ChatRequest) null);
        cerebro.chat((ChatRequest) null);

        assertEquals(List.of("local", "nuvem", "nuvem"), chamadas);
    }

    @Test
    void ouvidoRepassaATranscricao() {
        SpeechToText local = arquivo -> "texto local";
        SpeechToText nuvem = arquivo -> "texto nuvem";
        SeletorDeProvedor<SpeechToText> seletor = new SeletorDeProvedor<>(Peca.OUVIDO,
                List.of(opcao("local", local), opcao("nuvem", nuvem)), "local");
        SpeechToText ouvido = new SpeechToTextSelecionavel(seletor);

        assertEquals("texto local", ouvido.transcrever(Path.of("x.wav")));
        seletor.selecionar("nuvem");
        assertEquals("texto nuvem", ouvido.transcrever(Path.of("x.wav")));
    }

    @Test
    void vozRepassaASinteseEMantemATaxaDeCadaLampada() {
        TextToSpeech local = texto -> new AudioFala(new byte[]{1, 0}, 22050);
        TextToSpeech nuvem = texto -> new AudioFala(new byte[]{1, 0}, 24000);
        SeletorDeProvedor<TextToSpeech> seletor = new SeletorDeProvedor<>(Peca.VOZ,
                List.of(opcao("local", local), opcao("nuvem", nuvem)), "local");
        TextToSpeech voz = new TextToSpeechSelecionavel(seletor);

        assertEquals(22050, voz.sintetizar("oi").taxaDeAmostragemHz());
        seletor.selecionar("nuvem");
        assertEquals(24000, voz.sintetizar("oi").taxaDeAmostragemHz());
    }
}
