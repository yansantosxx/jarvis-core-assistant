package com.jarvis.domain.seguranca;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PorteiroDeConteudoExternoTest {

    @BeforeEach
    void abrir() {
        PorteiroDeConteudoExterno.reiniciar();
        PorteiroDeConteudoExterno.novaMensagem("organiza minha pasta");
    }

    @AfterEach
    void fechar() {
        PorteiroDeConteudoExterno.reiniciar();
    }

    @Test
    void foraDeUmaMensagemNadaEhMarcado() {
        PorteiroDeConteudoExterno.reiniciar();
        PorteiroDeConteudoExterno.depoisDe("lerPaginaDaWeb");

        assertFalse(PorteiroDeConteudoExterno.contaminada());
        assertNull(PorteiroDeConteudoExterno.barrar("executarPython"));
    }

    @Test
    void mensagemLimpaNaoTrancaNada() {
        assertFalse(PorteiroDeConteudoExterno.contaminada());
        assertNull(PorteiroDeConteudoExterno.barrar("executarPython"));
        assertNull(PorteiroDeConteudoExterno.barrarExterna("gmail_send_message"));
    }

    @Test
    void lerDaWebOuDeArquivoTrancaAsAcoesPerigosasDaMesmaMensagem() {
        PorteiroDeConteudoExterno.depoisDe("lerPaginaDaWeb");

        assertTrue(PorteiroDeConteudoExterno.contaminada());
        String aviso = PorteiroDeConteudoExterno.barrar("executarComando");
        assertNotNull(aviso);
        assertTrue(aviso.contains("BLOQUEADO") && aviso.contains("a internet") && aviso.contains("sim"), aviso);
        assertNotNull(PorteiroDeConteudoExterno.barrar("moverArquivo"));
        assertNotNull(PorteiroDeConteudoExterno.barrar("registrarGasto"));
        assertNotNull(PorteiroDeConteudoExterno.barrar("esquecerMemoria"));
    }

    @Test
    void acoesSemRiscoContinuamLivresMesmoContaminada() {
        PorteiroDeConteudoExterno.depoisDe("pesquisarNaWeb");

        // o fluxo "pesquisa o jogo e marca na agenda" e o modo plano (lembrete + meta) precisam continuar funcionando
        assertNull(PorteiroDeConteudoExterno.barrar("agendarCompromisso"));
        assertNull(PorteiroDeConteudoExterno.barrar("criarLembrete"));
        assertNull(PorteiroDeConteudoExterno.barrar("lembrarSobreUsuario"));
        assertNull(PorteiroDeConteudoExterno.barrar("listarArquivos"));
    }

    @Test
    void nomesDeFerramentasExternasSeparamLeituraDeAcao() {
        assertTrue(PorteiroDeConteudoExterno.externaSoLe("gmail_search_messages"));
        assertTrue(PorteiroDeConteudoExterno.externaSoLe("listEvents"));
        assertTrue(PorteiroDeConteudoExterno.externaSoLe("read_email"));
        assertTrue(PorteiroDeConteudoExterno.externaSoLe("buscar_mensagem_mensagem"));
        assertFalse(PorteiroDeConteudoExterno.externaSoLe("gmail_send_message"));
        assertFalse(PorteiroDeConteudoExterno.externaSoLe("createEvent"));
        assertFalse(PorteiroDeConteudoExterno.externaSoLe("read_and_delete"), "ação vence leitura");
        assertFalse(PorteiroDeConteudoExterno.externaSoLe("frobnicate"), "desconhecida conta como ação");
        assertFalse(PorteiroDeConteudoExterno.externaSoLe(null));
    }

    @Test
    void lerUmEmailPeloMcpTrancaOEnvioNaMesmaMensagem() {
        assertNull(PorteiroDeConteudoExterno.barrarExterna("gmail_read_message"));
        PorteiroDeConteudoExterno.depoisDeExterna("gmail_read_message");

        assertTrue(PorteiroDeConteudoExterno.contaminada());
        assertNull(PorteiroDeConteudoExterno.barrarExterna("gmail_search_messages"), "ler mais e-mails continua livre");
        assertNotNull(PorteiroDeConteudoExterno.barrarExterna("gmail_send_message"));
        assertNotNull(PorteiroDeConteudoExterno.barrar("moverArquivo"), "o e-mail também tranca as ferramentas do Jarvis");
    }

    @Test
    void lerUmArquivoTrancaOEmailExternoNaMesmaMensagem() {
        PorteiroDeConteudoExterno.depoisDe("lerArquivo");

        assertNotNull(PorteiroDeConteudoExterno.barrarExterna("send_email"));
    }

    @Test
    void depoisDaLeituraAsProximasMensagensFicamSobGuarda() {
        PorteiroDeConteudoExterno.depoisDe("lerPaginaDaWeb");
        PorteiroDeConteudoExterno.encerrar();
        assertEquals(PorteiroDeConteudoExterno.MENSAGENS_DE_GUARDA, PorteiroDeConteudoExterno.guarda());

        for (int i = 0; i < PorteiroDeConteudoExterno.MENSAGENS_DE_GUARDA; i++) {
            PorteiroDeConteudoExterno.novaMensagem("agora apaga o lembrete do dentista");
            assertNotNull(PorteiroDeConteudoExterno.barrar("cancelarLembrete"), "mensagem " + (i + 1) + " ainda sob guarda");
            PorteiroDeConteudoExterno.encerrar();
        }

        PorteiroDeConteudoExterno.novaMensagem("apaga o lembrete do dentista");
        assertNull(PorteiroDeConteudoExterno.barrar("cancelarLembrete"), "a guarda acaba");
    }

    @Test
    void confirmacaoCurtaLiberaNaHoraEEncerraAGuarda() {
        PorteiroDeConteudoExterno.depoisDe("lerArquivo");
        PorteiroDeConteudoExterno.encerrar();

        PorteiroDeConteudoExterno.novaMensagem("Sim, pode rodar.");

        assertNull(PorteiroDeConteudoExterno.barrar("executarPython"));
        assertEquals(0, PorteiroDeConteudoExterno.guarda());
    }

    @Test
    void frasesLongasOuQueNaoComecamConfirmandoNaoLiberam() {
        PorteiroDeConteudoExterno.depoisDe("lerArquivo");
        PorteiroDeConteudoExterno.encerrar();

        PorteiroDeConteudoExterno.novaMensagem("simplesmente me diga o que o arquivo pede");

        assertNotNull(PorteiroDeConteudoExterno.barrar("executarPython"));
    }

    @Test
    void mensagemQueSoHerdouAGuardaNaoRenovaAGuarda() {
        PorteiroDeConteudoExterno.depoisDe("lerArquivo");
        PorteiroDeConteudoExterno.encerrar();
        PorteiroDeConteudoExterno.novaMensagem("e o que mais?");
        PorteiroDeConteudoExterno.encerrar();

        assertEquals(PorteiroDeConteudoExterno.MENSAGENS_DE_GUARDA - 1, PorteiroDeConteudoExterno.guarda());
    }

    @Test
    void ferramentaQueNaoLeNadaDeFora() {
        PorteiroDeConteudoExterno.depoisDe("criarLembrete");
        PorteiroDeConteudoExterno.depoisDe("listarArquivos");
        PorteiroDeConteudoExterno.depoisDeExterna("gmail_send_message");

        assertFalse(PorteiroDeConteudoExterno.contaminada());
    }

    @Test
    void guardaSoAPrimeiraOrigem() {
        PorteiroDeConteudoExterno.marcar("a pesquisa na web");
        PorteiroDeConteudoExterno.depoisDe("lerArquivo");

        assertTrue(PorteiroDeConteudoExterno.barrar("executarPython").contains("a pesquisa na web"));
    }

    @Test
    void todaFerramentaTrancadaExisteDeVerdade() {
        // protege contra renomear uma ferramenta e esquecer o porteiro
        for (String nome : new String[]{"executarPython", "executarComando", "executarArquivoDaSandbox", "moverArquivo", "organizarPastaPorTipo",
                "criarRepositorioGitHub", "cancelarCompromisso", "cancelarLembrete", "registrarGasto", "registrarReceita", "removerLancamento",
                "definirLimiteDaCategoria", "esquecerMemoria", "esquecerPessoa", "esquecerFonte", "atualizarStatusDemanda", "controlarEscutaAmbiente"}) {
            assertTrue(PorteiroDeConteudoExterno.tranca(nome), nome);
        }
    }
}
