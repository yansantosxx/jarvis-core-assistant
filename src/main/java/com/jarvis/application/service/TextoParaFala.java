package com.jarvis.application.service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Prepara o texto de uma resposta para ser FALADO como numa conversa: tira endereços de internet
 * (que a voz soletraria como palavras soltas), marcações de markdown, marcadores de lista e a
 * linha de fontes. O que fica no chat continua inteiro; só a fala é enxuta.
 */
public final class TextoParaFala {

    static final int LIMITE_DE_CARACTERES = 420;
    static final int LIMITE_COM_TABELA = 160;

    private static final Pattern LINK_MARKDOWN = Pattern.compile("\\[([^\\]]+)]\\([^)]*\\)");
    private static final Pattern LINHA_DE_FONTES = Pattern.compile("(?imu)^\\s*(?:fontes?|links?|sites?|refer[êe]ncias?)\\s*:.*$");
    private static final Pattern LINHA_DE_GRAFICO = Pattern.compile("(?imu)^\\s*gr[áa]fico\\s*:.*$");
    private static final Pattern ENDERECO = Pattern.compile("(?iu)\\b(?:https?://|www\\.)[^\\s)\\]>\"']+");
    private static final Pattern DOMINIO = Pattern.compile(
            "(?iu)(?<![\\p{L}\\p{N}@.])(?:[a-z0-9-]+\\.)+(?:com|org|net|gov|edu|io|app|dev|info|br|pt|es|us|uk|ai|tv|me)(?:\\.[a-z]{2})?(?:/[^\\s)\\]>\"']*)?(?![\\p{L}\\p{N}])");
    private static final Pattern EMAIL = Pattern.compile("(?iu)\\b[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+\\b");
    private static final Pattern MARCADOR_DE_LISTA = Pattern.compile("(?m)^\\s*(?:[-*•–—]|\\d{1,2}[.)])\\s+");
    private static final Pattern MARCAS = Pattern.compile("[*`#>~|]+");
    private static final Pattern EMOJIS = Pattern.compile("[\\p{So}\\p{Cs}\\u200d\\ufe0f]+");
    private static final Pattern PARENTESES_VAZIOS = Pattern.compile("\\(\\s*[,;:-]?\\s*\\)");
    private static final Pattern ESPACOS = Pattern.compile("[ \\t\\u00a0]+");

    private TextoParaFala() {
    }

    public static String limpar(String texto) {
        if (texto == null) {
            return "";
        }
        // tabelas são para os olhos: a voz fica com o texto em volta
        String limpo = com.jarvis.domain.texto.TabelasDeTexto.semTabelas(texto);
        boolean tinhaTabela = com.jarvis.domain.texto.TabelasDeTexto.temTabela(texto);
        limpo = LINK_MARKDOWN.matcher(limpo).replaceAll("$1");
        limpo = LINHA_DE_FONTES.matcher(limpo).replaceAll(" ");
        limpo = LINHA_DE_GRAFICO.matcher(limpo).replaceAll(" ");
        limpo = ENDERECO.matcher(limpo).replaceAll(" ");
        limpo = EMAIL.matcher(limpo).replaceAll(" ");
        limpo = DOMINIO.matcher(limpo).replaceAll(m -> Matcher.quoteReplacement(nomeDoSite(m.group())));
        limpo = MARCADOR_DE_LISTA.matcher(limpo).replaceAll("");
        limpo = MARCAS.matcher(limpo).replaceAll(" ");
        limpo = EMOJIS.matcher(limpo).replaceAll(" ");
        limpo = limpo.replace('_', ' ');
        limpo = PARENTESES_VAZIOS.matcher(limpo).replaceAll(" ");
        // cada linha vira uma frase: sem pontuação entre elas, a voz emendaria os itens numa fala só
        StringBuilder frases = new StringBuilder();
        for (String linha : limpo.split("\\R")) {
            String l = ESPACOS.matcher(linha).replaceAll(" ").strip();
            l = l.replaceAll("^[,;:.\\s-]+", "").replaceAll("[,;:\\s-]+$", "").replaceAll("\\s+([,.;:!?])", "$1");
            if (l.length() < 2 || l.matches("[\\p{Punct}\\s]*")) {
                continue;
            }
            if (frases.length() > 0) {
                char ultimo = frases.charAt(frases.length() - 1);
                frases.append(".!?…,;".indexOf(ultimo) >= 0 ? " " : ". ");
            }
            frases.append(l);
        }
        limpo = frases.toString().replaceAll("\\s+", " ").replaceAll(":\\s*\\.", ".").strip();
        if (tinhaTabela) {
            // resposta com tabela: a voz só abre o assunto e manda olhar a tela, nunca lê o relatório
            String abertura = limpo.length() > LIMITE_COM_TABELA ? cortarNoFimDeUmaFrase(limpo, LIMITE_COM_TABELA) : limpo;
            return (abertura.isEmpty() ? "" : abertura + " ") + "Os detalhes estão na tela.";
        }
        if (limpo.length() > LIMITE_DE_CARACTERES) {
            limpo = cortarNoFimDeUmaFrase(limpo, LIMITE_DE_CARACTERES);
        }
        return limpo;
    }

    /** "ge.globo.com/sp/santos" -> "globo"; "www.espn.com.br" -> "espn": o nome do site, não o endereço. */
    static String nomeDoSite(String dominio) {
        String host = dominio.replaceFirst("(?i)^https?://", "").replaceFirst("/.*$", "").toLowerCase();
        String[] partes = host.split("\\.");
        int fim = partes.length;
        while (fim > 1 && partes[fim - 1].matches("com|org|net|gov|edu|br|pt|es|us|uk|io|app|dev|info|ai|tv|me|[a-z]{2}")) {
            fim--;
        }
        String nome = partes[Math.max(0, fim - 1)];
        return nome.isEmpty() ? "" : Character.toUpperCase(nome.charAt(0)) + nome.substring(1);
    }

    private static String cortarNoFimDeUmaFrase(String texto, int limite) {
        String trecho = texto.substring(0, limite);
        int fim = Math.max(trecho.lastIndexOf(". "), Math.max(trecho.lastIndexOf("! "), trecho.lastIndexOf("? ")));
        return (fim > 0 ? trecho.substring(0, fim + 1) : trecho).trim();
    }
}
