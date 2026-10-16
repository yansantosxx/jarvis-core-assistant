package com.jarvis.domain.provedor;

import com.jarvis.domain.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeletorDeProvedorTest {

    private static Opcao<String> opcao(String id, Disponibilidade situacao, AtomicInteger criacoes) {
        return new Opcao<>(id, id.toUpperCase(), "desc " + id, id.equals("local"),
                () -> {
                    criacoes.incrementAndGet();
                    return "instancia-" + id;
                },
                () -> situacao);
    }

    @Test
    void sobeComALampadaInicialEUsaSomenteEla() {
        AtomicInteger criacoes = new AtomicInteger();
        SeletorDeProvedor<String> seletor = new SeletorDeProvedor<>(Peca.CEREBRO,
                List.of(opcao("local", Disponibilidade.ok(), criacoes), opcao("nuvem", Disponibilidade.ok(), criacoes)),
                "local");

        assertEquals("local", seletor.ativo().id());
        assertEquals("instancia-local", seletor.instanciaAtiva());
        assertEquals(1, criacoes.get());
    }

    @Test
    void fabricaPreguicosaCriaUmaSoVezESoQuandoUsada() {
        AtomicInteger criacoes = new AtomicInteger();
        SeletorDeProvedor<String> seletor = new SeletorDeProvedor<>(Peca.VOZ,
                List.of(opcao("local", Disponibilidade.ok(), criacoes), opcao("nuvem", Disponibilidade.ok(), criacoes)),
                "local");

        assertEquals(0, criacoes.get());
        String primeira = seletor.instanciaAtiva();
        String segunda = seletor.instanciaAtiva();

        assertSame(primeira, segunda);
        assertEquals(1, criacoes.get());
    }

    @Test
    void trocaDeLampadaApagaAAnteriorEAcendeANova() {
        SeletorDeProvedor<String> seletor = new SeletorDeProvedor<>(Peca.CEREBRO,
                List.of(opcao("local", Disponibilidade.ok(), new AtomicInteger()),
                        opcao("nuvem", Disponibilidade.ok(), new AtomicInteger())),
                "local");

        seletor.selecionar("nuvem");

        assertEquals("nuvem", seletor.ativo().id());
        assertEquals("instancia-nuvem", seletor.instanciaAtiva());
    }

    @Test
    void lampadaIndisponivelEhRecusadaComOMotivoEAAtualContinuaAcesa() {
        SeletorDeProvedor<String> seletor = new SeletorDeProvedor<>(Peca.CEREBRO,
                List.of(opcao("local", Disponibilidade.ok(), new AtomicInteger()),
                        opcao("nuvem", Disponibilidade.indisponivel("defina ANTHROPIC_API_KEY"), new AtomicInteger())),
                "local");

        RegraDeNegocioException erro = assertThrows(RegraDeNegocioException.class, () -> seletor.selecionar("nuvem"));

        assertTrue(erro.getMessage().contains("NUVEM"));
        assertTrue(erro.getMessage().contains("defina ANTHROPIC_API_KEY"));
        assertEquals("local", seletor.ativo().id());
    }

    @Test
    void idDesconhecidoEhRecusado() {
        SeletorDeProvedor<String> seletor = new SeletorDeProvedor<>(Peca.OUVIDO,
                List.of(opcao("local", Disponibilidade.ok(), new AtomicInteger())), "local");

        assertThrows(RegraDeNegocioException.class, () -> seletor.selecionar("inexistente"));
    }

    @Test
    void configuracaoInicialInvalidaFalhaCedoComAsOpcoesNaMensagem() {
        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class,
                () -> new SeletorDeProvedor<>(Peca.VOZ,
                        List.of(opcao("local", Disponibilidade.ok(), new AtomicInteger())), "sumiu"));

        assertTrue(erro.getMessage().contains("sumiu"));
        assertTrue(erro.getMessage().contains("local"));
    }

    @Test
    void naoAceitaListaVaziaNemIdsRepetidos() {
        assertThrows(IllegalArgumentException.class, () -> new SeletorDeProvedor<String>(Peca.VOZ, List.of(), "x"));
        assertThrows(IllegalArgumentException.class, () -> new SeletorDeProvedor<>(Peca.VOZ,
                List.of(opcao("a", Disponibilidade.ok(), new AtomicInteger()),
                        opcao("a", Disponibilidade.ok(), new AtomicInteger())), "a"));
    }

    @Test
    void verificacaoQueExplodeViraIndisponivelEmVezDeDerrubarOApp() {
        Opcao<String> quebrada = new Opcao<>("x", "X", "", false, () -> "i",
                () -> {
                    throw new IllegalStateException("boom");
                });

        Disponibilidade situacao = quebrada.verificar();

        assertFalse(situacao.disponivel());
        assertEquals("boom", situacao.motivo());
    }
}
