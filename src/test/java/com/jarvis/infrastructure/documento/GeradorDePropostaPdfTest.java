package com.jarvis.infrastructure.documento;

import com.jarvis.domain.documento.LeitorDeCampos;
import com.jarvis.domain.documento.Proposta;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.InflaterInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeradorDePropostaPdfTest {

    private static Proposta proposta(int itens, String cliente) {
        StringBuilder texto = new StringBuilder();
        for (int i = 1; i <= itens; i++) {
            texto.append("Serviço número ").append(i).append(" com uma descrição razoavelmente longa para forçar a quebra de linha na tabela | ").append(i).append(" | 100,00\n");
        }
        return new Proposta(Proposta.Tipo.PROPOSTA, "PROP-1", LocalDate.of(2026, 10, 18), 15,
                new Proposta.Parte("Estúdio Exemplo", "CNPJ 00.000.000/0001-00", "contato@exemplo.com", ""),
                new Proposta.Parte(cliente, "", "", ""), "Projeto de teste", "Apresentação do projeto.", List.of("Primeiro ponto", "Segundo ponto"),
                LeitorDeCampos.itens(texto.toString()), 1_000, LeitorDeCampos.etapas("Início | 1 semana | Começar"), "30 dias", "À vista", List.of("Uma observação"));
    }

    /** Descomprime os fluxos de conteúdo do PDF e junta o texto desenhado. */
    private static String textoDoPdf(byte[] pdf) throws Exception {
        String bruto = new String(pdf, StandardCharsets.ISO_8859_1);
        Matcher m = Pattern.compile("stream\n(.*?)\nendstream", Pattern.DOTALL).matcher(bruto);
        StringBuilder tudo = new StringBuilder();
        while (m.find()) {
            byte[] comprimido = m.group(1).getBytes(StandardCharsets.ISO_8859_1);
            ByteArrayOutputStream saida = new ByteArrayOutputStream();
            try (InflaterInputStream in = new InflaterInputStream(new ByteArrayInputStream(comprimido))) {
                in.transferTo(saida);
            }
            tudo.append(new String(saida.toByteArray(), MetricasHelvetica.WINDOWS_1252)).append('\n');
        }
        return tudo.toString();
    }

    @Test
    void geraUmPdfValidoComOsDadosDoDocumento() throws Exception {
        byte[] pdf = GeradorDePropostaPdf.gerar(proposta(3, "Clínica Vida"));
        String bruto = new String(pdf, StandardCharsets.ISO_8859_1);

        assertTrue(bruto.startsWith("%PDF-1.4"));
        assertTrue(bruto.trim().endsWith("%%EOF"));
        assertTrue(bruto.contains("/Count "), "tem a lista de páginas");
        String texto = textoDoPdf(pdf);
        assertTrue(texto.contains("(R$ 590,00)"), "o total (600 menos 10 de desconto) aparece no documento");
        assertTrue(texto.contains("(Cl\\355nica Vida)"), "acentos saem em WinAnsi: " + texto.substring(0, Math.min(400, texto.length())));
    }

    @Test
    void oTotalDoPdfEoSubtotalMenosODesconto() throws Exception {
        String texto = textoDoPdf(GeradorDePropostaPdf.gerar(proposta(2, "Cliente")));

        assertTrue(texto.contains("(R$ 300,00)"), "subtotal 100 + 200");
        assertTrue(texto.contains("(R$ 290,00)"), "total com R$ 10,00 de desconto");
    }

    @Test
    void muitosItensViramVariasPaginasComCabecalhoERodape() throws Exception {
        byte[] pdf = GeradorDePropostaPdf.gerar(proposta(40, "Cliente Grande"));
        String bruto = new String(pdf, StandardCharsets.ISO_8859_1);
        Matcher m = Pattern.compile("/Count (\\d+)").matcher(bruto);
        assertTrue(m.find());
        int paginas = Integer.parseInt(m.group(1));

        assertTrue(paginas >= 3, "40 itens precisam de várias páginas, saíram " + paginas);
        String texto = textoDoPdf(pdf);
        assertTrue(texto.contains("(P\\341gina " + paginas + " de " + paginas + ")"));
        assertTrue(texto.contains("Servi\\347o n\\372mero 40"), "o último item não foi cortado");
    }

    @Test
    void textoComCaracteresForaDoWinAnsiNaoQuebraOArquivo() throws Exception {
        byte[] pdf = GeradorDePropostaPdf.gerar(proposta(1, "Cliente 日本 (matriz) \\ filial"));

        assertTrue(new String(pdf, StandardCharsets.ISO_8859_1).startsWith("%PDF"));
        assertTrue(textoDoPdf(pdf).contains("Cliente ?? \\(matriz\\) \\\\ filial"));
    }

    @Test
    void palavraGiganteEPartidaParaCabeNaLargura() {
        PdfBasico pdf = new PdfBasico();
        List<String> linhas = pdf.quebrar("x".repeat(400), PdfBasico.Fonte.REGULAR, 10, 100);

        assertTrue(linhas.size() > 1);
        assertTrue(linhas.stream().allMatch(l -> pdf.largura(l, PdfBasico.Fonte.REGULAR, 10) <= 100.01));
    }

    @Test
    void medeALarguraComAsMetricasDaHelvetica() {
        PdfBasico pdf = new PdfBasico();

        assertEquals(10 * 0.667, pdf.largura("A", PdfBasico.Fonte.REGULAR, 10), 0.001);
        assertEquals(10 * 0.722, pdf.largura("A", PdfBasico.Fonte.NEGRITO, 10), 0.001);
        assertEquals(10 * 0.5, pdf.largura("ç", PdfBasico.Fonte.REGULAR, 10), 0.001);
    }

    @Test
    void salvaNaPastaSemNuncaSobrescrever(@TempDir Path pasta) throws Exception {
        ServicoDeDocumentos servico = new ServicoDeDocumentos(pasta.resolve("Downloads"),
                Clock.fixed(Instant.parse("2026-10-18T22:31:00-03:00"), ZoneId.of("America/Sao_Paulo")));
        Proposta p = proposta(2, "Padaria: Pão/Prosa?");

        Path primeiro = servico.salvar(p);
        Path segundo = servico.salvar(p);

        assertNotEquals(primeiro, segundo);
        assertTrue(Files.size(primeiro) > 1000);
        assertEquals("Proposta comercial - Padaria Pão Prosa - 2026-10-18.pdf", primeiro.getFileName().toString());
        assertEquals("Proposta comercial - Padaria Pão Prosa - 2026-10-18 (2).pdf", segundo.getFileName().toString());
        assertEquals("PROP-20261018-2231", servico.proximoNumero(Proposta.Tipo.PROPOSTA));
        assertEquals("cliente", ServicoDeDocumentos.nomeSeguro("  ???  "));
    }
}
