package com.jarvis.domain.seguranca;

import com.jarvis.domain.general.Grupo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PorteiroDeConteudoExternoTest {

    @BeforeEach
    void abrir() {
        PorteiroDeConteudoExterno.novaMensagem();
    }

    @AfterEach
    void fechar() {
        PorteiroDeConteudoExterno.encerrar();
    }

    @Test
    void foraDeUmaMensagemNadaEhMarcado() {
        PorteiroDeConteudoExterno.encerrar();
        PorteiroDeConteudoExterno.depoisDe("lerPaginaDaWeb");

        assertFalse(PorteiroDeConteudoExterno.contaminada());
        assertNull(PorteiroDeConteudoExterno.barrar("executarPython"));
    }

    @Test
    void mensagemLimpaNaoTrancaNada() {
        assertFalse(PorteiroDeConteudoExterno.contaminada());
        assertNull(PorteiroDeConteudoExterno.barrar("executarPython"));
        assertNull(PorteiroDeConteudoExterno.barrar("moverArquivo"));
    }

    @Test
    void lerDaWebOuDeArquivoTrancaAsAcoesPerigosasDaMesmaMensagem() {
        PorteiroDeConteudoExterno.depoisDe("lerPaginaDaWeb");

        assertTrue(PorteiroDeConteudoExterno.contaminada());
        String aviso = PorteiroDeConteudoExterno.barrar("executarComando");
        assertNotNull(aviso);
        assertTrue(aviso.contains("BLOQUEADO") && aviso.contains("a internet") && aviso.contains("confirm"), aviso);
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
    void novaMensagemDoUsuarioLiberaAConfirmacao() {
        PorteiroDeConteudoExterno.depoisDe("lerArquivo");
        assertNotNull(PorteiroDeConteudoExterno.barrar("executarPython"));

        PorteiroDeConteudoExterno.novaMensagem();

        assertNull(PorteiroDeConteudoExterno.barrar("executarPython"));
    }

    @Test
    void ferramentaQueNaoLeNadaDeFora() {
        PorteiroDeConteudoExterno.depoisDe("criarLembrete");
        PorteiroDeConteudoExterno.depoisDe("listarArquivos");

        assertFalse(PorteiroDeConteudoExterno.contaminada());
    }

    @Test
    void guardaSoAPrimeiraOrigem() {
        PorteiroDeConteudoExterno.marcar("a pesquisa na web");
        PorteiroDeConteudoExterno.depoisDe("lerArquivo");

        assertTrue(PorteiroDeConteudoExterno.barrar("executarPython").contains("a pesquisa na web"));
    }

    @Test
    void pontesExternasSaemDosGruposSoDepoisDeLerConteudoDeFora() {
        Set<Grupo> pedido = EnumSet.of(Grupo.WEB, Grupo.EXTERNO, Grupo.AGENDA);

        assertEquals(pedido, PorteiroDeConteudoExterno.filtrar(pedido));

        PorteiroDeConteudoExterno.marcar("a pesquisa na web");

        assertEquals(EnumSet.of(Grupo.WEB, Grupo.AGENDA), PorteiroDeConteudoExterno.filtrar(pedido));
        assertEquals(EnumSet.of(Grupo.AGENDA), PorteiroDeConteudoExterno.filtrar(EnumSet.of(Grupo.AGENDA)));
        assertTrue(pedido.contains(Grupo.EXTERNO), "o conjunto original não pode ser alterado");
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
