package com.jarvis.domain.texto;

import com.jarvis.application.service.TextoParaFala;
import com.jarvis.domain.aprendizado.AnaliseDeAprendizado;
import com.jarvis.domain.aprendizado.Evento;
import com.jarvis.domain.aprendizado.RegistroDeAprendizado;
import com.jarvis.domain.texto.TabelasDeTexto.Prosa;
import com.jarvis.domain.texto.TabelasDeTexto.Tabela;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TabelasDeTextoTest {

    private static final String TEXTO = "Preços de hoje:\n| Item | Valor |\n|---|---|\n| Café | 8 |\n| Pão | 5 |\nFim.";

    @Test
    void separaProsaETabela() {
        var blocos = TabelasDeTexto.dividir(TEXTO);
        assertEquals(3, blocos.size());
        assertEquals("Preços de hoje:", ((Prosa) blocos.get(0)).texto());
        Tabela t = (Tabela) blocos.get(1);
        assertEquals(List.of("Item", "Valor"), t.cabecalho());
        assertEquals(List.of(List.of("Café", "8"), List.of("Pão", "5")), t.linhas());
        assertEquals("Fim.", ((Prosa) blocos.get(2)).texto());
    }

    @Test
    void linhaComBarraSemSeparadorNaoViraTabela() {
        assertFalse(TabelasDeTexto.temTabela("use a opção | assim | ou assim"));
        assertFalse(TabelasDeTexto.temTabela("| só uma linha |"));
        assertFalse(TabelasDeTexto.temTabela(null));
    }

    @Test
    void completaEAparaCelulas() {
        Tabela t = (Tabela) TabelasDeTexto.dividir("| a | b |\n|---|---|\n| 1 |\n| 1 | 2 | 3 |").get(0);
        assertEquals(List.of("1", ""), t.linhas().get(0));
        assertEquals(List.of("1", "2"), t.linhas().get(1));
    }

    @Test
    void aVozFicaSoComOTextoEmVolta() {
        assertEquals("Preços de hoje:\nFim.", TabelasDeTexto.semTabelas(TEXTO));
        assertFalse(TextoParaFala.limpar(TEXTO).contains("Café"));
    }

    @Test
    void relatoriosDeAprendizadoTrazemTabelaParaATela() {
        Instant agora = Instant.parse("2026-10-19T02:13:00Z");
        var a = new AnaliseDeAprendizado(List.of(new RegistroDeAprendizado.Registro(agora.minusSeconds(60), Evento.PESSOA_DETALHE)),
                agora, ZoneId.of("America/Sao_Paulo"));
        String relatorio = a.relatorio(AnaliseDeAprendizado.Janela.HORA);
        assertTrue(TabelasDeTexto.temTabela(relatorio), relatorio);
        assertTrue(relatorio.contains("| Hoje até agora |"), relatorio);
        String vale = a.valeAPenaContinuar(0);
        assertTrue(vale.contains("| NOTA |") && vale.contains("| Volume |"), vale);
        Tabela t = (Tabela) TabelasDeTexto.dividir(vale).stream().filter(b -> b instanceof Tabela).findFirst().orElseThrow();
        assertEquals(5, t.linhas().size());
    }
}
