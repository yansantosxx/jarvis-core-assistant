package com.jarvis.domain.documento;

import com.jarvis.domain.financa.Dinheiro;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lê o que o modelo (ou o usuário) escreve em texto simples e devolve os itens, etapas e listas do documento.
 * Itens: uma linha por item, "descrição | quantidade | valor unitário" (quantidade pode trazer a unidade: "10 horas").
 * Etapas: "nome | prazo | descrição". Listas: uma linha por ponto, ou separadas por ponto e vírgula.
 */
public final class LeitorDeCampos {

    private static final Pattern QUANTIDADE = Pattern.compile("^(\\d+(?:[.,]\\d+)?)\\s*(.*)$");

    private LeitorDeCampos() {
    }

    public static List<Proposta.Item> itens(String texto) {
        List<Proposta.Item> itens = new ArrayList<>();
        for (String linha : linhas(texto, true)) {
            String[] partes = linha.split("\\|");
            if (partes.length < 2) {
                throw new IllegalArgumentException("Item \"" + linha + "\" sem valor. Use: descrição | quantidade | valor unitário.");
            }
            String descricao = partes[0].strip();
            BigDecimal quantidade = BigDecimal.ONE;
            String unidade = "";
            String valor = partes[partes.length - 1];
            if (partes.length >= 3) {
                Matcher m = QUANTIDADE.matcher(partes[1].strip());
                if (!m.matches()) {
                    throw new IllegalArgumentException("Quantidade inválida \"" + partes[1].strip() + "\" no item \"" + descricao + "\".");
                }
                quantidade = new BigDecimal(m.group(1).replace(',', '.'));
                unidade = m.group(2).strip();
            }
            itens.add(new Proposta.Item(descricao, quantidade, unidade, Dinheiro.centavos(valor)));
        }
        if (itens.isEmpty()) {
            throw new IllegalArgumentException("Nenhum item informado.");
        }
        return itens;
    }

    public static List<Proposta.Etapa> etapas(String texto) {
        List<Proposta.Etapa> etapas = new ArrayList<>();
        for (String linha : linhas(texto, true)) {
            String[] p = linha.split("\\|", 3);
            etapas.add(new Proposta.Etapa(p[0], p.length > 2 ? p[2] : "", p.length > 1 ? p[1] : ""));
        }
        return etapas;
    }

    public static List<String> lista(String texto) {
        List<String> itens = new ArrayList<>();
        for (String linha : linhas(texto, false)) {
            String t = linha.replaceFirst("^[-•*\\d.)\\s]+(?=\\p{L})", "").strip();
            if (!t.isEmpty()) {
                itens.add(t);
            }
        }
        return itens;
    }

    /** Dinheiro opcional: vazio ou "0" é zero. */
    public static long dinheiroOpcional(String texto) {
        if (texto == null || texto.isBlank() || texto.strip().matches("(?i)0+([.,]0+)?|nenhum|sem|não|nao")) {
            return 0;
        }
        return Dinheiro.centavos(texto);
    }

    private static List<String> linhas(String texto, boolean comColunas) {
        List<String> r = new ArrayList<>();
        if (texto == null) {
            return r;
        }
        for (String l : texto.split(comColunas ? "\\R|;[ \\t]*(?=[^|;\\r\\n]*\\|)" : (texto.contains("\n") ? "\\R" : ";"))) {
            if (!l.isBlank()) {
                r.add(l.strip());
            }
        }
        return r;
    }
}
