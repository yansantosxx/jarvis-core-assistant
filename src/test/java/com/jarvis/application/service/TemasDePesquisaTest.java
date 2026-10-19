package com.jarvis.application.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TemasDePesquisaTest {

    private static final Clock HOJE = Clock.fixed(Instant.parse("2026-10-19T10:00:00Z"), ZoneOffset.UTC);

    @Test
    void guardaSoAsPalavrasQueDizemOAssunto() {
        assertEquals(List.of("santos", "brasileirao"), TemasDePesquisa.significativas("Quando é o próximo jogo do Santos no Brasileirão hoje?"));
        assertTrue(TemasDePesquisa.significativas("preço hoje 2026").isEmpty());
    }

    @Test
    void oAssuntoMaisPesquisadoNosUltimos30Dias(@TempDir Path pasta) {
        Path arquivo = pasta.resolve("temas.json");
        TemasDePesquisa antigo = new TemasDePesquisa(arquivo, Clock.offset(HOJE, Duration.ofDays(-40)));
        antigo.anotar("receita de bolo de cenoura");
        antigo.anotar("receita de bolo de chocolate");
        antigo.anotar("receita de bolo de fubá");
        TemasDePesquisa agora = new TemasDePesquisa(arquivo, HOJE);
        agora.anotar("próximo jogo do Santos");
        agora.anotar("Santos contrata atacante");
        agora.anotar("calorias do pão de queijo");

        assertEquals(Optional.of("santos"), agora.maisPesquisado(), "as receitas são de 40 dias atrás e não contam");
    }

    @Test
    void semRepeticaoNaoHaAssunto(@TempDir Path pasta) {
        TemasDePesquisa t = new TemasDePesquisa(pasta.resolve("temas.json"), HOJE);
        t.anotar("previsão do tempo em Campinas");

        assertTrue(t.maisPesquisado().isEmpty());
    }
}
