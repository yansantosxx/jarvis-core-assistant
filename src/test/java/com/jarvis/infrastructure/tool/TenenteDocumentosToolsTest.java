package com.jarvis.infrastructure.tool;

import com.jarvis.domain.documento.Proposta;
import com.jarvis.infrastructure.documento.ServicoDeDocumentos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TenenteDocumentosToolsTest {

    private static TenenteDocumentosTools ferramenta(Path pasta, String emissor) {
        return new TenenteDocumentosTools(new ServicoDeDocumentos(pasta,
                Clock.fixed(Instant.parse("2026-10-18T22:31:00-03:00"), ZoneId.of("America/Sao_Paulo"))),
                new Proposta.Parte(emissor, "", "", ""));
    }

    @Test
    void geraOrcamentoESalvaOPdfNaPasta(@TempDir Path pasta) throws Exception {
        String resposta = ferramenta(pasta, "Estúdio Exemplo").gerarOrcamento("Padaria Pão & Prosa", "(19) 98888-7777", "Logotipo e cardápio",
                "Logotipo | 1 | 850,00\nCardápio | 1 | 600,00", "50", "10 dias úteis", "50% + 50%", "", "");

        assertTrue(resposta.contains("R$ 1.400,00"), resposta);
        assertTrue(resposta.contains("desconto de R$ 50,00"), resposta);
        assertTrue(resposta.contains("Válido até 2/11/2026"), resposta);
        try (var arquivos = Files.list(pasta)) {
            assertEquals(1, arquivos.filter(a -> a.getFileName().toString().endsWith(".pdf")).count());
        }
    }

    @Test
    void avisaQuandoONomeDaEmpresaNaoEstaConfigurado(@TempDir Path pasta) {
        String resposta = ferramenta(pasta, "").gerarPropostaComercial("Cliente", "", "Site", "Um site novo.", "Home\nContato",
                "Site | 1 | 5000", "Design | 1 semana | Telas", "", "30 dias", "", "", "");

        assertTrue(resposta.contains("jarvis.documentos.emissor.nome"), resposta);
    }

    @Test
    void erroDeDadosViraMensagemParaOModeloExplicar(@TempDir Path pasta) {
        String resposta = ferramenta(pasta, "X").gerarOrcamento("Cliente", "", "Título", "Item sem valor", "", "", "", "", "");

        assertTrue(resposta.contains("sem valor"), resposta);
    }
}
