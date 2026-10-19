package com.jarvis.domain.documento;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RascunhoDoDocumentoTest {

    /** Relógio que dá para adiantar. */
    private static final class RelogioMovel extends Clock {
        private Instant agora = Instant.parse("2026-10-18T22:00:00Z");

        void passar(Duration d) {
            agora = agora.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }

    @Test
    void propostaTemMaisBlocosQueOrcamento() {
        RelogioMovel relogio = new RelogioMovel();
        RascunhoDoDocumento r = new RascunhoDoDocumento(relogio);

        r.iniciar(Proposta.Tipo.PROPOSTA);
        assertTrue(r.proximaPergunta().contains("bloco 1 de 6"));
        r.preencher("cliente: A\ntitulo: B");
        r.preencher("contato: pular");
        assertTrue(r.proximaPergunta().contains("bloco 2 de 6") && r.proximaPergunta().contains("apresentação"));

        r.iniciar(Proposta.Tipo.ORCAMENTO);
        assertTrue(r.proximaPergunta().contains("bloco 1 de 4"));
    }

    @Test
    void camposEmVariasLinhasEApelidosSaoEntendidos() {
        RascunhoDoDocumento r = new RascunhoDoDocumento(new RelogioMovel());
        r.iniciar(Proposta.Tipo.ORCAMENTO);

        r.preencher("Cliente: Loja X\nAssunto: Reforma\nServiços:\nPintura | 2 salas | 400\nPiso | 30 m² | 55,50\nCor Principal: #fa0");
        r.preencher("mais itens: Limpeza | 1 | 200");
        RascunhoDoDocumento.Montagem m = r.montar("ORC-1", LocalDate.of(2026, 10, 18), Proposta.Parte.vazia());

        assertEquals(3, m.proposta().itens().size());
        assertEquals(80_000 + 166_500 + 20_000, m.proposta().subtotalEmCentavos());
        assertEquals("#FFAA00", m.estilo().corPrincipal());
        assertEquals(Estilo.Layout.A, m.estilo().layout());
        assertEquals(15, m.proposta().validadeEmDias());
    }

    @Test
    void rascunhoSoFicaAtivoPorUmTempoEMenosDepoisDeGerar() {
        RelogioMovel relogio = new RelogioMovel();
        RascunhoDoDocumento r = new RascunhoDoDocumento(relogio);
        assertFalse(r.ativo());

        r.iniciar(Proposta.Tipo.ORCAMENTO);
        relogio.passar(Duration.ofMinutes(20));
        assertTrue(r.ativo());
        relogio.passar(Duration.ofMinutes(6));
        assertFalse(r.ativo(), "passou de 25 minutos sem resposta");

        r.iniciar(Proposta.Tipo.ORCAMENTO);
        r.marcarComoGerado();
        relogio.passar(Duration.ofMinutes(9));
        assertTrue(r.ativo());
        relogio.passar(Duration.ofMinutes(2));
        assertFalse(r.ativo(), "depois de gerado, só 10 minutos para pedir outro visual");
    }

    @Test
    void coresPorNomeOuCodigo() {
        assertEquals("#15803D", Cores.hex("Verde"));
        assertEquals("#1E3A8A", Cores.hex("azul marinho"));
        assertEquals("#0E7490", Cores.hex("a cor azul-petróleo"));
        assertEquals("#112233", Cores.hex("112233"));
        assertEquals("#AABBCC", Cores.hex("#abc"));
        assertThrows(IllegalArgumentException.class, () -> Cores.hex("furta-cor"));
        assertEquals(Estilo.Layout.B, Estilo.Layout.de("layout b"));
        assertEquals(Estilo.Layout.C, Estilo.Layout.de("C, o colorido"));
        assertThrows(IllegalArgumentException.class, () -> Estilo.Layout.de("D"));
    }
}
