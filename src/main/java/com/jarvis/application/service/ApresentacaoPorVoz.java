package com.jarvis.application.service;

import com.jarvis.domain.texto.Textos;

import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reconhece quando alguém se apresenta ("sou a Natália", "é a Natália") ou fala de si mesmo ("eu sou o criador..."). */
final class ApresentacaoPorVoz {

    private static final Pattern NOME = Pattern.compile(
            "(?iu)(?<![\\p{L}])(?:aqui\\s+é|meu\\s+nome\\s+é|me\\s+chamo|sou|é)\\s+(?:a\\s+|o\\s+)?(?:sua\\s+|seu\\s+)?((?-i:\\p{Lu}\\p{L}{2,}))(?![\\p{L}])");
    private static final Pattern SOBRE_SI = Pattern.compile(
            "(?iu)(?<![\\p{L}])(?:eu\\s+sou|meu\\s+nome\\s+é|me\\s+chamo|eu\\s+(?:te\\s+)?criei|eu\\s+moro|eu\\s+nasci|eu\\s+trabalho|eu\\s+gosto|eu\\s+estudo)(?![\\p{L}])");
    private static final Set<String> NAO_E_NOME = Set.of("isso", "aqui", "para", "muito", "bom", "boa", "tudo", "hora", "tarde", "noite",
            "dia", "criador", "dono", "usuario", "usuário", "jarvis", "sim", "nao", "não", "algo", "assim", "tipo", "bem", "mal", "cedo");

    private ApresentacaoPorVoz() {
    }

    /** O nome dito em uma apresentação curta, se houver. */
    static Optional<String> nomeDe(String frase) {
        if (frase == null || frase.length() > 60) {
            return Optional.empty();
        }
        Matcher m = NOME.matcher(frase.replaceFirst("(?iu)^\\s*jarvis[\\s,.!?:;-]*", ""));
        while (m.find()) {
            String nome = m.group(1);
            if (!NAO_E_NOME.contains(nome.toLowerCase())) {
                return Optional.of(nome.substring(0, 1).toUpperCase() + nome.substring(1).toLowerCase());
            }
        }
        return Optional.empty();
    }

    private static final Pattern NOME_DO_DONO = Pattern.compile(
            "(?iu)(?<![\\p{L}])(?:eu\\s+sou|meu\\s+nome\\s+é|me\\s+chamo|pode\\s+me\\s+chamar\\s+de)\\s+(?:a\\s+|o\\s+|de\\s+)?((?-i:\\p{Lu}\\p{L}{2,}))(?![\\p{L}])");

    /** "Eu sou o Ian", "meu nome é Ian", "me chamo Ian": quem fala se apresentando em primeira pessoa. */
    static Optional<String> nomeDoDono(String frase) {
        if (frase == null || frase.length() > 80) {
            return Optional.empty();
        }
        Matcher m = NOME_DO_DONO.matcher(frase.replaceFirst("(?iu)^\\s*jarvis[\\s,.!?:;-]*", ""));
        while (m.find()) {
            String nome = m.group(1);
            if (!NAO_E_NOME.contains(nome.toLowerCase())) {
                return Optional.of(nome.substring(0, 1).toUpperCase() + nome.substring(1).toLowerCase());
            }
        }
        return Optional.empty();
    }

    static boolean falaDeSiMesmo(String frase) {
        return frase != null && SOBRE_SI.matcher(frase).find();
    }

    /** Ian, Yan e Iann são o mesmo nome para quem escuta: o Whisper escreve do jeito que ouve. */
    static boolean mesmoNome(String a, String b) {
        return a != null && b != null && chave(a).equals(chave(b));
    }

    private static String chave(String nome) {
        return Textos.normalizar(nome).replace('y', 'i').replaceAll("(.)\\1+", "$1").replaceAll("[^a-z]", "");
    }
}
