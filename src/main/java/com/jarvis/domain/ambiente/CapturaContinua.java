package com.jarvis.domain.ambiente;

import java.util.function.Consumer;

/**
 * Porta do microfone aberto o tempo todo: entrega cada trecho de fala já recortado (o silêncio
 * é descartado). Cada entrega acontece em uma thread da própria captura.
 */
public interface CapturaContinua {

    /** @throws com.jarvis.domain.voice.FalhaDeVozException se o microfone não puder ser aberto */
    void iniciar(Consumer<Trecho> aoCapturarFala);

    void parar();

    boolean ativa();
}
