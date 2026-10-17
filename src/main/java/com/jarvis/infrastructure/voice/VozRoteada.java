package com.jarvis.infrastructure.voice;

import com.jarvis.domain.voice.AudioFala;
import com.jarvis.domain.voice.TextToSpeech;
import com.jarvis.infrastructure.voice.windows.VozesDoWindows;

/** Fala com a voz do Windows se foi ela a escolhida; senão com o Piper. A escolha vale na próxima frase. */
public class VozRoteada implements TextToSpeech {

    private final TextToSpeech piper;
    private final VozesDoWindows windows;
    private final CatalogoCombinado catalogo;

    public VozRoteada(TextToSpeech piper, VozesDoWindows windows, CatalogoCombinado catalogo) {
        this.piper = piper;
        this.windows = windows;
        this.catalogo = catalogo;
    }

    @Override
    public AudioFala sintetizar(String texto) {
        return catalogo.vozDoWindowsEscolhida()
                .map(v -> windows.falar(v.id(), texto))
                .orElseGet(() -> piper.sintetizar(texto));
    }
}
