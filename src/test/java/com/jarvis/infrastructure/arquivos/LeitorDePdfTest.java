package com.jarvis.infrastructure.arquivos;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Os PDFs de src/test/resources/pdf foram gerados de verdade (LibreOffice, reportlab, matplotlib, qpdf, img2pdf) e o
 * texto esperado confere com o do pdftotext (poppler) para os mesmos arquivos.
 */
class LeitorDePdfTest {

    private static String texto(String arquivo) throws Exception {
        return LeitorDePdf.extrairTexto(Files.readAllBytes(Path.of("src/test/resources/pdf", arquivo)));
    }

    @Test
    void boletoComFontesPadraoSaiInteiroEComAcentos() throws Exception {
        String t = texto("boleto-reportlab.pdf");

        assertTrue(t.contains("Beneficiário: Companhia de Energia Elétrica"), t);
        assertTrue(t.contains("Vencimento: 25/10/2026"), t);
        assertTrue(t.contains("Valor do documento: R$ 287,43"), t);
        assertTrue(t.contains("23791.23405 60000.123456 78901.234561 7 98760000028743"), t);
        assertTrue(t.contains("Instruções: não receber após 30 dias"), t);
    }

    @Test
    void libreOfficeComFluxosDeObjetosENegritoNoMeioDaFrase() throws Exception {
        String t = texto("contrato-libreoffice.pdf");

        assertEquals("Contrato: a empresa Ação & Cia paga R$ 1.234,56 todo dia 10.\nCláusula 1ª — prazo de 12 meses; multa de 20%.", t);
    }

    @Test
    void fonteTrueTypeEmbutidaComMapaDeUnicode() throws Exception {
        assertEquals("Mercado: R$ 452,10 (açúcar, café) — “ok”", texto("truetype.pdf"));
    }

    @Test
    void fonteType3DoMatplotlib() throws Exception {
        assertEquals("Gráfico de despesas: média R$ 1.250,00 por mês", texto("grafico-type3.pdf"));
    }

    @Test
    void pdfProtegidoViraExplicacao() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> texto("protegido.pdf"));
        assertTrue(e.getMessage().contains("protegido"), e.getMessage());
    }

    @Test
    void escaneadoNaoTemTextoMasAImagemDaPaginaSai() throws Exception {
        byte[] pdf = Files.readAllBytes(Path.of("src/test/resources/pdf/escaneado.pdf"));

        assertEquals("", LeitorDePdf.extrairTexto(pdf));
        List<byte[]> imagens = LeitorDePdf.extrairImagens(pdf, 3);
        assertEquals(1, imagens.size());
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(imagens.get(0)));
        assertEquals(800, img.getWidth());
        assertEquals(400, img.getHeight());
        assertEquals(0xFFFFFF, img.getRGB(700, 300) & 0xFFFFFF, "o fundo branco foi reconstruído pelo preditor PNG");
    }

    @Test
    void naoEhPdf() {
        assertThrows(IllegalArgumentException.class, () -> LeitorDePdf.extrairTexto("olá".getBytes(StandardCharsets.UTF_8)));
        assertThrows(IllegalArgumentException.class, () -> LeitorDePdf.extrairTexto(null));
    }

    @Test
    void pdfMinimoEscritoAMaoComTextoLiteralEEscapes() {
        String conteudo = "BT /F1 12 Tf 72 712 Td (Ol\\341, \\(mundo\\)) Tj 0 -14 Td [(Segunda) -300 (linha)] TJ ET";
        String pdf = "%PDF-1.4\n"
                + "1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n"
                + "2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 /Resources << /Font << /F1 4 0 R >> >> >> endobj\n"
                + "3 0 obj << /Type /Page /Parent 2 0 R /Contents 5 0 R >> endobj\n"
                + "4 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >> endobj\n"
                + "5 0 obj << /Length " + conteudo.length() + " >>\nstream\n" + conteudo + "\nendstream\nendobj\n"
                + "trailer << /Root 1 0 R >>\n%%EOF";

        assertEquals("Olá, (mundo)\nSegunda linha", LeitorDePdf.extrairTexto(pdf.getBytes(StandardCharsets.ISO_8859_1)));
    }

    @Test
    void mapaToUnicodeComFaixasEListas() {
        String cmap = "1 begincodespacerange <0000> <FFFF> endcodespacerange\n"
                + "2 beginbfchar <0003> <0020> <0024> <00E7> endbfchar\n"
                + "2 beginbfrange <0010> <0012> <0041> <0020> <0021> [<00E3> <00E9>] endbfrange";
        Map<Integer, String> mapa = new HashMap<>();

        int bytes = LeitorDePdf.lerCMap(cmap.getBytes(StandardCharsets.ISO_8859_1), mapa);

        assertEquals(2, bytes);
        assertEquals(" ", mapa.get(3));
        assertEquals("ç", mapa.get(0x24));
        assertEquals("A", mapa.get(0x10));
        assertEquals("C", mapa.get(0x12));
        assertEquals("ã", mapa.get(0x20));
        assertEquals("é", mapa.get(0x21));
    }

    @Test
    void nomesDeGlifos() {
        assertEquals("é", LeitorDePdf.Glifos.paraTexto("eacute"));
        assertEquals("Ç", LeitorDePdf.Glifos.paraTexto("Ccedilla"));
        assertEquals("ã", LeitorDePdf.Glifos.paraTexto("atilde"));
        assertEquals("€", LeitorDePdf.Glifos.paraTexto("uni20AC"));
        assertEquals("7", LeitorDePdf.Glifos.paraTexto("seven"));
        assertEquals("—", LeitorDePdf.Glifos.paraTexto("emdash"));
        assertEquals("a", LeitorDePdf.Glifos.paraTexto("a.sc"));
        assertEquals("", LeitorDePdf.Glifos.paraTexto("glifoInventado"));
    }

    @Test
    void preditorPngReconstroiAsLinhas() {
        // 2 linhas de 3 bytes (1 byte por pixel): a primeira com filtro "Sub", a segunda com "Up"
        byte[] dados = {1, 10, 5, 5, 2, 1, 1, 1};

        assertEquals(List.of((byte) 10, (byte) 15, (byte) 20, (byte) 11, (byte) 16, (byte) 21),
                toList(LeitorDePdf.desfazerPreditorPng(dados, 3, 1)));
    }

    private static List<Byte> toList(byte[] b) {
        Byte[] r = new Byte[b.length];
        for (int i = 0; i < b.length; i++) {
            r[i] = b[i];
        }
        return List.of(r);
    }
}
