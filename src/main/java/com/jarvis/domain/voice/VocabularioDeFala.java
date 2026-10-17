package com.jarvis.domain.voice;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * O vocabulário do dono: nomes das pessoas, times, termos da rotina. Serve ao reconhecimento de fala
 * de dois jeitos: (1) vira a "dica" que o Whisper recebe junto do áudio, o que faz ele escrever
 * "Natália" e "Santos" certos; (2) corrige o que ainda escapar: correções escritas à mão
 * ("gar vis=>Jarvis") e nomes quase certos ("Natalia", "Natalie" -> "Natália").
 */
public final class VocabularioDeFala {

    private static final int LIMITE_DA_DICA = 700;
    private static final Pattern PALAVRA = Pattern.compile("\\p{L}[\\p{L}\\p{N}'-]*");

    private final String dicaBase;
    private final Supplier<List<String>> termos;
    private final Map<Pattern, String> correcoes = new LinkedHashMap<>();

    /**
     * @param dicaBase  frase de apoio fixa
     * @param termos    nomes e termos; consultado a cada transcrição (as pessoas mudam durante o uso)
     * @param correcoes linhas "errado=>certo"
     */
    public VocabularioDeFala(String dicaBase, Supplier<List<String>> termos, List<String> correcoes) {
        this.dicaBase = dicaBase == null ? "" : dicaBase.strip();
        this.termos = termos == null ? List::of : termos;
        if (correcoes != null) {
            for (String linha : correcoes) {
                int i = linha == null ? -1 : linha.indexOf("=>");
                if (i > 0 && i < linha.length() - 2) {
                    String errado = linha.substring(0, i).strip();
                    String certo = linha.substring(i + 2).strip();
                    if (!errado.isEmpty() && !certo.isEmpty()) {
                        this.correcoes.put(Pattern.compile("(?iu)(?<![\\p{L}\\p{N}])" + Pattern.quote(errado) + "(?![\\p{L}\\p{N}])"), certo);
                    }
                }
            }
        }
    }

    private List<String> termosAtuais() {
        Set<String> unicos = new LinkedHashSet<>();
        try {
            for (String t : termos.get()) {
                if (t != null && !t.isBlank()) {
                    unicos.add(t.strip());
                }
            }
        } catch (RuntimeException e) {
            // sem os nomes, ainda dá para transcrever
        }
        return new ArrayList<>(unicos);
    }

    /** O texto de apoio para o Whisper: a frase base mais os nomes e termos do dono. */
    public String dica() {
        List<String> lista = termosAtuais();
        if (lista.isEmpty()) {
            return dicaBase;
        }
        StringBuilder sb = new StringBuilder(dicaBase);
        if (!dicaBase.isEmpty() && !dicaBase.endsWith(".")) {
            sb.append('.');
        }
        sb.append(" Nomes e termos: ");
        boolean primeiro = true;
        for (String t : lista) {
            if (sb.length() + t.length() + 2 > LIMITE_DA_DICA) {
                break;
            }
            sb.append(primeiro ? "" : ", ").append(t);
            primeiro = false;
        }
        return sb.append('.').toString().strip();
    }

    /** Aplica o corretor do nome "Jarvis", as correções escritas à mão e o ajuste de nomes quase certos. */
    public String corrigir(String texto) {
        String saida = CorretorDoNomeNaFala.corrigir(texto);
        if (saida == null || saida.isBlank()) {
            return saida == null ? "" : saida;
        }
        for (Map.Entry<Pattern, String> c : correcoes.entrySet()) {
            saida = c.getKey().matcher(saida).replaceAll(Matcher.quoteReplacement(c.getValue()));
        }
        return ajustarNomes(saida, termosAtuais());
    }

    /**
     * Palavra igual a um termo sem os acentos vira o termo ("natalia" -> "Natália"); palavra com inicial
     * maiúscula a uma letra de distância de um termo comprido também ("Natalie" -> "Natália").
     */
    static String ajustarNomes(String texto, List<String> termos) {
        List<String> palavras = termos.stream().filter(t -> !t.contains(" ") && t.length() >= 4).toList();
        if (palavras.isEmpty()) {
            return texto;
        }
        Matcher m = PALAVRA.matcher(texto);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String palavra = m.group();
            String troca = palavra;
            String np = normalizar(palavra);
            for (String termo : palavras) {
                String nt = normalizar(termo);
                if (np.equals(nt)) {
                    troca = termo;
                    break;
                }
                if (termo.length() >= 6 && palavra.length() >= 5 && Character.isUpperCase(palavra.charAt(0))
                        && np.charAt(0) == nt.charAt(0) && Math.abs(np.length() - nt.length()) <= 1 && distancia(np, nt) == 1) {
                    troca = termo;
                    break;
                }
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(troca));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String normalizar(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    /** Distância de edição (inserir, apagar ou trocar uma letra). */
    static int distancia(String a, String b) {
        int[] anterior = new int[b.length() + 1];
        int[] atual = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            anterior[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            atual[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int custo = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                atual[j] = Math.min(Math.min(atual[j - 1] + 1, anterior[j] + 1), anterior[j - 1] + custo);
            }
            int[] t = anterior;
            anterior = atual;
            atual = t;
        }
        return anterior[b.length()];
    }
}
