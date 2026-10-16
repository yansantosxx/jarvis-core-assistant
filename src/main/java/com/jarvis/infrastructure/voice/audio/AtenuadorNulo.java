package com.jarvis.infrastructure.voice.audio;

import com.jarvis.domain.voice.AtenuadorDeVolume;

/** Não faz nada: usado fora do Windows ou quando a atenuação está desligada na configuração. */
public class AtenuadorNulo implements AtenuadorDeVolume {

    @Override
    public void abaixar() {
    }

    @Override
    public void restaurar() {
    }
}
