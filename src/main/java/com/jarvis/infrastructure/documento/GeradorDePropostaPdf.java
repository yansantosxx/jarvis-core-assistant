package com.jarvis.infrastructure.documento;

import com.jarvis.domain.documento.Estilo;
import com.jarvis.domain.documento.Proposta;
import com.jarvis.domain.financa.Dinheiro;
import com.jarvis.infrastructure.documento.PdfBasico.Cor;
import com.jarvis.infrastructure.documento.PdfBasico.Fonte;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Desenha o orçamento ou a proposta comercial em PDF. Há três layouts (A, B e C) para cada tipo de documento, e as cores
 * (principal e dos campos) vêm do {@link Estilo}. Orçamento: A clássico, B minimalista, C faixa colorida. Proposta: A executivo,
 * B com capa, C moderno.
 */
public final class GeradorDePropostaPdf {

    private static final Cor TINTA = Cor.hex("#111827");
    private static final Cor TEXTO = Cor.hex("#374151");
    private static final Cor APAGADO = Cor.hex("#6B7280");
    private static final Cor FILETE = Cor.hex("#DDE3E8");
    private static final Cor BRANCO = Cor.hex("#FFFFFF");

    private static final String[] MESES = {"janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto",
            "setembro", "outubro", "novembro", "dezembro"};

    private static final double MARGEM = 48;
    private static final double CONTEUDO = PdfBasico.LARGURA - 2 * MARGEM;
    private static final double LIMITE_INFERIOR = PdfBasico.ALTURA - 70;
    private static final double INICIO_DAS_PAGINAS_SEGUINTES = 74;

    /** Como cada parte é desenhada (0 = clássico, 1 = minimalista, 2 = colorido) e os extras de cada layout. */
    private record Visual(int cabecalho, int cartoes, int secao, int tabela, int total, boolean capa, boolean numerarSecoes,
                          boolean faixaLateral, boolean serifado, boolean tituloNaFaixa) {

        static Visual de(Proposta.Tipo tipo, Estilo.Layout layout) {
            if (tipo == Proposta.Tipo.ORCAMENTO) {
                return switch (layout) {
                    case A -> new Visual(0, 0, 0, 0, 0, false, false, false, false, false);
                    case B -> new Visual(1, 1, 1, 1, 1, false, false, false, true, false);
                    case C -> new Visual(2, 2, 2, 2, 2, false, false, false, false, false);
                };
            }
            return switch (layout) {
                case A -> new Visual(0, 0, 0, 0, 0, false, true, true, false, false);
                case B -> new Visual(1, 1, 1, 1, 1, true, true, false, true, false);
                case C -> new Visual(2, 2, 2, 2, 2, false, true, false, false, true);
            };
        }
    }

    private final Proposta p;
    private final Visual v;
    private final Cor destaque;
    private final Cor campos;
    private final Cor suave;
    private final Cor fundo;
    private final Cor textoSobreDestaque;
    private final Cor textoSobreCampos;
    private final Fonte fonteDoTitulo;
    private final PdfBasico pdf = new PdfBasico();
    private double y;
    private int numeroDaSecao;

    private GeradorDePropostaPdf(Proposta proposta, Estilo estilo) {
        this.p = proposta;
        this.v = Visual.de(proposta.tipo(), estilo.layout());
        this.destaque = Cor.hex(estilo.corPrincipal());
        this.campos = estilo.corDosCampos().isEmpty() ? destaque.escurecer(0.38) : Cor.hex(estilo.corDosCampos());
        this.suave = destaque.clarear(0.9);
        this.fundo = destaque.clarear(0.955);
        this.textoSobreDestaque = destaque.luminancia() > 0.62 ? TINTA : BRANCO;
        this.textoSobreCampos = campos.luminancia() > 0.62 ? TINTA : BRANCO;
        this.fonteDoTitulo = v.serifado ? Fonte.SERIFADA_NEGRITO : Fonte.NEGRITO;
    }

    public static byte[] gerar(Proposta proposta) {
        return gerar(proposta, Estilo.padrao());
    }

    public static byte[] gerar(Proposta proposta, Estilo estilo) {
        GeradorDePropostaPdf g = new GeradorDePropostaPdf(proposta, estilo);
        g.desenhar();
        return g.pdf.gerar(proposta.tipo().rotulo() + " " + proposta.numero() + " - " + proposta.cliente().nome(),
                proposta.emissor().nome(), proposta.titulo(), proposta.emissao().atStartOfDay().toInstant(ZoneOffset.UTC));
    }

    // --- Estrutura ---------------------------------------------------------------------

    private void desenhar() {
        if (v.faixaLateral) {
            faixaLateral();
        }
        if (v.capa) {
            capa();
            novaPagina();
        } else {
            cabecalho();
            quemRecebe();
            if (!v.tituloNaFaixa) {
                titulo();
            }
        }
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

    // --- Cabeçalho -----------------------------------------------------------------------

    private void cabecalho() {
        switch (v.cabecalho) {
            case 1 -> cabecalhoMinimalista();
            case 2 -> cabecalhoEmFaixa();
            default -> cabecalhoClassico();
        }
    }

    private void cabecalhoClassico() {
        pdf.retangulo(0, 0, PdfBasico.LARGURA, 9, destaque);
        pdf.retangulo(0, 9, PdfBasico.LARGURA, 2, campos);
        double base = 56;
        if (!p.emissor().nome().isEmpty()) {
            for (String linha : pdf.quebrar(p.emissor().nome(), Fonte.NEGRITO, 17, 250)) {
                pdf.texto(MARGEM, base, Fonte.NEGRITO, 17, TINTA, linha);
                base += 20;
            }
            base -= 6;
        }
        base = detalhesDoEmissor(base, APAGADO, 250);
        double direita = PdfBasico.LARGURA - MARGEM;
        pdf.textoAlinhadoADireita(direita, 58, Fonte.NEGRITO, 19, destaque, p.tipo().rotulo().toUpperCase(Locale.ROOT));
        pdf.textoAlinhadoADireita(direita, 76, Fonte.NEGRITO, 10, TINTA, "Nº " + p.numero());
        pdf.textoAlinhadoADireita(direita, 90, Fonte.REGULAR, 9, APAGADO, "Emitido em " + data(p.emissao()));
        pdf.textoAlinhadoADireita(direita, 103, Fonte.REGULAR, 9, APAGADO, "Válido até " + data(p.validoAte()));
        y = Math.max(base, 103) + 18;
        pdf.linha(MARGEM, y, PdfBasico.LARGURA - MARGEM, y, 0.8, FILETE);
        y += 20;
    }

    private void cabecalhoMinimalista() {
        double base = 62;
        if (!p.emissor().nome().isEmpty()) {
            for (String linha : pdf.quebrar(p.emissor().nome(), Fonte.SERIFADA_NEGRITO, 19, 270)) {
                pdf.texto(MARGEM, base, Fonte.SERIFADA_NEGRITO, 19, TINTA, linha);
                base += 22;
            }
            base -= 8;
        }
        base = detalhesDoEmissor(base, APAGADO, 270);
        double direita = PdfBasico.LARGURA - MARGEM;
        pdf.textoAlinhadoADireita(direita, 64, Fonte.SERIFADA, 26, TINTA, p.tipo().rotulo());
        pdf.textoAlinhadoADireita(direita, 84, Fonte.REGULAR, 9.5, TINTA, "Nº " + p.numero());
        pdf.textoAlinhadoADireita(direita, 98, Fonte.REGULAR, 9, APAGADO, "Emitido em " + data(p.emissao()) + "  ·  válido até " + data(p.validoAte()));
        y = Math.max(base, 98) + 16;
        pdf.linha(MARGEM, y, PdfBasico.LARGURA - MARGEM, y, 1.4, TINTA);
        y += 26;
    }

    private void cabecalhoEmFaixa() {
        double altura = v.tituloNaFaixa ? 214 : 126;
        pdf.retangulo(0, 0, PdfBasico.LARGURA, altura, destaque);
        Cor suaveSobre = textoSobreDestaque.misturar(destaque, 0.28);
        double base = 52;
        if (!p.emissor().nome().isEmpty()) {
            for (String linha : pdf.quebrar(p.emissor().nome(), Fonte.NEGRITO, 16, 260)) {
                pdf.texto(MARGEM, base, Fonte.NEGRITO, 16, textoSobreDestaque, linha);
                base += 19;
            }
            base -= 6;
        }
        for (String detalhe : new String[]{p.emissor().documento(), p.emissor().contato(), p.emissor().endereco()}) {
            if (!detalhe.isEmpty()) {
                for (String linha : pdf.quebrar(detalhe, Fonte.REGULAR, 8.5, 260)) {
                    base += 12;
                    pdf.texto(MARGEM, base, Fonte.REGULAR, 8.5, suaveSobre, linha);
                }
            }
        }
        double direita = PdfBasico.LARGURA - MARGEM;
        pdf.textoAlinhadoADireita(direita, 54, Fonte.NEGRITO, 17, textoSobreDestaque, p.tipo().rotulo().toUpperCase(Locale.ROOT));
        pdf.textoAlinhadoADireita(direita, 72, Fonte.NEGRITO, 10, textoSobreDestaque, "Nº " + p.numero());
        pdf.textoAlinhadoADireita(direita, 86, Fonte.REGULAR, 9, suaveSobre, "Emitido em " + data(p.emissao()));
        if (v.tituloNaFaixa) {
            double ty = Math.max(base + 30, 132);
            pdf.linha(MARGEM, ty - 14, MARGEM + 46, ty - 14, 2.5, textoSobreDestaque);
            for (String linha : pdf.quebrar(p.titulo(), Fonte.NEGRITO, 24, CONTEUDO)) {
                pdf.texto(MARGEM, ty + 14, Fonte.NEGRITO, 24, textoSobreDestaque, linha);
                ty += 29;
            }
        }
        y = altura + 22;
    }

    private double detalhesDoEmissor(double base, Cor cor, double largura) {
        for (String detalhe : new String[]{p.emissor().documento(), p.emissor().contato(), p.emissor().endereco()}) {
            if (!detalhe.isEmpty()) {
                for (String linha : pdf.quebrar(detalhe, Fonte.REGULAR, 8.5, largura)) {
                    base += 12;
                    pdf.texto(MARGEM, base, Fonte.REGULAR, 8.5, cor, linha);
                }
            }
        }
        return base;
    }

    private void faixaLateral() {
        pdf.retangulo(0, 0, 11, PdfBasico.ALTURA, destaque);
        pdf.retangulo(11, 0, 3, PdfBasico.ALTURA, campos);
    }

    private void capa() {
        double altura = 470;
        pdf.retangulo(0, 0, PdfBasico.LARGURA, altura, destaque);
        Cor suaveSobre = textoSobreDestaque.misturar(destaque, 0.28);
        pdf.texto(MARGEM + 6, 78, Fonte.NEGRITO, 10, textoSobreDestaque, p.emissor().nome().isEmpty() ? "" : p.emissor().nome().toUpperCase(Locale.ROOT));
        pdf.texto(MARGEM + 6, 250, Fonte.NEGRITO, 10, suaveSobre, p.tipo().rotulo().toUpperCase(Locale.ROOT) + "  ·  Nº " + p.numero());
        pdf.linha(MARGEM + 6, 264, MARGEM + 60, 264, 2.5, textoSobreDestaque);
        double ty = 306;
        for (String linha : pdf.quebrar(p.titulo(), Fonte.SERIFADA_NEGRITO, 34, CONTEUDO - 30)) {
            pdf.texto(MARGEM + 6, ty, Fonte.SERIFADA_NEGRITO, 34, textoSobreDestaque, linha);
            ty += 40;
        }
        double cy = altura + 56;
        pdf.texto(MARGEM + 6, cy, Fonte.NEGRITO, 8, APAGADO, "PREPARADO PARA");
        cy += 28;
        for (String linha : pdf.quebrar(p.cliente().nome(), Fonte.SERIFADA_NEGRITO, 22, CONTEUDO - 30)) {
            pdf.texto(MARGEM + 6, cy, Fonte.SERIFADA_NEGRITO, 22, TINTA, linha);
            cy += 27;
        }
        for (String d : new String[]{p.cliente().documento(), p.cliente().contato(), p.cliente().endereco()}) {
            if (!d.isEmpty()) {
                pdf.texto(MARGEM + 6, cy, Fonte.REGULAR, 10, TEXTO, d);
                cy += 15;
            }
        }
        double rodape = PdfBasico.ALTURA - 120;
        pdf.linha(MARGEM + 6, rodape, MARGEM + CONTEUDO - 6, rodape, 0.8, FILETE);
        pdf.texto(MARGEM + 6, rodape + 24, Fonte.NEGRITO, 8, APAGADO, "EMITIDA EM");
        pdf.texto(MARGEM + 6, rodape + 40, Fonte.REGULAR, 10.5, TINTA, data(p.emissao()));
        pdf.texto(MARGEM + 190, rodape + 24, Fonte.NEGRITO, 8, APAGADO, "VÁLIDA ATÉ");
        pdf.texto(MARGEM + 190, rodape + 40, Fonte.REGULAR, 10.5, TINTA, data(p.validoAte()));
        pdf.texto(MARGEM + 340, rodape + 24, Fonte.NEGRITO, 8, APAGADO, "INVESTIMENTO");
        pdf.texto(MARGEM + 340, rodape + 40, Fonte.NEGRITO, 10.5, TINTA, Dinheiro.formatar(p.totalEmCentavos()));
    }

    // --- Quem recebe e resumo -----------------------------------------------------------

    private void quemRecebe() {
        switch (v.cartoes) {
            case 1 -> resumoMinimalista();
            case 2 -> resumoEmIndicadores();
            default -> resumoEmCartoes();
        }
    }

    private List<String> detalhesDoCliente(double largura) {
        List<String> linhas = new ArrayList<>();
        for (String d : new String[]{p.cliente().documento(), p.cliente().contato(), p.cliente().endereco()}) {
            if (!d.isEmpty()) {
                linhas.addAll(pdf.quebrar(d, Fonte.REGULAR, 9, largura));
            }
        }
        return linhas;
    }

    private void resumoEmCartoes() {
        double larguraDoCartao = (CONTEUDO - 14) / 2;
        List<String> nome = pdf.quebrar(p.cliente().nome(), Fonte.NEGRITO, 12.5, larguraDoCartao - 32);
        List<String> detalhes = detalhesDoCliente(larguraDoCartao - 32);
        double altura = Math.max(86, 42 + nome.size() * 16 + detalhes.size() * 12.5 + 12);
        pdf.retanguloArredondado(MARGEM, y, larguraDoCartao, altura, 6, fundo, null);
        pdf.retangulo(MARGEM, y + 12, 3, altura - 24, destaque);
        pdf.texto(MARGEM + 16, y + 22, Fonte.NEGRITO, 7.5, APAGADO, "PREPARADO PARA");
        double linhaY = y + 40;
        for (String n : nome) {
            pdf.texto(MARGEM + 16, linhaY, Fonte.NEGRITO, 12.5, TINTA, n);
            linhaY += 16;
        }
        for (String d : detalhes) {
            pdf.texto(MARGEM + 16, linhaY, Fonte.REGULAR, 9, TEXTO, d);
            linhaY += 12.5;
        }
        double x2 = MARGEM + larguraDoCartao + 14;
        pdf.retanguloArredondado(x2, y, larguraDoCartao, altura, 6, suave, null);
        pdf.texto(x2 + 16, y + 22, Fonte.NEGRITO, 7.5, campos, "INVESTIMENTO TOTAL");
        pdf.texto(x2 + 16, y + 52, Fonte.NEGRITO, 24, campos, Dinheiro.formatar(p.totalEmCentavos()));
        pdf.texto(x2 + 16, y + 70, Fonte.REGULAR, 9, campos, validadeEItens());
        y += altura + 26;
    }

    private void resumoMinimalista() {
        double metade = CONTEUDO / 2;
        List<String> nome = pdf.quebrar(p.cliente().nome(), Fonte.SERIFADA_NEGRITO, 15, metade - 30);
        List<String> detalhes = detalhesDoCliente(metade - 30);
        double altura = Math.max(78, 38 + nome.size() * 19 + detalhes.size() * 12.5 + 8);
        pdf.texto(MARGEM, y + 10, Fonte.NEGRITO, 7.5, APAGADO, "PARA");
        double linhaY = y + 32;
        for (String n : nome) {
            pdf.texto(MARGEM, linhaY, Fonte.SERIFADA_NEGRITO, 15, TINTA, n);
            linhaY += 19;
        }
        for (String d : detalhes) {
            pdf.texto(MARGEM, linhaY, Fonte.REGULAR, 9, TEXTO, d);
            linhaY += 12.5;
        }
        double x2 = MARGEM + metade + 20;
        pdf.linha(x2 - 20, y + 4, x2 - 20, y + altura - 6, 0.6, FILETE);
        pdf.texto(x2, y + 10, Fonte.NEGRITO, 7.5, APAGADO, "INVESTIMENTO TOTAL");
        pdf.texto(x2, y + 44, Fonte.SERIFADA_NEGRITO, 28, TINTA, Dinheiro.formatar(p.totalEmCentavos()));
        pdf.texto(x2, y + 62, Fonte.REGULAR, 9, APAGADO, validadeEItens());
        y += altura + 6;
        pdf.linha(MARGEM, y, MARGEM + CONTEUDO, y, 0.6, FILETE);
        y += 28;
    }

    private void resumoEmIndicadores() {
        double gap = 8;
        double largura = (CONTEUDO - gap * 3) / 4;
        String[][] tiles = {
                {"TOTAL", Dinheiro.formatar(p.totalEmCentavos()), p.itens().size() + (p.itens().size() == 1 ? " item" : " itens")},
                {"VALIDADE", p.validadeEmDias() + (p.validadeEmDias() == 1 ? " dia" : " dias"), "até " + p.validoAte().getDayOfMonth() + "/"
                        + p.validoAte().getMonthValue() + "/" + p.validoAte().getYear()},
                {"PRAZO", p.prazo().isEmpty() ? "A combinar" : p.prazo(), "de entrega"},
                {"PAGAMENTO", p.pagamento().isEmpty() ? "A combinar" : p.pagamento(), "condição"}};
        double altura = 72;
        for (int i = 0; i < tiles.length; i++) {
            double x = MARGEM + i * (largura + gap);
            boolean destacado = i == 0;
            Cor legenda = destacado ? textoSobreCampos.misturar(campos, 0.25) : APAGADO;
            pdf.retanguloArredondado(x, y, largura, altura, 6, destacado ? campos : suave, null);
            Cor texto = destacado ? textoSobreCampos : campos;
            pdf.texto(x + 12, y + 18, Fonte.NEGRITO, 7, legenda, tiles[i][0]);
            double corpo = destacado ? 15 : 11;
            String valor = tiles[i][1];
            double base = y + 39;
            if (pdf.largura(valor, Fonte.NEGRITO, corpo) <= largura - 20) {
                pdf.texto(x + 12, base, Fonte.NEGRITO, corpo, texto, valor);
            } else {
                // texto longo (prazo, forma de pagamento): até duas linhas pequenas; o texto inteiro está em Condições
                List<String> linhas = pdf.quebrar(valor, Fonte.NEGRITO, 8, largura - 22);
                for (int l = 0; l < Math.min(2, linhas.size()); l++) {
                    String linha = linhas.get(l);
                    if (l == 1 && linhas.size() > 2) {
                        while (linha.length() > 1 && pdf.largura(linha + "…", Fonte.NEGRITO, 8) > largura - 22) {
                            linha = linha.substring(0, linha.length() - 1);
                        }
                        linha = linha + "…";
                    }
                    pdf.texto(x + 12, y + 34 + l * 10.5, Fonte.NEGRITO, 8, texto, linha);
                }
            }
            pdf.texto(x + 12, y + 65, Fonte.REGULAR, 8, legenda, tiles[i][2]);
        }
        y += altura + 20;
        pdf.retangulo(MARGEM, y - 2, 3, 15, destaque);
        pdf.texto(MARGEM + 12, y + 3, Fonte.NEGRITO, 7, APAGADO, "PREPARADO PARA");
        double linhaY = y + 20;
        for (String n : pdf.quebrar(p.cliente().nome(), Fonte.NEGRITO, 13, CONTEUDO - 14)) {
            pdf.texto(MARGEM + 12, linhaY, Fonte.NEGRITO, 13, TINTA, n);
            linhaY += 16;
        }
        for (String d : detalhesDoCliente(CONTEUDO - 14)) {
            pdf.texto(MARGEM + 12, linhaY, Fonte.REGULAR, 9, TEXTO, d);
            linhaY += 12.5;
        }
        y = linhaY + 10;
        pdf.linha(MARGEM, y, MARGEM + CONTEUDO, y, 0.8, FILETE);
        y += 22;
    }

    private String validadeEItens() {
        return "Válido por " + p.validadeEmDias() + (p.validadeEmDias() == 1 ? " dia" : " dias")
                + (p.itens().size() > 1 ? " · " + p.itens().size() + " itens" : "");
    }

    private void titulo() {
        double corpo = v.serifado ? 24 : 19;
        double passo = v.serifado ? 30 : 25;
        for (String linha : pdf.quebrar(p.titulo(), fonteDoTitulo, corpo, CONTEUDO)) {
            pdf.texto(MARGEM, y + 14, fonteDoTitulo, corpo, TINTA, linha);
            y += passo;
        }
        y += 6;
    }

    // --- Seções e blocos de texto -----------------------------------------------------

    private void secao(String nome) {
        garantirEspaco(70);
        y += 12;
        String numero = v.numerarSecoes ? String.format(Locale.ROOT, "%02d", ++numeroDaSecao) : "";
        switch (v.secao) {
            case 1 -> {
                if (!numero.isEmpty()) {
                    pdf.texto(MARGEM, y + 11, Fonte.NEGRITO, 9, destaque, numero);
                }
                pdf.texto(MARGEM + (numero.isEmpty() ? 0 : 26), y + 12, Fonte.SERIFADA_NEGRITO, 15, TINTA, nome);
                pdf.linha(MARGEM, y + 20, MARGEM + CONTEUDO, y + 20, 0.6, FILETE);
                y += 36;
            }
            case 2 -> {
                String texto = (numero.isEmpty() ? "" : numero + "  ") + nome.toUpperCase(Locale.ROOT);
                double largura = pdf.largura(texto, Fonte.NEGRITO, 8.5) + 26;
                pdf.retanguloArredondado(MARGEM, y, largura, 20, 10, campos, null);
                pdf.texto(MARGEM + 13, y + 13.8, Fonte.NEGRITO, 8.5, textoSobreCampos, texto);
                y += 34;
            }
            default -> {
                pdf.retangulo(MARGEM, y, 4, 14, destaque);
                pdf.texto(MARGEM + 12, y + 11, Fonte.NEGRITO, 11.5, TINTA, (numero.isEmpty() ? "" : numero + "  ") + nome.toUpperCase(Locale.ROOT));
                y += 28;
            }
        }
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
            switch (v.secao) {
                case 1 -> pdf.linha(MARGEM + 1, y + 7, MARGEM + 8, y + 7, 1.2, TINTA);
                case 2 -> pdf.retanguloArredondado(MARGEM + 1, y + 3.5, 5.5, 5.5, 1.2, destaque, null);
                default -> pdf.retanguloArredondado(MARGEM + 2, y + 4, 4.5, 4.5, 2.25, destaque, null);
            }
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
        fimDaTabela();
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
        fimDaTabela();
        y += 6;
    }

    private void fimDaTabela() {
        pdf.linha(MARGEM, y, MARGEM + CONTEUDO, y, v.tabela == 1 ? 1.0 : 0.8, v.tabela == 1 ? TINTA : FILETE);
        y += 8;
    }

    private void cabecaDaTabela(double[] larguras, String[] titulos, boolean[] direita) {
        garantirEspaco(60);
        Cor corDoTexto;
        switch (v.tabela) {
            case 1 -> corDoTexto = APAGADO;
            case 2 -> {
                pdf.retanguloArredondado(MARGEM, y, CONTEUDO, 24, 4, suave, null);
                corDoTexto = campos;
            }
            default -> {
                pdf.retanguloArredondado(MARGEM, y, CONTEUDO, 24, 4, campos, null);
                corDoTexto = textoSobreCampos;
            }
        }
        double x = MARGEM;
        for (int i = 0; i < titulos.length; i++) {
            String t = titulos[i].toUpperCase(Locale.ROOT);
            double base = y + 15.5;
            if (direita != null && direita[i]) {
                pdf.textoAlinhadoADireita(x + larguras[i] - (i == titulos.length - 1 ? 10 : 8), base, Fonte.NEGRITO, 7.5, corDoTexto, t);
            } else {
                pdf.texto(x + (i == 1 && direita != null ? 2 : 8), base, Fonte.NEGRITO, 7.5, corDoTexto, t);
            }
            x += larguras[i];
        }
        if (v.tabela == 1) {
            pdf.linha(MARGEM, y + 24, MARGEM + CONTEUDO, y + 24, 1.0, TINTA);
        }
        y += 24;
    }

    private void fundoDaLinha(int indice, double altura) {
        if (v.tabela == 1) {
            pdf.linha(MARGEM, y + altura, MARGEM + CONTEUDO, y + altura, 0.5, FILETE);
        } else if (indice % 2 == 1) {
            pdf.retangulo(MARGEM, y, CONTEUDO, altura, v.tabela == 2 ? fundo : fundo.misturar(Cor.hex("#F3F6F8"), 0.5));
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
        double largura = v.total == 2 ? 270 : 236;
        double x = MARGEM + CONTEUDO - largura;
        boolean temDesconto = p.descontoEmCentavos() > 0;
        garantirEspaco(temDesconto ? 118 : 88);
        double direita = x + largura - 14;
        if (v.total == 1) {
            pdf.linha(x, y, x + largura, y, 1.4, TINTA);
            y += 6;
        }
        pdf.texto(x + 14, y + 12, Fonte.REGULAR, 9.5, APAGADO, "Subtotal");
        pdf.textoAlinhadoADireita(direita, y + 12, Fonte.REGULAR, 9.5, TEXTO, Dinheiro.formatar(p.subtotalEmCentavos()));
        y += 20;
        if (temDesconto) {
            pdf.texto(x + 14, y + 12, Fonte.REGULAR, 9.5, APAGADO, "Desconto");
            pdf.textoAlinhadoADireita(direita, y + 12, Fonte.REGULAR, 9.5, v.total == 1 ? TINTA : destaque, "- " + Dinheiro.formatar(p.descontoEmCentavos()));
            y += 20;
        }
        y += 4;
        switch (v.total) {
            case 1 -> {
                pdf.linha(x, y, x + largura, y, 0.6, FILETE);
                pdf.texto(x + 14, y + 28, Fonte.SERIFADA_NEGRITO, 12, TINTA, "Total");
                pdf.textoAlinhadoADireita(direita, y + 30, Fonte.SERIFADA_NEGRITO, 24, TINTA, Dinheiro.formatar(p.totalEmCentavos()));
                y += 46;
            }
            case 2 -> {
                pdf.retanguloArredondado(x, y, largura, 44, 22, destaque, null);
                pdf.texto(x + 22, y + 26, Fonte.NEGRITO, 9.5, textoSobreDestaque, "TOTAL");
                pdf.textoAlinhadoADireita(x + largura - 22, y + 28, Fonte.NEGRITO, 17, textoSobreDestaque, Dinheiro.formatar(p.totalEmCentavos()));
                y += 44 + 10;
            }
            default -> {
                pdf.retanguloArredondado(x, y, largura, 40, 6, campos, null);
                pdf.texto(x + 14, y + 24.5, Fonte.NEGRITO, 9.5, textoSobreCampos, "TOTAL");
                pdf.textoAlinhadoADireita(direita, y + 26, Fonte.NEGRITO, 16, textoSobreCampos, Dinheiro.formatar(p.totalEmCentavos()));
                y += 40 + 10;
            }
        }
    }

    private void condicoes() {
        List<String[]> cartoes = new ArrayList<>();
        if (!p.prazo().isEmpty()) {
            cartoes.add(new String[]{"PRAZO DE ENTREGA", p.prazo()});
        }
        if (!p.pagamento().isEmpty()) {
            cartoes.add(new String[]{"PAGAMENTO", p.pagamento()});
        }
        cartoes.add(new String[]{"VALIDADE", p.tipo().demonstrativo() + " " + p.tipo().rotulo().toLowerCase(Locale.ROOT) + " vale por " + p.validadeEmDias()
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
            switch (v.cartoes) {
                case 1 -> pdf.linha(x, y, x + largura, y, 1.2, TINTA);
                case 2 -> pdf.retanguloArredondado(x, y, largura, altura, 6, suave, null);
                default -> pdf.retanguloArredondado(x, y, largura, altura, 6, BRANCO, FILETE);
            }
            double recuo = v.cartoes == 1 ? 0 : 14;
            pdf.texto(x + recuo, y + 20, Fonte.NEGRITO, 7.5, v.cartoes == 2 ? campos : destaque, cartoes.get(i)[0]);
            double base = y + 36;
            for (String linha : textos.get(i)) {
                pdf.texto(x + recuo, base, Fonte.REGULAR, 9.5, TEXTO, linha);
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
        Fonte fonteDoNome = v.serifado ? Fonte.SERIFADA_NEGRITO : Fonte.NEGRITO;
        for (int i = 0; i < 2; i++) {
            double x = MARGEM + i * (largura + 40);
            pdf.linha(x, y, x + largura, y, 0.8, APAGADO);
            pdf.texto(x, y + 14, fonteDoNome, 10, TINTA, partes[i][0].length() > 44 ? partes[i][0].substring(0, 43) + "…" : partes[i][0]);
            pdf.texto(x, y + 27, Fonte.REGULAR, 8.5, APAGADO, partes[i][1] + "  ·  Data: ____ / ____ / ________");
        }
        y += 40;
    }

    private void rodapes() {
        int total = pdf.totalDePaginas();
        String esquerda = (p.emissor().nome().isEmpty() ? p.tipo().rotulo() : p.emissor().nome()) + "  ·  " + p.tipo().rotulo() + " Nº " + p.numero();
        for (int i = v.capa ? 1 : 0; i < total; i++) {
            pdf.selecionar(i);
            double linha = PdfBasico.ALTURA - 44;
            pdf.linha(MARGEM, linha, MARGEM + CONTEUDO, linha, v.tabela == 1 ? 0.8 : 0.6, v.tabela == 1 ? TINTA : FILETE);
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
        if (v.faixaLateral) {
            faixaLateral();
        } else if (v.cabecalho != 1) {
            pdf.retangulo(0, 0, PdfBasico.LARGURA, 5, v.cabecalho == 2 ? campos : destaque);
        }
        Fonte fonte = v.serifado ? Fonte.SERIFADA_NEGRITO : Fonte.NEGRITO;
        pdf.texto(MARGEM, 38, fonte, 9.5, TINTA, p.tipo().rotulo() + " Nº " + p.numero());
        String direita = p.cliente().nome();
        pdf.textoAlinhadoADireita(MARGEM + CONTEUDO, 38, Fonte.REGULAR, 9, APAGADO, direita.length() > 50 ? direita.substring(0, 49) + "…" : direita);
        pdf.linha(MARGEM, 48, MARGEM + CONTEUDO, 48, v.cabecalho == 1 ? 1.0 : 0.6, v.cabecalho == 1 ? TINTA : FILETE);
        y = INICIO_DAS_PAGINAS_SEGUINTES;
    }

    // --- Formatos --------------------------------------------------------------------------

    static String data(LocalDate d) {
        return d.getDayOfMonth() + " de " + MESES[d.getMonthValue() - 1] + " de " + d.getYear();
    }

    static String quantidade(BigDecimal q) {
        BigDecimal limpa = q.stripTrailingZeros();
        return limpa.scale() <= 0 ? limpa.toBigInteger().toString() : limpa.toPlainString().replace('.', ',');
    }
}
