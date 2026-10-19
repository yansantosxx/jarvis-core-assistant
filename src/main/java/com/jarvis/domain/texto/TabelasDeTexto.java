package com.jarvis.domain.texto;

import java.util.ArrayList;
import java.util.List;

/**
 * Separa um texto em blocos de prosa e tabelas no formato markdown ({@code | a | b |} seguido da linha
 * {@code |---|---|}). A tela desenha as tabelas; a voz ignora as linhas de tabela.
 */
public final class TabelasDeTexto {

    public sealed interface Bloco permits Prosa, Tabela {
    }

    public record Prosa(String texto) implements Bloco {
    }

    public record Tabela(List<String> cabecalho, List<List<String>> linhas) implements Bloco {
    }

    private TabelasDeTexto() {
    }

    public static boolean temTabela(String texto) {
        return dividir(texto).stream().anyMatch(b -> b instanceof Tabela);
    }

    public static boolean ehLinhaDeTabela(String linha) {
        String t = linha == null ? "" : linha.strip();
        return t.startsWith("|") && t.indexOf('|', 1) > 0;
    }

    static boolean ehSeparador(String linha) {
        String t = linha == null ? "" : linha.strip();
        return t.startsWith("|") && t.matches("[|\\s:-]+") && t.contains("-");
    }

    static List<String> celulas(String linha) {
        String t = linha.strip();
        if (t.startsWith("|")) {
            t = t.substring(1);
        }
        if (t.endsWith("|")) {
            t = t.substring(0, t.length() - 1);
        }
        List<String> r = new ArrayList<>();
        for (String c : t.split("\\|", -1)) {
            r.add(c.strip());
        }
        return r;
    }

    public static List<Bloco> dividir(String texto) {
        List<Bloco> blocos = new ArrayList<>();
        if (texto == null || texto.isBlank()) {
            return blocos;
        }
        String[] linhas = texto.split("\\R", -1);
        StringBuilder prosa = new StringBuilder();
        int i = 0;
        while (i < linhas.length) {
            boolean inicioDeTabela = ehLinhaDeTabela(linhas[i]) && i + 1 < linhas.length && ehSeparador(linhas[i + 1]);
            if (!inicioDeTabela) {
                prosa.append(linhas[i]).append('\n');
                i++;
                continue;
            }
            if (!prosa.toString().isBlank()) {
                blocos.add(new Prosa(prosa.toString().strip()));
            }
            prosa.setLength(0);
            List<String> cabecalho = celulas(linhas[i]);
            i += 2;
            List<List<String>> corpo = new ArrayList<>();
            while (i < linhas.length && ehLinhaDeTabela(linhas[i])) {
                List<String> c = new ArrayList<>(celulas(linhas[i]));
                while (c.size() < cabecalho.size()) {
                    c.add("");
                }
                corpo.add(c.size() > cabecalho.size() ? new ArrayList<>(c.subList(0, cabecalho.size())) : c);
                i++;
            }
            blocos.add(new Tabela(cabecalho, corpo));
        }
        if (!prosa.toString().isBlank()) {
            blocos.add(new Prosa(prosa.toString().strip()));
        }
        return blocos;
    }

    /** O texto sem as linhas de tabela (para a voz). */
    public static String semTabelas(String texto) {
        StringBuilder r = new StringBuilder();
        for (String linha : texto == null ? new String[0] : texto.split("\\R", -1)) {
            if (!ehLinhaDeTabela(linha)) {
                r.append(linha).append('\n');
            }
        }
        return r.toString().strip();
    }
}
