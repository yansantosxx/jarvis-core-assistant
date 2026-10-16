package com.jarvis.infrastructure.provedor;

import com.jarvis.domain.provedor.SeletorDeProvedor;
import com.jarvis.domain.voice.AudioFala;
import com.jarvis.domain.voice.TextToSpeech;

/** A "voz" do Jarvis: repassa a síntese para a lâmpada que estiver acesa. */
public class TextToSpeechSelecionavel implements TextToSpeech {

    private final SeletorDeProvedor<TextToSpeech> seletor;

    public TextToSpeechSelecionavel(SeletorDeProvedor<TextToSpeech> seletor) {
        this.seletor = seletor;
    }

    @Override
    public AudioFala sintetizar(String texto) {
        return seletor.instanciaAtiva().sintetizar(texto);
    }
}
