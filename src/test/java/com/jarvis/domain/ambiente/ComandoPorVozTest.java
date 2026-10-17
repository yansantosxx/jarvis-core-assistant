package com.jarvis.domain.ambiente;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComandoPorVozTest {

    private final ScheduledExecutorService agendador = Executors.newSingleThreadScheduledExecutor();
    private final List<String> eventos = new CopyOnWriteArrayList<>();

    private ComandoPorVoz comando(Duration silencio) {
        ComandoPorVoz c = new ComandoPorVoz(agendador, Clock.systemUTC(), silencio);
        c.ouvir(new ComandoPorVoz.Ouvinte() {
            @Override
            public void janelaAberta() {
                eventos.add("aberta");
            }

            @Override
            public void janelaFechadaSemPedido() {
                eventos.add("vazia");
            }

            @Override
            public void enviar(String pedido) {
                eventos.add("enviar:" + pedido);
            }
        });
        return c;
    }

    @AfterEach
    void fechar() {
        agendador.shutdownNow();
    }

    private static void esperar(long ms) throws InterruptedException {
        Thread.sleep(ms);
    }

    @Test
    void falaSemChamarONomeEIgnorada() throws Exception {
        ComandoPorVoz c = comando(Duration.ofMillis(300));

        assertFalse(c.aoTexto("o jantar está pronto", Instant.now()));
        esperar(600);

        assertTrue(eventos.isEmpty());
        assertFalse(c.janelaAberta());
    }

    @Test
    void ruidoEscritoPeloWhisperNaoEstendeNemEntraNoPedido() throws Exception {
        ComandoPorVoz c = comando(Duration.ofMillis(400));

        assertTrue(c.aoTexto("Jarvis, quem ganhou o jogo?", Instant.now()));
        assertFalse(c.aoTexto("[Som de futebol]", Instant.now()));
        assertFalse(c.aoTexto("(música) ♪", Instant.now()));
        esperar(900);

        assertEquals(List.of("aberta", "enviar:quem ganhou o jogo?"), eventos);
    }

    @Test
    void marcacaoDeSomJuntoComFalaSaiDoPedido() throws Exception {
        ComandoPorVoz c = comando(Duration.ofMillis(300));

        assertTrue(c.aoTexto("Jarvis, [Som de futebol] que horas são?", Instant.now()));
        esperar(700);

        assertEquals(List.of("aberta", "enviar:que horas são?"), eventos);
    }

    @Test
    void chamarENoSilencioEnviaOPedidoSemONome() throws Exception {
        ComandoPorVoz c = comando(Duration.ofMillis(400));

        assertTrue(c.aoTexto("Jarvis, me avise em 1 minuto para beber água.", Instant.now()));
        assertTrue(c.janelaAberta());
        esperar(900);

        assertEquals(List.of("aberta", "enviar:me avise em 1 minuto para beber água."), eventos);
        assertFalse(c.janelaAberta());
    }

    @Test
    void falasSeguidasDentroDaJanelaSeJuntamEOSilencioReiniciaOPrazo() throws Exception {
        ComandoPorVoz c = comando(Duration.ofMillis(500));

        c.aoTexto("Ei, Jarvis", Instant.now());
        esperar(300);
        c.aoTexto("anota uma coisa", Instant.now());
        esperar(300);
        assertTrue(eventos.stream().noneMatch(e -> e.startsWith("enviar")), "ainda não deu o silêncio");
        c.aoTexto("comprar tinta branca", Instant.now());
        esperar(900);

        assertEquals(List.of("aberta", "enviar:anota uma coisa comprar tinta branca"), eventos);
    }

    @Test
    void chamarSemDizerNadaFechaAJanelaAvisando() throws Exception {
        ComandoPorVoz c = new ComandoPorVoz(agendador, Clock.systemUTC(), Duration.ofMillis(200));
        c.ouvir(new ComandoPorVoz.Ouvinte() {
            public void janelaAberta() {
                eventos.add("aberta");
            }

            public void janelaFechadaSemPedido() {
                eventos.add("vazia");
            }

            public void enviar(String pedido) {
                eventos.add("enviar");
            }
        });

        c.aoTexto("Jarvis", Instant.now().minusSeconds(7)); // já faz 7 s: faltam ~1 s dos 8
        esperar(1800);

        assertEquals(List.of("aberta", "vazia"), eventos);
    }

    @Test
    void naoEnviaEnquantoUmaFalaAindaEstaSendoTranscrita() throws Exception {
        ComandoPorVoz c = comando(Duration.ofMillis(200));

        c.aoTexto("Jarvis, abre", Instant.now());
        c.transcricaoIniciada();
        esperar(700);
        assertTrue(eventos.stream().noneMatch(e -> e.startsWith("enviar")), eventos.toString());
        c.transcricaoTerminada();
        esperar(900);

        assertEquals("enviar:abre", eventos.get(eventos.size() - 1));
    }

    @Test
    void cancelarFechaSemEnviar() throws Exception {
        ComandoPorVoz c = comando(Duration.ofMillis(200));

        c.aoTexto("Jarvis, esquece isso", Instant.now());
        c.cancelar();
        esperar(600);

        assertEquals(List.of("aberta"), eventos);
    }
}
