package com.jarvis.infrastructure.documento;

import com.jarvis.domain.documento.Proposta;
import com.jarvis.domain.financa.Dinheiro;
import com.jarvis.infrastructure.documento.PdfBasico.Cor;
import com.jarvis.infrastructure.documento.PdfBasico.Fonte;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** Desenha o orçamento ou a proposta comercial em PDF: cabeçalho, quem recebe, escopo, cronograma, tabela de investimento, condições e aceite. */
public final class GeradorDePropostaPdf {

    private static final Cor TINTA = Cor.hex("#111827");
    private static final Cor TEXTO = Cor.hex("#374151");
    private static final Cor APAGADO = Cor.hex("#6B7280");
    private static final Cor DESTAQUE = Cor.hex("#0E7490");
    private static final Cor DESTAQUE_ESCURO = Cor.hex("#164E63");
    private static final Cor FUNDO = Cor.hex("#F3F6F8");
    private static final Cor FUNDO_DO_DESTAQUE = Cor.hex("#E6F4F7");
    private static final Cor FILETE = Cor.hex("#DDE3E8");
    private static final Cor BRANCO = Cor.hex("#FFFFFF");

    private static final String[] MESES = {"janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto",
            "setembro", "outubro", "novembro", "dezembro"};

    private static final double MARGEM = 48;
    private static final double CONTEUDO = PdfBasico.LARGURA - 2 * MARGEM;
    private static final double LIMITE_INFERIOR = PdfBasico.ALTURA - 70;
    private static final double INICIO_DAS_PAGINAS_SEGUINTES = 74;

    private final Proposta p;
    private final PdfBasico pdf = new PdfBasico();
    private double y;

    private GeradorDePropostaPdf(Proposta proposta) {
        this.p = proposta;
    }

    public static byte[] gerar(Proposta proposta) {
        GeradorDePropostaPdf g = new GeradorDePropostaPdf(proposta);
        g.desenhar();
        return g.pdf.gerar(proposta.tipo().rotulo() + " " + proposta.numero() + " - " + proposta.cliente().nome(),
                proposta.emissor().nome(), proposta.titulo(), proposta.emissao().atStartOfDay().toInstant(ZoneOffset.UTC));
    }

    // --- Estrutura ---------------------------------------------------------------------

    private void desenhar() {
        cabecalho();
        quemRecebe();
        titulo();
        if (!p.apresentacao().isEmpty()) {
            secao("Apresentação");
            paragrafo(p.apresentacao());
        }
        if (!p.escopo().isEmpty()) {
            secao("Escopo");
            marcadores(p.escopo());
        }
        if (!p.etapas().isEmpty()) {
            secao("Cronograma");
            tabelaDeEtapas();
        }
        secao("Investimento");
        tabelaDeItens();
        totais();
        condicoes();
        if (!p.observacoes().isEmpty()) {
            secao("Observações");
            marcadores(p.observacoes());
        }
        if (p.tipo() == Proposta.Tipo.PROPOSTA) {
            aceite();
        }
        rodapes();
    }

    private void cabecalho() {
        pdf.retangulo(0, 0, PdfBasico.LARGURA, 9, DESTAQUE);
        pdf.retangulo(0, 9, PdfBasico.LARGURA, 2, DESTAQUE_ESCURO);
        double base = 56;
        if (!p.emissor().nome().isEmpty()) {
            for (String linha : pdf.quebrar(p.emissor().nome(), Fonte.NEGRITO, 17, 250)) {
                pdf.texto(MARGEM, base, Fonte.NEGRITO, 17, TINTA, linha);
                base += 20;
            }
            base -= 6;
        }
        for (String detalhe : new String[]{p.emissor().documento(), p.emissor().contato(), p.emissor().endereco()}) {
            if (!detalhe.isEmpty()) {
                for (String linha : pdf.quebrar(detalhe, Fonte.REGULAR, 8.5, 250)) {
                    base += 12;
                    pdf.texto(MARGEM, base, Fonte.REGULAR, 8.5, APAGADO, linha);
                }
            }
        }
        double direita = PdfBasico.LARGURA - MARGEM;
        pdf.textoAlinhadoADireita(direita, 58, Fonte.NEGRITO, 19, DESTAQUE, p.tipo().rotulo().toUpperCase(java.util.Locale.ROOT));
        pdf.textoAlinhadoADireita(direita, 76, Fonte.NEGRITO, 10, TINTA, "Nº " + p.numero());
        pdf.textoAlinhadoADireita(direita, 90, Fonte.REGULAR, 9, APAGADO, "Emitido em " + data(p.emissao()));
        pdf.textoAlinhadoADireita(direita, 103, Fonte.REGULAR, 9, APAGADO, "Válido até " + data(p.validoAte()));
        y = Math.max(base, 103) + 18;
        pdf.linha(MARGEM, y, PdfBasico.LARGURA - MARGEM, y, 0.8, FILETE);
        y += 20;
    }

    private void quemRecebe() {
        double larguraDoCartao = (CONTEUDO - 14) / 2;
        List<String> linhasDoCliente = new ArrayList<>();
        linhasDoCliente.addAll(pdf.quebrar(p.cliente().nome(), Fonte.NEGRITO, 12.5, larguraDoCartao - 32));
        int nomes = linhasDoCliente.size();
        for (String d : new String[]{p.cliente().documento(), p.cliente().contato(), p.cliente().endereco()}) {
            if (!d.isEmpty()) {
                linhasDoCliente.addAll(pdf.quebrar(d, Fonte.REGULAR, 9, larguraDoCartao - 32));
            }
        }
        double altura = Math.max(86, 42 + nomes * 16 + (linhasDoCliente.size() - nomes) * 12.5 + 12);
        pdf.retanguloArredondado(MARGEM, y, larguraDoCartao, altura, 6, FUNDO, null);
        pdf.retangulo(MARGEM, y + 12, 3, altura - 24, DESTAQUE);
        pdf.texto(MARGEM + 16, y + 22, Fonte.NEGRITO, 7.5, APAGADO, "PREPARADO PARA");
        double linhaY = y + 40;
        for (int i = 0; i < linhasDoCliente.size(); i++) {
            boolean nome = i < nomes;
            pdf.texto(MARGEM + 16, linhaY, nome ? Fonte.NEGRITO : Fonte.REGULAR, nome ? 12.5 : 9, nome ? TINTA : TEXTO, linhasDoCliente.get(i));
            linhaY += nome ? 16 : 12.5;
        }
        double x2 = MARGEM + larguraDoCartao + 14;
        pdf.retanguloArredondado(x2, y, larguraDoCartao, altura, 6, FUNDO_DO_DESTAQUE, null);
        pdf.texto(x2 + 16, y + 22, Fonte.NEGRITO, 7.5, DESTAQUE_ESCURO, "INVESTIMENTO TOTAL");
        pdf.texto(x2 + 16, y + 52, Fonte.NEGRITO, 24, DESTAQUE_ESCURO, Dinheiro.formatar(p.totalEmCentavos()));
        String resumo = "Válido por " + p.validadeEmDias() + (p.validadeEmDias() == 1 ? " dia" : " dias")
                + (p.itens().size() > 1 ? " · " + p.itens().size() + " itens" : "");
        pdf.texto(x2 + 16, y + 70, Fonte.REGULAR, 9, DESTAQUE_ESCURO, resumo);
        y += altura + 26;
    }

    private void titulo() {
        for (String linha : pdf.quebrar(p.titulo(), Fonte.NEGRITO, 19, CONTEUDO)) {
            pdf.texto(MARGEM, y + 14, Fonte.NEGRITO, 19, TINTA, linha);
            y += 25;
        }
        y += 6;
    }

    // --- Blocos de texto ----------------------------------------------------------------

    private void secao(String nome) {
        garantirEspaco(70);
        y += 12;
        pdf.retangulo(MARGEM, y, 4, 14, DESTAQUE);
        pdf.texto(MARGEM + 12, y + 11, Fonte.NEGRITO, 11.5, TINTA, nome.toUpperCase(java.util.Locale.ROOT));
        y += 28;
    }

    private void paragrafo(String texto) {
        for (String linha : pdf.quebrar(texto, Fonte.REGULAR, 10, CONTEUDO)) {
            garantirEspaco(18);
            pdf.texto(MARGEM, y + 10, Fonte.REGULAR, 10, TEXTO, linha);
            y += 15.5;
        }
        y += 6;
    }

    private void marcadores(List<String> pontos) {
        for (String ponto : pontos) {
            List<String> linhas = pdf.quebrar(ponto, Fonte.REGULAR, 10, CONTEUDO - 20);
            garantirEspaco(linhas.size() * 15.5 + 4);
            pdf.retanguloArredondado(MARGEM + 2, y + 4, 4.5, 4.5, 2.25, DESTAQUE, null);
            for (String linha : linhas) {
                pdf.texto(MARGEM + 16, y + 10, Fonte.REGULAR, 10, TEXTO, linha);
                y += 15.5;
            }
            y += 3;
        }
        y += 4;
    }

    // --- Tabelas ------------------------------------------------------------------------

    private void tabelaDeEtapas() {
        double[] larguras = {140, CONTEUDO - 140 - 96, 96};
        String[] titulos = {"Etapa", "O que será feito", "Prazo"};
        cabecaDaTabela(larguras, titulos, null);
        int n = 0;
        for (Proposta.Etapa e : p.etapas()) {
            List<String> nome = pdf.quebrar((n + 1) + ". " + e.nome(), Fonte.NEGRITO, 9.5, larguras[0] - 16);
            List<String> descricao = pdf.quebrar(e.descricao().isEmpty() ? "-" : e.descricao(), Fonte.REGULAR, 9.5, larguras[1] - 16);
            List<String> prazo = pdf.quebrar(e.prazo().isEmpty() ? "-" : e.prazo(), Fonte.REGULAR, 9.5, larguras[2] - 16);
            double altura = Math.max(nome.size(), Math.max(descricao.size(), prazo.size())) * 12.5 + 14;
            if (precisaDeQuebra(altura)) {
                novaPagina();
                cabecaDaTabela(larguras, titulos, null);
            }
            fundoDaLinha(n, altura);
            double x = MARGEM;
            colunaDeTexto(x + 8, nome, Fonte.NEGRITO, TINTA);
            x += larguras[0];
            colunaDeTexto(x + 8, descricao, Fonte.REGULAR, TEXTO);
            x += larguras[1];
            colunaDeTexto(x + 8, prazo, Fonte.REGULAR, TEXTO);
            y += altura;
            n++;
        }
        pdf.linha(MARGEM, y, MARGEM + CONTEUDO, y, 0.8, FILETE);
        y += 8;
    }

    private void tabelaDeItens() {
        double[] larguras = {26, CONTEUDO - 26 - 48 - 44 - 82 - 92, 48, 44, 82, 92};
        String[] titulos = {"#", "Descrição", "Qtd.", "Un.", "Valor unit.", "Total"};
        boolean[] direita = {false, false, true, false, true, true};
        cabecaDaTabela(larguras, titulos, direita);
        int n = 0;
        for (Proposta.Item item : p.itens()) {
            List<String> descricao = pdf.quebrar(item.descricao(), Fonte.REGULAR, 9.5, larguras[1] - 14);
            double altura = descricao.size() * 12.5 + 14;
            if (precisaDeQuebra(altura)) {
                novaPagina();
                cabecaDaTabela(larguras, titulos, direita);
            }
            fundoDaLinha(n, altura);
            double x = MARGEM;
            double base = y + 6 + 9.5;
            pdf.texto(x + 8, base, Fonte.REGULAR, 9, APAGADO, String.valueOf(n + 1));
            x += larguras[0];
            colunaDeTexto(x + 2, descricao, Fonte.REGULAR, TINTA);
            x += larguras[1];
            pdf.textoAlinhadoADireita(x + larguras[2] - 8, base, Fonte.REGULAR, 9.5, TEXTO, quantidade(item.quantidade()));
            x += larguras[2];
            pdf.texto(x + 4, base, Fonte.REGULAR, 9.5, APAGADO, item.unidade().isEmpty() ? "un" : item.unidade());
            x += larguras[3];
            pdf.textoAlinhadoADireita(x + larguras[4] - 8, base, Fonte.REGULAR, 9.5, TEXTO, Dinheiro.formatar(item.unitarioEmCentavos()));
            x += larguras[4];
            pdf.textoAlinhadoADireita(x + larguras[5] - 10, base, Fonte.NEGRITO, 9.5, TINTA, Dinheiro.formatar(item.totalEmCentavos()));
            y += altura;
            n++;
        }
        pdf.linha(MARGEM, y, MARGEM + CONTEUDO, y, 0.8, FILETE);
        y += 14;
    }

    private void cabecaDaTabela(double[] larguras, String[] titulos, boolean[] direita) {
        garantirEspaco(60);
        pdf.retanguloArredondado(MARGEM, y, CONTEUDO, 24, 4, DESTAQUE_ESCURO, null);
        double x = MARGEM;
        for (int i = 0; i < titulos.length; i++) {
            String t = titulos[i].toUpperCase(java.util.Locale.ROOT);
            double base = y + 15.5;
            if (direita != null && direita[i]) {
                pdf.textoAlinhadoADireita(x + larguras[i] - (i == titulos.length - 1 ? 10 : 8), base, Fonte.NEGRITO, 7.5, BRANCO, t);
            } else {
                pdf.texto(x + (i == 1 && direita != null ? 2 : 8), base, Fonte.NEGRITO, 7.5, BRANCO, t);
            }
            x += larguras[i];
        }
        y += 24;
    }

    private void fundoDaLinha(int indice, double altura) {
        if (indice % 2 == 1) {
            pdf.retangulo(MARGEM, y, CONTEUDO, altura, FUNDO);
        }
    }

    private void colunaDeTexto(double x, List<String> linhas, Fonte fonte, Cor cor) {
        double base = y + 6 + 9.5;
        for (String linha : linhas) {
            pdf.texto(x, base, fonte, 9.5, cor, linha);
            base += 12.5;
        }
    }

    // --- Totais, condições e aceite ---------------------------------------------------

    private void totais() {
        double largura = 236;
        double x = MARGEM + CONTEUDO - largura;
        boolean temDesconto = p.descontoEmCentavos() > 0;
        garantirEspaco(temDesconto ? 110 : 80);
        double direita = x + largura - 14;
        pdf.texto(x + 14, y + 12, Fonte.REGULAR, 9.5, APAGADO, "Subtotal");
        pdf.textoAlinhadoADireita(direita, y + 12, Fonte.REGULAR, 9.5, TEXTO, Dinheiro.formatar(p.subtotalEmCentavos()));
        y += 20;
        if (temDesconto) {
            pdf.texto(x + 14, y + 12, Fonte.REGULAR, 9.5, APAGADO, "Desconto");
            pdf.textoAlinhadoADireita(direita, y + 12, Fonte.REGULAR, 9.5, DESTAQUE, "- " + Dinheiro.formatar(p.descontoEmCentavos()));
            y += 20;
        }
        y += 4;
        pdf.retanguloArredondado(x, y, largura, 40, 6, DESTAQUE_ESCURO, null);
        pdf.texto(x + 14, y + 24.5, Fonte.NEGRITO, 9.5, BRANCO, "TOTAL");
        pdf.textoAlinhadoADireita(direita, y + 26, Fonte.NEGRITO, 16, BRANCO, Dinheiro.formatar(p.totalEmCentavos()));
        y += 40 + 10;
    }

    private void condicoes() {
        List<String[]> cartoes = new ArrayList<>();
        if (!p.prazo().isEmpty()) {
            cartoes.add(new String[]{"PRAZO DE ENTREGA", p.prazo()});
        }
        if (!p.pagamento().isEmpty()) {
            cartoes.add(new String[]{"PAGAMENTO", p.pagamento()});
        }
        cartoes.add(new String[]{"VALIDADE", p.tipo().demonstrativo() + " " + p.tipo().rotulo().toLowerCase(java.util.Locale.ROOT) + " vale por " + p.validadeEmDias()
                + (p.validadeEmDias() == 1 ? " dia" : " dias") + ", até " + data(p.validoAte()) + "."});
        double espaco = 10;
        double largura = (CONTEUDO - espaco * (cartoes.size() - 1)) / cartoes.size();
        double altura = 0;
        List<List<String>> textos = new ArrayList<>();
        for (String[] c : cartoes) {
            List<String> linhas = pdf.quebrar(c[1], Fonte.REGULAR, 9.5, largura - 28);
            textos.add(linhas);
            altura = Math.max(altura, 38 + linhas.size() * 13);
        }
        garantirEspaco(altura + 62);
        secao("Condições");
        for (int i = 0; i < cartoes.size(); i++) {
            double x = MARGEM + i * (largura + espaco);
            pdf.retanguloArredondado(x, y, largura, altura, 6, BRANCO, FILETE);
            pdf.texto(x + 14, y + 20, Fonte.NEGRITO, 7.5, DESTAQUE, cartoes.get(i)[0]);
            double base = y + 36;
            for (String linha : textos.get(i)) {
                pdf.texto(x + 14, base, Fonte.REGULAR, 9.5, TEXTO, linha);
                base += 13;
            }
        }
        y += altura + 14;
    }

    private void aceite() {
        garantirEspaco(150);
        secao("Aceite");
        paragrafo("Estando de acordo com as condições acima, as partes assinam este documento.");
        y += 34;
        double largura = (CONTEUDO - 40) / 2;
        String[][] partes = {{p.cliente().nome(), "Contratante"}, {p.emissor().nome().isEmpty() ? "Contratada" : p.emissor().nome(), "Contratada"}};
        for (int i = 0; i < 2; i++) {
            double x = MARGEM + i * (largura + 40);
            pdf.linha(x, y, x + largura, y, 0.8, APAGADO);
            pdf.texto(x, y + 14, Fonte.NEGRITO, 9.5, TINTA, partes[i][0].length() > 44 ? partes[i][0].substring(0, 43) + "…" : partes[i][0]);
            pdf.texto(x, y + 27, Fonte.REGULAR, 8.5, APAGADO, partes[i][1] + "  ·  Data: ____ / ____ / ________");
        }
        y += 40;
    }

    private void rodapes() {
        int total = pdf.totalDePaginas();
        String esquerda = (p.emissor().nome().isEmpty() ? p.tipo().rotulo() : p.emissor().nome()) + "  ·  " + p.tipo().rotulo() + " Nº " + p.numero();
        for (int i = 0; i < total; i++) {
            pdf.selecionar(i);
            double linha = PdfBasico.ALTURA - 44;
            pdf.linha(MARGEM, linha, MARGEM + CONTEUDO, linha, 0.6, FILETE);
            pdf.texto(MARGEM, linha + 15, Fonte.REGULAR, 8, APAGADO, esquerda);
            pdf.textoAlinhadoADireita(MARGEM + CONTEUDO, linha + 15, Fonte.REGULAR, 8, APAGADO, "Página " + (i + 1) + " de " + total);
        }
    }

    // --- Páginas ---------------------------------------------------------------------------

    private boolean precisaDeQuebra(double altura) {
        return y + altura > LIMITE_INFERIOR;
    }

    private void garantirEspaco(double altura) {
        if (precisaDeQuebra(altura)) {
            novaPagina();
        }
    }

    private void novaPagina() {
        pdf.novaPagina();
        pdf.retangulo(0, 0, PdfBasico.LARGURA, 5, DESTAQUE);
        pdf.texto(MARGEM, 38, Fonte.NEGRITO, 9, TINTA, p.tipo().rotulo() + " Nº " + p.numero());
        String direita = p.cliente().nome();
        pdf.textoAlinhadoADireita(MARGEM + CONTEUDO, 38, Fonte.REGULAR, 9, APAGADO, direita.length() > 50 ? direita.substring(0, 49) + "…" : direita);
        pdf.linha(MARGEM, 48, MARGEM + CONTEUDO, 48, 0.6, FILETE);
        y = INICIO_DAS_PAGINAS_SEGUINTES;
    }

    // --- Formatos --------------------------------------------------------------------------

    static String data(LocalDate d) {
        return d.getDayOfMonth() + " de " + MESES[d.getMonthValue() - 1] + " de " + d.getYear();
    }

    static String quantidade(BigDecimal q) {
        BigDecimal limpa = q.stripTrailingZeros();
        String s = limpa.scale() <= 0 ? limpa.toBigInteger().toString() : limpa.toPlainString().replace('.', ',');
        return s;
    }
}
