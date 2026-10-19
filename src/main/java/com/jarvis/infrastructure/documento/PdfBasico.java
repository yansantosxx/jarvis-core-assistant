package com.jarvis.infrastructure.documento;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.DeflaterOutputStream;

/**
 * Escritor de PDF mínimo e sem dependências: páginas A4, texto nas fontes padrão (Helvetica, negrito e itálico, acentuação
 * do português), retângulos, cantos arredondados e linhas. As coordenadas vêm do TOPO da página, em pontos, como numa tela.
 */
final class PdfBasico {

    static final double LARGURA = 595.28;
    static final double ALTURA = 841.89;

    enum Fonte {
        REGULAR("F1", false, false), NEGRITO("F2", true, false), ITALICO("F3", false, false),
        SERIFADA("F4", false, true), SERIFADA_NEGRITO("F5", true, true);

        private final String nome;
        private final boolean negrito;
        private final boolean serifada;

        Fonte(String nome, boolean negrito, boolean serifada) {
            this.nome = nome;
            this.negrito = negrito;
            this.serifada = serifada;
        }
    }

    record Cor(double r, double g, double b) {
        static Cor hex(String rgb) {
            int v = Integer.parseInt(rgb.replace("#", ""), 16);
            return new Cor(((v >> 16) & 0xFF) / 255.0, ((v >> 8) & 0xFF) / 255.0, (v & 0xFF) / 255.0);
        }

        /** Mistura com outra cor: 0 = esta, 1 = a outra. */
        Cor misturar(Cor outra, double parte) {
            return new Cor(r + (outra.r - r) * parte, g + (outra.g - g) * parte, b + (outra.b - b) * parte);
        }

        Cor escurecer(double parte) {
            return misturar(new Cor(0, 0, 0), parte);
        }

        Cor clarear(double parte) {
            return misturar(new Cor(1, 1, 1), parte);
        }

        /** Brilho percebido, de 0 (preto) a 1 (branco). */
        double luminancia() {
            return 0.299 * r + 0.587 * g + 0.114 * b;
        }

        private String componentes() {
            return num(r) + " " + num(g) + " " + num(b);
        }
    }

    private static final double KAPPA = 0.5522847498;

    private final List<StringBuilder> paginas = new ArrayList<>();
    private int atual = -1;

    PdfBasico() {
        novaPagina();
    }

    int novaPagina() {
        paginas.add(new StringBuilder());
        atual = paginas.size() - 1;
        return atual;
    }

    int totalDePaginas() {
        return paginas.size();
    }

    int paginaAtual() {
        return atual;
    }

    void selecionar(int pagina) {
        atual = pagina;
    }

    // --- Desenho --------------------------------------------------------------------------

    void texto(double x, double yDaLinhaBase, Fonte fonte, double corpo, Cor cor, String texto) {
        String t = limpar(texto);
        if (t.isEmpty()) {
            return;
        }
        pagina().append("BT ").append(cor.componentes()).append(" rg /").append(fonte.nome).append(' ').append(num(corpo)).append(" Tf ")
                .append(num(x)).append(' ').append(num(ALTURA - yDaLinhaBase)).append(" Td ").append(literal(t)).append(" Tj ET\n");
    }

    void textoAlinhadoADireita(double xDaDireita, double yDaLinhaBase, Fonte fonte, double corpo, Cor cor, String texto) {
        texto(xDaDireita - largura(texto, fonte, corpo), yDaLinhaBase, fonte, corpo, cor, texto);
    }

    void textoCentralizado(double xDoCentro, double yDaLinhaBase, Fonte fonte, double corpo, Cor cor, String texto) {
        texto(xDoCentro - largura(texto, fonte, corpo) / 2, yDaLinhaBase, fonte, corpo, cor, texto);
    }

    void retangulo(double x, double yDoTopo, double largura, double altura, Cor preenchimento) {
        pagina().append(preenchimento.componentes()).append(" rg ").append(num(x)).append(' ').append(num(ALTURA - yDoTopo - altura)).append(' ')
                .append(num(largura)).append(' ').append(num(altura)).append(" re f\n");
    }

    void retanguloArredondado(double x, double yDoTopo, double largura, double altura, double raio, Cor preenchimento, Cor borda) {
        double r = Math.min(raio, Math.min(largura, altura) / 2);
        double k = r * KAPPA;
        double x0 = x;
        double x1 = x + largura;
        double y0 = ALTURA - yDoTopo - altura;
        double y1 = ALTURA - yDoTopo;
        StringBuilder p = pagina();
        if (preenchimento != null) {
            p.append(preenchimento.componentes()).append(" rg ");
        }
        if (borda != null) {
            p.append(borda.componentes()).append(" RG 0.75 w ");
        }
        p.append(num(x0 + r)).append(' ').append(num(y0)).append(" m ")
                .append(num(x1 - r)).append(' ').append(num(y0)).append(" l ")
                .append(num(x1 - r + k)).append(' ').append(num(y0)).append(' ').append(num(x1)).append(' ').append(num(y0 + r - k)).append(' ')
                .append(num(x1)).append(' ').append(num(y0 + r)).append(" c ")
                .append(num(x1)).append(' ').append(num(y1 - r)).append(" l ")
                .append(num(x1)).append(' ').append(num(y1 - r + k)).append(' ').append(num(x1 - r + k)).append(' ').append(num(y1)).append(' ')
                .append(num(x1 - r)).append(' ').append(num(y1)).append(" c ")
                .append(num(x0 + r)).append(' ').append(num(y1)).append(" l ")
                .append(num(x0 + r - k)).append(' ').append(num(y1)).append(' ').append(num(x0)).append(' ').append(num(y1 - r + k)).append(' ')
                .append(num(x0)).append(' ').append(num(y1 - r)).append(" c ")
                .append(num(x0)).append(' ').append(num(y0 + r)).append(" l ")
                .append(num(x0)).append(' ').append(num(y0 + r - k)).append(' ').append(num(x0 + r - k)).append(' ').append(num(y0)).append(' ')
                .append(num(x0 + r)).append(' ').append(num(y0)).append(" c h ");
        p.append(preenchimento != null && borda != null ? "B" : preenchimento != null ? "f" : "S").append('\n');
    }

    void linha(double x1, double y1, double x2, double y2, double espessura, Cor cor) {
        pagina().append(cor.componentes()).append(" RG ").append(num(espessura)).append(" w ")
                .append(num(x1)).append(' ').append(num(ALTURA - y1)).append(" m ")
                .append(num(x2)).append(' ').append(num(ALTURA - y2)).append(" l S\n");
    }

    // --- Medidas e quebra de linha -----------------------------------------------------

    double largura(String texto, Fonte fonte, double corpo) {
        return fonte.serifada ? MetricasHelvetica.larguraSerifada(limpar(texto), fonte.negrito, corpo)
                : MetricasHelvetica.largura(limpar(texto), fonte.negrito, corpo);
    }

    /** Quebra o texto em linhas que cabem na largura (respeita \n); uma palavra maior que a largura é partida. */
    List<String> quebrar(String texto, Fonte fonte, double corpo, double larguraMaxima) {
        List<String> linhas = new ArrayList<>();
        for (String paragrafo : limpar(texto == null ? "" : texto).split("\n", -1)) {
            StringBuilder linha = new StringBuilder();
            for (String palavra : paragrafo.split(" ")) {
                if (palavra.isEmpty()) {
                    continue;
                }
                for (String pedaco : partir(palavra, fonte, corpo, larguraMaxima)) {
                    String tentativa = linha.length() == 0 ? pedaco : linha + " " + pedaco;
                    if (linha.length() > 0 && largura(tentativa, fonte, corpo) > larguraMaxima) {
                        linhas.add(linha.toString());
                        linha = new StringBuilder(pedaco);
                    } else {
                        linha = new StringBuilder(tentativa);
                    }
                }
            }
            linhas.add(linha.toString());
        }
        return linhas;
    }

    private List<String> partir(String palavra, Fonte fonte, double corpo, double larguraMaxima) {
        if (largura(palavra, fonte, corpo) <= larguraMaxima) {
            return List.of(palavra);
        }
        List<String> pedacos = new ArrayList<>();
        StringBuilder atualPedaco = new StringBuilder();
        for (int i = 0; i < palavra.length(); i++) {
            if (atualPedaco.length() > 0 && largura(atualPedaco.toString() + palavra.charAt(i), fonte, corpo) > larguraMaxima) {
                pedacos.add(atualPedaco.toString());
                atualPedaco = new StringBuilder();
            }
            atualPedaco.append(palavra.charAt(i));
        }
        pedacos.add(atualPedaco.toString());
        return pedacos;
    }

    // --- Arquivo --------------------------------------------------------------------------

    byte[] gerar(String titulo, String autor, String assunto, Instant criacao) {
        try {
            ByteArrayOutputStream saida = new ByteArrayOutputStream();
            List<Integer> posicoes = new ArrayList<>();
            escrever(saida, "%PDF-1.4\n%âãÏÓ\n");
            int quantidade = paginas.size();
            // 1 catálogo, 2 páginas, 3-7 fontes, 8 informações; depois, para cada página, o objeto da página e o do conteúdo
            objeto(saida, posicoes, "<< /Type /Catalog /Pages 2 0 R >>");
            StringBuilder filhos = new StringBuilder();
            for (int i = 0; i < quantidade; i++) {
                filhos.append(9 + 2 * i).append(" 0 R ");
            }
            objeto(saida, posicoes, "<< /Type /Pages /Kids [" + filhos + "] /Count " + quantidade + " >>");
            objeto(saida, posicoes, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>");
            objeto(saida, posicoes, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>");
            objeto(saida, posicoes, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Oblique /Encoding /WinAnsiEncoding >>");
            objeto(saida, posicoes, "<< /Type /Font /Subtype /Type1 /BaseFont /Times-Roman /Encoding /WinAnsiEncoding >>");
            objeto(saida, posicoes, "<< /Type /Font /Subtype /Type1 /BaseFont /Times-Bold /Encoding /WinAnsiEncoding >>");
            String data = "D:" + DateTimeFormatter.ofPattern("yyyyMMddHHmmss", Locale.ROOT).withZone(ZoneOffset.UTC).format(criacao) + "Z";
            objeto(saida, posicoes, "<< /Title " + literal(limpar(titulo)) + " /Author " + literal(limpar(autor)) + " /Subject " + literal(limpar(assunto))
                    + " /Creator (Jarvis) /Producer (Jarvis) /CreationDate (" + data + ") >>");
            for (int i = 0; i < quantidade; i++) {
                int conteudo = 10 + 2 * i;
                objeto(saida, posicoes, "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + num(LARGURA) + " " + num(ALTURA) + "] "
                        + "/Resources << /Font << /F1 3 0 R /F2 4 0 R /F3 5 0 R /F4 6 0 R /F5 7 0 R >> >> /Contents " + conteudo + " 0 R >>");
                byte[] comprimido = comprimir(paginas.get(i).toString().getBytes(MetricasHelvetica.WINDOWS_1252));
                posicoes.add(saida.size());
                escrever(saida, (posicoes.size()) + " 0 obj\n<< /Length " + comprimido.length + " /Filter /FlateDecode >>\nstream\n");
                saida.write(comprimido);
                escrever(saida, "\nendstream\nendobj\n");
            }
            int inicioDaTabela = saida.size();
            escrever(saida, "xref\n0 " + (posicoes.size() + 1) + "\n0000000000 65535 f \n");
            for (int posicao : posicoes) {
                escrever(saida, String.format(Locale.ROOT, "%010d 00000 n \n", posicao));
            }
            escrever(saida, "trailer\n<< /Size " + (posicoes.size() + 1) + " /Root 1 0 R /Info 8 0 R >>\nstartxref\n" + inicioDaTabela + "\n%%EOF\n");
            return saida.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void objeto(ByteArrayOutputStream saida, List<Integer> posicoes, String corpo) throws IOException {
        posicoes.add(saida.size());
        escrever(saida, posicoes.size() + " 0 obj\n" + corpo + "\nendobj\n");
    }

    private static void escrever(ByteArrayOutputStream saida, String texto) throws IOException {
        saida.write(texto.getBytes(StandardCharsets.ISO_8859_1));
    }

    private static byte[] comprimir(byte[] dados) throws IOException {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        try (DeflaterOutputStream d = new DeflaterOutputStream(saida)) {
            d.write(dados);
        }
        return saida.toByteArray();
    }

    // --- Texto ---------------------------------------------------------------------------

    private StringBuilder pagina() {
        return paginas.get(atual);
    }

    /** Troca o que a fonte padrão não desenha por um equivalente e tira caracteres de controle. */
    static String limpar(String s) {
        if (s == null) {
            return "";
        }
        String t = s.replace(' ', ' ').replace("\t", " ").replace("\r", "")
                .replace("→", "->").replace("←", "<-").replace("✓", "v").replace("✔", "v").replace("★", "*")
                .replace(" ", " ").replace(" ", " ").replace("​", "");
        StringBuilder r = new StringBuilder(t.length());
        for (char c : t.toCharArray()) {
            if (c == '\n' || c >= 32) {
                r.append(MetricasHelvetica.WINDOWS_1252.newEncoder().canEncode(c) ? c : '?');
            }
        }
        return r.toString();
    }

    private static String literal(String texto) {
        StringBuilder r = new StringBuilder("(");
        for (byte b : texto.getBytes(MetricasHelvetica.WINDOWS_1252)) {
            int c = b & 0xFF;
            if (c == '(' || c == ')' || c == '\\') {
                r.append('\\').append((char) c);
            } else if (c < 32 || c > 126) {
                r.append('\\').append(String.format(Locale.ROOT, "%03o", c));
            } else {
                r.append((char) c);
            }
        }
        return r.append(')').toString();
    }

    private static String num(double v) {
        String s = String.format(Locale.ROOT, "%.3f", v);
        s = s.indexOf('.') < 0 ? s : s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s.isEmpty() || s.equals("-0") ? "0" : s;
    }
}
