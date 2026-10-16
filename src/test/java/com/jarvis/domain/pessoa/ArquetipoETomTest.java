package com.jarvis.domain.pessoa;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArquetipoETomTest {

    @Test
    void arquetipoAceitaAcentoGeneroEPalavrasParecidas() {
        assertEquals(Arquetipo.HEROI, Arquetipo.de("Herói"));
        assertEquals(Arquetipo.HEROI, Arquetipo.de("heroi"));
        assertEquals(Arquetipo.SABIO, Arquetipo.de("SÁBIO"));
        assertEquals(Arquetipo.CUIDADOR, Arquetipo.de("cuidadora"));
        assertEquals(Arquetipo.FORA_DA_LEI, Arquetipo.de("fora da lei"));
        assertEquals(Arquetipo.FORA_DA_LEI, Arquetipo.de("FORA_DA_LEI"));
        assertEquals(Arquetipo.BOBO_DA_CORTE, Arquetipo.de("bobo da corte"));
        assertEquals(Arquetipo.PESSOA_COMUM, Arquetipo.de("pessoa comum"));
        assertEquals(Arquetipo.INDEFINIDO, Arquetipo.de("alienígena"));
        assertEquals(Arquetipo.INDEFINIDO, Arquetipo.de(null));
        assertEquals(Arquetipo.INDEFINIDO, Arquetipo.de("  "));
    }

    @Test
    void opcoesListamOsDozeSemOIndefinido() {
        String opcoes = Arquetipo.opcoes();
        assertTrue(opcoes.contains("Herói") && opcoes.contains("Pessoa comum"));
        assertFalse(opcoes.contains("Indefinido"));
        assertEquals(12, opcoes.split(", ").length);
    }

    @Test
    void sugereArquetipoSoComPelomenosDuasPistasEVencedorClaro() {
        assertEquals(Arquetipo.CUIDADOR, Arquetipo.sugerir("cuida de todos e ajuda sempre").orElseThrow());
        assertEquals(Arquetipo.SABIO, Arquetipo.sugerir("estuda muito, é analítica e dá conselho").orElseThrow());
        assertTrue(Arquetipo.sugerir("ajuda").isEmpty(), "uma pista só não basta");
        assertTrue(Arquetipo.sugerir("gosta de pizza").isEmpty());
        assertTrue(Arquetipo.sugerir("").isEmpty());
    }

    @Test
    void relacaoAceitaPapelPorSinonimoEFrases() {
        assertEquals(Relacao.FAMILIA, Relacao.de("minha mãe"));
        assertEquals(Relacao.FAMILIA, Relacao.de("irmão"));
        assertEquals(Relacao.PARCEIRO, Relacao.de("namorada"));
        assertEquals(Relacao.AMIGO, Relacao.de("Amiga"));
        assertEquals(Relacao.CHEFE, Relacao.de("gerente"));
        assertEquals(Relacao.COLEGA, Relacao.de("colega de trabalho"));
        assertEquals(Relacao.INDEFINIDA, Relacao.de("sei lá"));
        assertEquals(Relacao.INDEFINIDA, Relacao.de(null));
    }

    @Test
    void tomEntendeSinonimosEUsaNeutroNaDuvida() {
        assertEquals(Tom.POSITIVO, Tom.de("positivo"));
        assertEquals(Tom.POSITIVO, Tom.de("Ótima"));
        assertEquals(Tom.TENSO, Tom.de("tenso"));
        assertEquals(Tom.TENSO, Tom.de("discussão"));
        assertEquals(Tom.NEUTRO, Tom.de("normal"));
        assertEquals(Tom.NEUTRO, Tom.de(null));
    }

    @Test
    void filtroDeDadosSensiveisPegaTermosDeTerceiros() {
        assertTrue(FiltroDeDadosSensiveis.contem("Ela está com depressão"));
        assertTrue(FiltroDeDadosSensiveis.contem("faz tratamento médico"));
        assertTrue(FiltroDeDadosSensiveis.contem("vai à igreja aos domingos"));
        assertTrue(FiltroDeDadosSensiveis.contem("é gay"));
        assertTrue(FiltroDeDadosSensiveis.contem("vota em outro partido"));
        assertEquals("depressao", FiltroDeDadosSensiveis.encontrar("tem DEPRESSÃO").orElseThrow());
        assertFalse(FiltroDeDadosSensiveis.contem("gosta de futebol e liga domingo à noite"));
        assertFalse(FiltroDeDadosSensiveis.contem("trabalha com agilidade"));
        assertFalse(FiltroDeDadosSensiveis.contem(""));
        assertFalse(FiltroDeDadosSensiveis.contem(null));
    }
}
