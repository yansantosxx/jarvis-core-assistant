package com.jarvis.infrastructure.lembrete;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NotificadorDaInterfaceTest {

    @Test
    void avisosAntesDaJanelaFicamEsperandoEChegamNaOrdem() {
        NotificadorDaInterface n = new NotificadorDaInterface();
        n.avisar("um");
        n.avisar("dois");
        List<String> recebidos = new ArrayList<>();

        n.ouvir(recebidos::add);
        n.avisar("tres");

        assertEquals(List.of("um", "dois", "tres"), recebidos);
    }

    @Test
    void guardaNoMaximoOsUltimosEOuvinteQuebradoNaoImpedeOsOutros() {
        NotificadorDaInterface n = new NotificadorDaInterface();
        for (int i = 0; i < 30; i++) {
            n.avisar("a" + i);
        }
        List<String> recebidos = new ArrayList<>();
        n.ouvir(t -> {
            throw new IllegalStateException("janela fechou");
        });
        n.ouvir(recebidos::add);
        n.avisar("novo");

        assertEquals("novo", recebidos.get(recebidos.size() - 1));
    }
}
