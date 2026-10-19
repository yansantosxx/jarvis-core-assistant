package com.jarvis.domain.pessoa;

import com.jarvis.domain.pessoa.ApoioDeTeste.RelogioMutavel;
import com.jarvis.domain.pessoa.ApoioDeTeste.RepositorioEmMemoria;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PapelDasPessoasTest {

    private final RelogioMutavel relogio = new RelogioMutavel(ApoioDeTeste.AGORA);
    private final RepositorioEmMemoria repositorio = new RepositorioEmMemoria();
    private final PessoaService servico = new PessoaService(repositorio, relogio, "Yan", false);

    private static Instant dia(int diaDoMes, String hora) {
        return Instant.parse("2026-10-" + String.format("%02d", diaDoMes) + "T" + hora + ":00Z");
    }

    @Test
    void papelAceitaSinonimosEVazioNaoMudaNada() {
        assertEquals(Papel.FIGURANTE, Papel.de("Figurante"));
        assertEquals(Papel.FIGURANTE, Papel.de("de passagem"));
        assertEquals(Papel.COADJUVANTE, Papel.de("secundário"));
        assertEquals(Papel.PRINCIPAL, Papel.de("importante"));
        assertNull(Papel.de(""));
        assertNull(Papel.de(null));
        assertNull(Papel.de("sei lá"));
    }

    @Test
    void quemEhCadastradoDeVerdadeEhCoadjuvanteEQuemSoApareceNumaAnotacaoEhFigurante() {
        Pessoa maria = servico.registrar("Maria", Relacao.FAMILIA, null, null).pessoa();
        Pessoa porteiro = servico.registrar("porteiro do prédio", null, null, null, Papel.FIGURANTE).pessoa();
        Pessoa carlos = servico.registrarCostume("Carlos", "liga aos domingos");

        assertEquals(Papel.COADJUVANTE, maria.papel());
        assertEquals(Papel.FIGURANTE, porteiro.papel());
        assertEquals(Papel.FIGURANTE, carlos.papel());
        assertEquals(Papel.PROTAGONISTA, servico.protagonista().papel());
    }

    @Test
    void papelInformadoMudaOExistenteMasOEmBrancoNao() {
        servico.registrar("Maria", Relacao.FAMILIA, null, null);

        assertEquals(Papel.PRINCIPAL, servico.registrar("Maria", null, null, null, Papel.PRINCIPAL).pessoa().papel());
        assertEquals(Papel.PRINCIPAL, servico.registrar("Maria", null, null, "faz mestrado", null).pessoa().papel());
        assertEquals(Papel.PROTAGONISTA, servico.registrar("eu", null, null, null, Papel.FIGURANTE).pessoa().papel(), "o protagonista nunca muda");
    }

    @Test
    void figurantePassaACoadjuvanteAoApareceTresVezesEmDoisDias() {
        servico.registrar("moça da padaria", null, null, null, Papel.FIGURANTE);
        servico.registrarInteracao("moça da padaria", "comprei pão", Tom.NEUTRO, "conversa", dia(12, "07:30"));
        servico.registrarInteracao("moça da padaria", "comprei pão", Tom.NEUTRO, "conversa", dia(12, "07:40"));
        assertEquals(Papel.FIGURANTE, servico.buscar("moça da padaria").orElseThrow().papel());
        servico.registrarInteracao("moça da padaria", "comprei pão", Tom.NEUTRO, "conversa", dia(12, "07:50"));
        assertEquals(Papel.FIGURANTE, servico.buscar("moça da padaria").orElseThrow().papel(), "três vezes, mas num dia só");

        servico.registrarInteracao("moça da padaria", "comprei pão", Tom.POSITIVO, "conversa", dia(13, "07:35"));

        assertEquals(Papel.COADJUVANTE, servico.buscar("moça da padaria").orElseThrow().papel());
    }

    @Test
    void figurantePassaACoadjuvanteAoAcumularTresDetalhes() {
        servico.registrarTraco("Seu Zé", "conversa sobre futebol");
        servico.registrarCostume("Seu Zé", "varre a calçada cedo");
        assertEquals(Papel.FIGURANTE, servico.buscar("Seu Zé").orElseThrow().papel());

        servico.registrarCostume("Seu Zé", "cumprimenta todo mundo");

        assertEquals(Papel.COADJUVANTE, servico.buscar("Seu Zé").orElseThrow().papel());
    }

    @Test
    void figurantesSeRenovamNoLimiteSaindoOMaisAntigo() {
        for (int i = 0; i < PessoaService.MAXIMO_DE_FIGURANTES; i++) {
            servico.registrarCostume("Figurante Numero" + i, "aparece de manhã");
            relogio.avancar(Duration.ofMinutes(1));
        }
        servico.registrar("Maria", Relacao.FAMILIA, null, null);
        assertEquals(PessoaService.MAXIMO_DE_FIGURANTES + 1, servico.listar().size());

        servico.registrarCostume("Figurante Novo", "aparece de tarde");

        assertTrue(servico.buscar("Figurante Numero0").isEmpty(), "o que não aparece há mais tempo saiu");
        assertTrue(servico.buscar("Figurante Novo").isPresent());
        assertTrue(servico.buscar("Maria").isPresent(), "coadjuvantes não são removidos");
        assertEquals(PessoaService.MAXIMO_DE_FIGURANTES + 1, servico.listar().size());
    }

    @Test
    void horarioTipicoMostraARotinaDeQuemApareceSempreNaMesmaHora() {
        servico.registrar("porteiro", null, null, null, Papel.FIGURANTE);
        for (int d : new int[]{1, 5, 8, 9, 13, 15}) {
            servico.registrarInteracao("porteiro", "bom dia", Tom.POSITIVO, "conversa", dia(d, "07:30"));
        }

        PessoaService.Dinamica dinamica = servico.dinamica(servico.buscar("porteiro").orElseThrow());

        assertEquals("em dias úteis, por volta das 6h às 9h (visto em 6 registros, em 6 dias diferentes)", dinamica.horarioTipico());
        assertTrue(servico.ficha(servico.buscar("porteiro").orElseThrow()).contains("Costuma aparecer em dias úteis, por volta das 6h às 9h (visto em 6 registros"));
    }

    @Test
    void tresRegistrosNoMesmoDiaNaoViramHabito() {
        servico.registrar("avó", Relacao.FAMILIA, null, null);
        for (String hora : new String[]{"15:10", "16:00", "17:30"}) {
            servico.registrarInteracao("avó", "visita", Tom.POSITIVO, "conversa", dia(11, hora));
        }
        assertNull(servico.dinamica(servico.buscar("avó").orElseThrow()).horarioTipico(), "um dia só não é rotina");
    }

    @Test
    void habitoSoComHistoricoLongoEDiasDiferentes() {
        servico.registrar("vizinho", null, null, null, Papel.FIGURANTE);
        // 6 registros mas em só 5 dias seguidos: falta tempo de histórico
        for (int d : new int[]{5, 6, 7, 8, 9, 9}) {
            servico.registrarInteracao("vizinho", "bom dia", Tom.NEUTRO, "conversa", dia(d, "07:30"));
        }
        assertNull(servico.dinamica(servico.buscar("vizinho").orElseThrow()).horarioTipico(), "menos de 14 dias de histórico");
    }

    @Test
    void semPadraoOuComPoucosDadosNaoInventaHorario() {
        servico.registrar("Ana", Relacao.AMIGO, null, null);
        servico.registrarInteracao("Ana", "papo rápido", Tom.NEUTRO, "conversa", dia(12, "07:30"));
        servico.registrarInteracao("Ana", "papo rápido", Tom.NEUTRO, "conversa", dia(13, "13:30"));
        assertNull(servico.dinamica(servico.buscar("Ana").orElseThrow()).horarioTipico(), "só duas ocorrências");

        servico.registrarInteracao("Ana", "papo rápido", Tom.NEUTRO, "conversa", dia(17, "22:30"));
        servico.registrarInteracao("Ana", "papo rápido", Tom.NEUTRO, "conversa", dia(14, "16:30"));
        // espalhado por faixas e dias: sem padrão claro
        String horario = servico.dinamica(servico.buscar("Ana").orElseThrow()).horarioTipico();
        assertTrue(horario == null || !horario.contains("por volta"), String.valueOf(horario));
    }

    @Test
    void panoramaPoeFigurantesEmUmaLinhaComSeusHorarios() {
        servico.registrar("Maria", Relacao.FAMILIA, Arquetipo.CUIDADOR, null);
        servico.registrar("porteiro", null, null, null, Papel.FIGURANTE);
        for (String hora : new String[]{"07:30", "07:40", "07:50"}) {
            servico.registrarInteracao("porteiro", "bom dia", Tom.POSITIVO, "conversa", dia(12, hora));
        }
        servico.registrar("moça da padaria", null, null, null, Papel.FIGURANTE);
        servico.registrar("principal", Relacao.AMIGO, null, null, Papel.PRINCIPAL);

        String panorama = servico.panorama(3000);

        assertTrue(panorama.contains("- principal (Amigo(a), personagem principal)"), panorama);
        assertTrue(panorama.contains("- Figurantes (pessoas de passagem): "), panorama);
        assertEquals(1, panorama.split("Figurantes").length - 1);
        assertFalse(panorama.contains("- porteiro ("), "figurante não ganha linha própria");
    }

    @Test
    void figuranteNaoRecebePerguntaMasCoadjuvanteMuitoPresenteSimEPerguntaSePrincipal() {
        servico.protagonista();
        servico.definirMeuArquetipo(Arquetipo.HEROI);
        servico.registrar("moça da padaria", null, null, null, Papel.FIGURANTE);
        servico.registrarInteracao("moça da padaria", "comprei pão", Tom.NEUTRO, "conversa", dia(12, "07:30"));
        servico.registrar("Bia", Relacao.AMIGO, Arquetipo.AMANTE, "viaja muito");
        for (int i = 0; i < PessoaService.INTERACOES_PARA_PERGUNTAR_SE_E_PRINCIPAL; i++) {
            servico.registrarInteracao("Bia", "papo " + i + " longo", Tom.POSITIVO, "conversa", dia(1 + i, "19:00"));
        }

        var chaves = servico.perguntas().stream().map(Pergunta::chave).toList();

        assertTrue(chaves.contains("pessoa:PES-002:papel"), chaves.toString());
        assertTrue(chaves.stream().noneMatch(c -> c.startsWith("pessoa:PES-001:")), "figurante não é perguntado");

        servico.registrar("Bia", null, null, null, Papel.PRINCIPAL);
        assertFalse(servico.perguntas().stream().anyMatch(p -> p.chave().equals("pessoa:PES-002:papel")));
    }
}
