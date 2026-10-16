package com.jarvis.domain.impedimento;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegistroDeImpedimentosTest {

    private final List<Impedimento> disco = new ArrayList<>();
    private final ImpedimentoRepository repo = new ImpedimentoRepository() {
        public List<Impedimento> listar() {
            return disco;
        }

        public void salvar(List<Impedimento> l) {
            disco.clear();
            disco.addAll(l);
        }
    };
    private final Clock relogio = Clock.fixed(Instant.parse("2026-10-16T22:30:00Z"), ZoneOffset.UTC);
    private final RegistroDeImpedimentos registro = new RegistroDeImpedimentos(repo, relogio);

    @Test
    void semNadaDizQueNaoHaImpedimentos() {
        assertTrue(registro.resumo(5).startsWith("Não tenho nenhum impedimento"));
    }

    @Test
    void anotaEMostraDoMaisNovoParaOMaisAntigo() {
        registro.registrar("cérebro", "me mostra a agenda", "o Ollama não está rodando", "abra o Ollama");
        registro.registrar("ferramenta agendarCompromisso", null, "horário em conflito", "");

        String resumo = registro.resumo(5);

        assertEquals(2, disco.size());
        assertTrue(resumo.indexOf("agendarCompromisso") < resumo.indexOf("cérebro"), resumo);
        assertTrue(resumo.contains("22:30"), "fuso do relógio: " + resumo);
        assertTrue(resumo.contains("(pedido: \"me mostra a agenda\")") && resumo.contains(". Para resolver: abra o Ollama"), resumo);
    }

    @Test
    void pedidoComSegredoNaoVaiParaODisco() {
        registro.registrar("cérebro", "minha senha é abc12345", "falhou", "");

        assertEquals("", disco.get(0).pedido());
    }

    @Test
    void pedidoLongoEAparadoEOLimiteApagaOsMaisAntigos() {
        registro.registrar("x", "a".repeat(500), "m", "");
        assertEquals(100, disco.get(0).pedido().length());

        for (int i = 0; i < RegistroDeImpedimentos.MAXIMO + 5; i++) {
            registro.registrar("x" + i, null, "m", "");
        }
        assertEquals(RegistroDeImpedimentos.MAXIMO, disco.size());
        assertFalse(disco.stream().anyMatch(i -> i.onde().equals("x")));
    }

    @Test
    void falhaDeDiscoNaoDerrubaQuemChama() {
        RegistroDeImpedimentos quebrado = new RegistroDeImpedimentos(new ImpedimentoRepository() {
            public List<Impedimento> listar() {
                return List.of();
            }

            public void salvar(List<Impedimento> l) {
                throw new IllegalStateException("disco cheio");
            }
        }, relogio);

        quebrado.registrar("x", "y", "z", "w");
    }
}
