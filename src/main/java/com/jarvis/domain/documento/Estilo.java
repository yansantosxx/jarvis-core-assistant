package com.jarvis.domain.documento;

import java.util.Locale;

/**
 * A aparência do documento: o layout (A, B ou C, diferentes para orçamento e para proposta) e as cores.
 * A cor principal pinta faixas, destaques e marcadores; a cor dos campos pinta o cabeçalho das tabelas e o total
 * (sem ela, usa um tom mais escuro da principal).
 */
public record Estilo(Layout layout, String corPrincipal, String corDosCampos) {

    public static final String COR_PADRAO = "#0E7490";

    public enum Layout {
        A, B, C;

        public static Layout de(String texto) {
            String t = texto == null ? "" : texto.strip().toUpperCase(Locale.ROOT).replaceAll("^(LAYOUT|MODELO|OP[ÇC][ÃA]O)\\s*", "");
            for (Layout l : values()) {
                if (t.matches(l.name() + "(?![\\p{L}]).*")) {
                    return l;
                }
            }
            throw new IllegalArgumentException("Layout \"" + texto + "\" não existe. Escolha A, B ou C.");
        }
    }

    public Estilo {
        layout = layout == null ? Layout.A : layout;
        corPrincipal = corPrincipal == null || corPrincipal.isBlank() ? COR_PADRAO : Cores.hex(corPrincipal);
        corDosCampos = corDosCampos == null || corDosCampos.isBlank() ? "" : Cores.hex(corDosCampos);
    }

    public static Estilo padrao() {
        return new Estilo(Layout.A, COR_PADRAO, "");
    }

    /** O nome e a descrição de cada layout, para o Jarvis oferecer ao usuário. */
    public static String descricao(Proposta.Tipo tipo, Layout layout) {
        if (tipo == Proposta.Tipo.ORCAMENTO) {
            return switch (layout) {
                case A -> "A, Clássico: cartões de cliente e total no topo, tabela com cabeçalho escuro e zebra";
                case B -> "B, Minimalista: fundo branco, título serifado e só filetes finos, sem blocos de cor";
                case C -> "C, Faixa colorida: cabeçalho em faixa de cor cheia e indicadores de total, validade e prazo";
            };
        }
        return switch (layout) {
            case A -> "A, Executivo: faixa lateral colorida, seções numeradas e bloco de aceite com assinaturas";
            case B -> "B, Com capa: capa inteira com o título, depois páginas internas enxutas em estilo editorial";
            case C -> "C, Moderno: grande faixa de cor com o título dentro, indicadores e tabelas em tom claro";
        };
    }
}
