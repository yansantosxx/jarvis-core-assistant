package com.jarvis.infrastructure.tool;

import com.jarvis.domain.documento.Proposta;
import com.jarvis.domain.documento.RascunhoDoDocumento;
import com.jarvis.infrastructure.documento.ServicoDeDocumentos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TenenteDocumentosToolsTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-10-18T22:31:00-03:00"), ZoneId.of("America/Sao_Paulo"));

    private static TenenteDocumentosTools ferramenta(Path pasta, String emissor) {
        return new TenenteDocumentosTools(new ServicoDeDocumentos(pasta, RELOGIO), new RascunhoDoDocumento(RELOGIO), new Proposta.Parte(emissor, "", "", ""));
    }

    private static long pdfs(Path pasta) throws Exception {
        try (var arquivos = Files.list(pasta)) {
            return arquivos.filter(a -> a.getFileName().toString().endsWith(".pdf")).count();
        }
    }

    @Test
    void entrevistaEmBlocosAteGerarOPdfComLayoutECor(@TempDir Path pasta) throws Exception {
        TenenteDocumentosTools t = ferramenta(pasta, "Estúdio Exemplo");

        String inicio = t.iniciarDocumento("orçamento");
        assertTrue(inicio.contains("bloco 1 de 4"), inicio);
        assertTrue(inicio.contains("nome do cliente"), inicio);

        String depoisDoCliente = t.preencherDocumento("cliente: Padaria Pão & Prosa\ncontato: (19) 98888-7777\ntitulo: Logotipo e cardápio");
        assertTrue(depoisDoCliente.contains("Anotado: cliente, contato, titulo"), depoisDoCliente);
        assertTrue(depoisDoCliente.contains("bloco 2 de 4") && depoisDoCliente.contains("itens"), depoisDoCliente);

        String depoisDosItens = t.preencherDocumento("itens:\nLogotipo | 1 | 850,00\nCardápio digital | 1 | 600,00\ndesconto: 50");
        assertTrue(depoisDosItens.contains("bloco 3 de 4"), depoisDosItens);

        assertTrue(depoisDosItens.contains("prazo") && depoisDosItens.contains("pagamento"), depoisDosItens);
        String condicoes = t.preencherDocumento("prazo: 10 dias úteis\npagamento: 50% + 50%\nvalidade: 7 dias\nobservacoes: pular");
        assertTrue(condicoes.contains("bloco 4 de 4") && condicoes.contains("A, Clássico") && condicoes.contains("C, Faixa colorida"), condicoes);

        String visual = t.preencherDocumento("layout: C\ncor: verde");
        assertTrue(visual.contains("PRÓXIMA PERGUNTA (bloco 4 de 4)") && visual.contains("corDosCampos"), visual);
        String pronto = t.preencherDocumento("cor dos campos: grafite");
        assertTrue(pronto.startsWith("Anotado: corDosCampos") && pronto.contains("PRONTO"), pronto);

        assertEquals(0, pdfs(pasta));
        String gerado = t.gerarDocumento();
        assertTrue(gerado.contains("R$ 1.400,00") && gerado.contains("desconto de R$ 50,00") && gerado.contains("Layout C") && gerado.contains("#15803D"), gerado);
        assertEquals(1, pdfs(pasta));

        t.preencherDocumento("layout: B\ncor: roxo");
        t.gerarDocumento();
        assertEquals(2, pdfs(pasta), "refazer com outro visual gera outro arquivo, sem sobrescrever");
    }

    @Test
    void naoGeraSemOsDadosObrigatoriosEExplicaOQueFalta(@TempDir Path pasta) throws Exception {
        TenenteDocumentosTools t = ferramenta(pasta, "X");
        t.iniciarDocumento("proposta");
        t.preencherDocumento("cliente: Clínica Vida");

        String resposta = t.gerarDocumento();

        assertTrue(resposta.contains("Ainda falta informar: titulo, itens"), resposta);
        assertEquals(0, pdfs(pasta));
    }

    @Test
    void respostaRuimNaoEAnotadaEOModeloRecebeOMotivo(@TempDir Path pasta) {
        TenenteDocumentosTools t = ferramenta(pasta, "X");
        t.iniciarDocumento("orcamento");

        String r = t.preencherDocumento("itens: Só descrição sem valor\nlayout: Z\ncor: xyzzy");

        assertTrue(r.contains("NÃO ANOTADO"), r);
        assertTrue(r.contains("sem valor") && r.contains("Escolha A, B ou C") && r.contains("Não conheço a cor"), r);
        assertFalse(r.contains("Anotado:"), r);
    }

    @Test
    void semIniciarOModeloRecebeUmaOrientacaoEAvisaSemNomeDaEmpresa(@TempDir Path pasta) {
        assertTrue(ferramenta(pasta, "X").preencherDocumento("cliente: A").contains("iniciarDocumento"));

        TenenteDocumentosTools semNome = ferramenta(pasta, "");
        semNome.iniciarDocumento("orcamento");
        semNome.preencherDocumento("cliente: A\ntitulo: B\nitens: C | 1 | 10,00");
        assertTrue(semNome.gerarDocumento().contains("jarvis.documentos.emissor.nome"));
    }
}
