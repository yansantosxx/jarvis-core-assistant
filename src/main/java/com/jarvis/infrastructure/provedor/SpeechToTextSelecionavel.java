package com.jarvis.infrastructure.provedor;

import com.jarvis.domain.provedor.SeletorDeProvedor;
import com.jarvis.domain.voice.SpeechToText;

import java.nio.file.Path;

/** O "ouvido" do Jarvis: repassa a transcrição para a lâmpada que estiver acesa. */
public class SpeechToTextSelecionavel implements SpeechToText {

    private final SeletorDeProvedor<SpeechToText> seletor;

    public SpeechToTextSelecionavel(SeletorDeProvedor<SpeechToText> seletor) {
        this.seletor = seletor;
    }

    @Override
    public String transcrever(Path arquivoWav) {
        return seletor.instanciaAtiva().transcrever(arquivoWav);
    }
}
