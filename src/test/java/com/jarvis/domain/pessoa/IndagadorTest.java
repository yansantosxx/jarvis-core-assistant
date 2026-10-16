package com.jarvis.domain.pessoa;

import com.jarvis.domain.pessoa.ApoioDeTeste.RelogioMutavel;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IndagadorTest {

    private final RelogioMutavel relogio = new RelogioMutavel(ApoioDeTeste.AGORA);
    private final Indagador indagador = new Indagador(relogio, Duration.ofHours(12));
    private final List<Pergunta> candidatas = List.of(
            new Pergunta("c", 3, "terceira"), new Pergunta("a", 1, "primeira"), new Pergunta("b", 2, "segunda"));

    @Test
    void devolveAsMaisImportantesPrimeiroAteOMaximo() {
        List<Pergunta> liberadas = indagador.proximas(candidatas, 2);

        assertEquals(List.of("a", "b"), liberadas.stream().map(Pergunta::chave).toList());
    }

    @Test
    void naoRepeteAMesmaPerguntaAntesDoIntervaloEPassaParaAProxima() {
        indagador.proximas(candidatas, 2);

        assertEquals(List.of("c"), indagador.proximas(candidatas, 2).stream().map(Pergunta::chave).toList());
        assertEquals(List.of(), indagador.proximas(candidatas, 2));
    }

    @Test
    void voltaADevolverDepoisDoIntervalo() {
        indagador.proximas(candidatas, 3);
        relogio.avancar(Duration.ofHours(11));
        assertEquals(0, indagador.proximas(candidatas, 3).size());

        relogio.avancar(Duration.ofHours(2));
        assertEquals(3, indagador.proximas(candidatas, 3).size());
    }

    @Test
    void semCandidatasDevolveVazio() {
        assertEquals(List.of(), indagador.proximas(List.of(), 2));
    }
}
