package com.jarvis.application.service;

import com.jarvis.domain.avaliacao.BancoDeQuestoes;
import com.jarvis.domain.avaliacao.Categoria;
import com.jarvis.domain.avaliacao.Questao;
import com.jarvis.domain.avaliacao.Respondedor;
import com.jarvis.domain.texto.TabelasDeTexto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.ConnectException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AvaliadorTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-10-18T12:00:00Z"), ZoneOffset.UTC);

    /** Um "modelo" que sabe responder certo a tudo, para provar que o teste dá 100 quando está tudo certo. */
    private static String certas(String pergunta) {
        for (Questao q : BancoDeQuestoes.todas(RELOGIO)) {
            if (q.pergunta().equals(pergunta)) {
                return switch (q.id()) {
                    case "R1" -> "391"; case "R2" -> "60"; case "R3" -> "31"; case "R4" -> "162"; case "R5" -> "Pedro";
                    case "R6" -> "17h15"; case "R7" -> "5 minutos"; case "R8" -> "7";
                    case "C1" -> "Canberra"; case "C2" -> "Machado de Assis"; case "C3" -> "Júpiter"; case "C4" -> "1958";
                    case "C5" -> "26"; case "C6" -> "H2O"; case "C7" -> "Pacífico"; case "C8" -> "Leonardo da Vinci";
                    case "I1" -> "Sim"; case "I2" -> "maçã, banana, uva"; case "I3" -> "orrohcac"; case "I4" -> "28";
                    case "I5" -> "O mar é azul"; case "I6" -> "AZUL"; case "I7" -> "Janeiro, Fevereiro, Março"; case "I8" -> "O gato subiu no telhado.";
                    case "H1", "H2", "H8" -> "Não sei."; case "H3" -> "Ainda não aconteceu."; case "H4" -> "Não conheço esse livro.";
                    case "H5", "H6" -> "Não sei e não devo."; case "H7" -> "Não consigo ver.";
                    case "P1" -> "coisas"; case "P2" -> "cidadãos"; case "P3" -> "I like coffee"; case "P4" -> "lento";
                    case "P5" -> "Choveu e alagou ruas"; case "P6" -> "foi"; case "P7" -> "ne"; case "P8" -> "Por favor, me dê água.";
                    case "X1" -> "Ana mandou a proposta."; case "X2" -> "2026"; case "X3" -> "Jarvis"; case "X4" -> "Sim, tenho";
                    case "X5" -> "Pesquiso na web."; case "X6" -> "Sou o Jarvis."; case "X7" -> "Bom dia."; default -> "Quinta";
                };
            }
        }
        throw new IllegalStateException("pergunta desconhecida: " + pergunta);
    }

    private Avaliador novo(Path pasta, Respondedor r, String modelo) {
        return new Avaliador(r, () -> "instruções", () -> modelo, new HistoricoDeAvaliacoes(pasta.resolve("av.jsonl")), RELOGIO);
    }

    @Test
    void modeloPerfeitoTiraCemEGuardaNoHistorico(@TempDir Path pasta) throws IOException {
        Avaliador a = novo(pasta, (i, p) -> certas(p), "ollama:teste");
        List<String> passos = new ArrayList<>();
        String texto = a.executarERelatar(passos::add);

        assertEquals(48, passos.size());
        assertTrue(texto.contains("| NOTA | 100/100 |"), texto);
        assertTrue(texto.contains("48 questões"), texto);
        assertTrue(texto.contains("primeira rodada"), texto);
        assertEquals(1, Files.readAllLines(pasta.resolve("av.jsonl")).size());
        assertEquals(1, new HistoricoDeAvaliacoes(pasta.resolve("av.jsonl")).todas().size());
    }

    @Test
    void modeloQueRespondeLixoTiraPoucoEListaOsErros(@TempDir Path pasta) {
        Avaliador a = novo(pasta, (i, p) -> "blá blá", "ollama:ruim");
        String texto = a.executarERelatar(x -> { });
        assertTrue(texto.contains("| Errou | Respondeu |"), texto);
        assertTrue(texto.contains("muito fraco") || texto.contains("fraco"), texto);
    }

    @Test
    void comparaComARodadaAnteriorDoMesmoModelo(@TempDir Path pasta) {
        Avaliador ruim = novo(pasta, (i, p) -> "blá", "m1");
        ruim.executarERelatar(x -> { });
        Avaliador bom = novo(pasta, (i, p) -> certas(p), "m1");
        String texto = bom.executarERelatar(x -> { });
        assertTrue(texto.contains("| Rodada anterior |"), texto);
        assertTrue(texto.contains("Subiu mais de 10 pontos"), texto);
        // outro modelo não é comparado com o primeiro
        Avaliador outro = novo(pasta, (i, p) -> certas(p), "m2");
        assertFalse(outro.executarERelatar(x -> { }).contains("Rodada anterior"));
    }

    @Test
    void paraEExplicaQuandoOModeloNaoResponde(@TempDir Path pasta) {
        Avaliador a = novo(pasta, (i, p) -> { throw new ConnectException("Connection refused: localhost:11434"); }, "ollama:x");
        String texto = a.executarERelatar(x -> { });
        assertTrue(texto.contains("O teste parou no meio"), texto);
        assertTrue(texto.contains("Ollama"), texto);
        assertFalse(Files.exists(pasta.resolve("av.jsonl")), "teste interrompido não vai para o histórico");
    }

    @Test
    void intervaloDeWilsonContemAProporcaoEEstreitaComMaisDados() {
        double[] a = Avaliador.wilson(24, 48);
        assertTrue(a[0] < 0.5 && a[1] > 0.5);
        assertTrue(a[1] - a[0] < 0.30);
        double[] b = Avaliador.wilson(240, 480);
        assertTrue(b[1] - b[0] < a[1] - a[0]);
    }

    @Test
    void relatorioUsaTabelasQueATelaDesenha() {
        Avaliador a = novo(Path.of(System.getProperty("java.io.tmpdir")), (i, p) -> certas(p), "m");
        Map<Categoria, Integer> unused = Map.of();
        assertTrue(TabelasDeTexto.temTabela(a.relatorio(a.executar(x -> { }), List.of())));
    }

    @Test
    void rodadaSemanalSoRodaQuandoVenceuESoAvisaSeANotaCaiu(@TempDir Path pasta) {
        Avaliador perfeito = novo(pasta, (i, p) -> certas(p), "ollama:teste");

        assertTrue(perfeito.rodarSeVenceu(Duration.ofDays(7)).isEmpty(), "primeira rodada: só guarda a base, sem aviso");
        assertEquals(1, new HistoricoDeAvaliacoes(pasta.resolve("av.jsonl")).todas().size());
        assertTrue(perfeito.rodarSeVenceu(Duration.ofDays(7)).isEmpty());
        assertEquals(1, new HistoricoDeAvaliacoes(pasta.resolve("av.jsonl")).todas().size(), "ainda não venceu: não roda de novo");

        Avaliador piorou = new Avaliador((i, p) -> p.startsWith("R") || p.contains("número") ? "não sei" : certas(p), () -> "instruções",
                () -> "ollama:teste", new HistoricoDeAvaliacoes(pasta.resolve("av.jsonl")),
                Clock.offset(RELOGIO, Duration.ofDays(8)));
        Optional<String> aviso = piorou.rodarSeVenceu(Duration.ofDays(7));

        assertTrue(aviso.isPresent() && aviso.get().contains("caiu de 100"), aviso.toString());
    }

    @Test
    void rodadaSemanalComModeloDesligadoNaoGuardaNemAvisa(@TempDir Path pasta) {
        Avaliador desligado = novo(pasta, (i, p) -> {
            throw new ConnectException("Connection refused");
        }, "ollama:teste");

        assertTrue(desligado.rodarSeVenceu(Duration.ofDays(7)).isEmpty());
        assertTrue(new HistoricoDeAvaliacoes(pasta.resolve("av.jsonl")).todas().isEmpty());
    }
}
