package com.jarvis.application.service;

import com.jarvis.domain.memoria.MemoriaService;

import java.util.LinkedHashSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Cuida do que a memória guarda sobre o próprio dono: arruma o nome, não anota pergunta como fato e responde "quem sou eu?" curto. */
final class AnotacoesDoDono {

    static final String PREFIXO_AUTOMATICO = "O usuário disse:";
    static final String PREFIXO_DO_NOME = "O nome do dono do Jarvis";
    private static final int MAXIMO_DE_FATOS = 6;
    private static final int MAXIMO_POR_FATO = 140;
    private static final Pattern PALAVRA = Pattern.compile("\\p{L}+");
    private static final Pattern EH_DE_NOME = Pattern.compile("(?iu)(?<![\\p{L}])(nome|sou|chamo|chama|chamar)(?![\\p{L}])");

    private AnotacoesDoDono() {
    }

    /** Só afirmação vira anotação automática: "você me conhece?" é pergunta, não fato sobre o dono. */
    static boolean ehFato(String fala) {
        return fala != null && !fala.contains("?");
    }

    /**
     * Arruma a memória quando o dono diz o nome: apaga anotações com o nome em outra grafia (Ian -> Yan), as repetidas
     * "o nome do dono é ..." e as perguntas que foram anotadas por engano como se fossem fatos.
     */
    static void limpar(MemoriaService memoria, String nome) {
        for (var m : memoria.listar()) {
            String t = m.texto();
            boolean automatica = t.startsWith(PREFIXO_AUTOMATICO);
            boolean apagar = t.startsWith(PREFIXO_DO_NOME)
                    || (grafiaDiferente(t, nome) && (automatica || EH_DE_NOME.matcher(t).find()))
                    || (automatica && t.contains("?"));
            if (apagar) {
                try {
                    memoria.esquecer(m.id());
                } catch (RuntimeException e) {
                    // já não existe: o objetivo era justamente não ter
                }
            }
        }
    }

    private static boolean grafiaDiferente(String texto, String nome) {
        Matcher achado = PALAVRA.matcher(texto);
        while (achado.find()) {
            String w = achado.group();
            if (w.length() >= 3 && !w.equals(nome) && ApresentacaoPorVoz.mesmoNome(w, nome)) {
                return true;
            }
        }
        return false;
    }

    /** O nome primeiro e só o que está de fato guardado, sem repetição, sem pergunta e curto. */
    static String resumo(MemoriaService memoria, String nome) {
        StringBuilder r = new StringBuilder();
        if (nome != null) {
            r.append("Você é ").append(nome).append(". ");
        }
        LinkedHashSet<String> fatos = new LinkedHashSet<>();
        for (var m : memoria.listar()) {
            String t = m.texto().strip();
            if (t.startsWith(PREFIXO_DO_NOME) || t.contains("?")) {
                continue;
            }
            fatos.add(t.length() > MAXIMO_POR_FATO ? t.substring(0, MAXIMO_POR_FATO).strip() + "..." : t);
            if (fatos.size() == MAXIMO_DE_FATOS) {
                break;
            }
        }
        if (fatos.isEmpty()) {
            r.append(nome == null ? "Ainda não sei nada sobre você. Diga \"eu sou ...\" ou \"anote que ...\"." : "Fora isso, não tenho nada anotado.");
            return r.toString();
        }
        r.append("O que tenho anotado, nada além:\n");
        fatos.forEach(f -> r.append("- ").append(f).append('\n'));
        return r.append("Se algo estiver errado, diga \"esqueça ...\" que eu apago.").toString();
    }
}
