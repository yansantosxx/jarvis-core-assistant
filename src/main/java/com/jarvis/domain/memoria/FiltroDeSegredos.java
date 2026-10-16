package com.jarvis.domain.memoria;

import com.jarvis.domain.texto.Textos;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Impede que o Jarvis grave dados sensíveis na memória: senhas, tokens, chaves de API, números
 * de cartão e CPF. A memória inteira vai para o prompt do modelo (e, com lâmpadas de nuvem,
 * para o provedor), então isso precisa ser barrado antes de gravar.
 */
public final class FiltroDeSegredos {

    private static final List<Pattern> PADROES_DE_VALOR = List.of(
            Pattern.compile("sk-[A-Za-z0-9_-]{16,}"),
            Pattern.compile("gh[pousr]_[A-Za-z0-9]{20,}"),
            Pattern.compile("github_pat_[A-Za-z0-9_]{20,}"),
            Pattern.compile("AKIA[0-9A-Z]{16}"),
            Pattern.compile("xox[baprs]-[A-Za-z0-9-]{10,}"),
            Pattern.compile("AIza[0-9A-Za-z_-]{30,}"),
            Pattern.compile("eyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}"),
            // sequência longa misturando letras e números: chave, hash ou token
            Pattern.compile("(?=[A-Za-z0-9_-]*\\d)(?=[A-Za-z0-9_-]*[A-Za-z])[A-Za-z0-9_-]{32,}"),
            // número de cartão: 13 a 19 dígitos, com espaços ou hífens
            Pattern.compile("\\b(?:\\d[ -]?){12,18}\\d\\b"),
            // CPF
            Pattern.compile("\\b\\d{3}\\.?\\d{3}\\.?\\d{3}-?\\d{2}\\b"));

    /** "minha senha de wifi é X", "token: X", "api key = X" (aplicado ao texto normalizado). */
    private static final Pattern ATRIBUICAO_DE_SEGREDO = Pattern.compile(
            "\\b(?:senha|password|passwd|token|secret|segredo|api key|apikey|chave de api|cvv|pin)\\b"
                    + "(?: \\w+){0,3}? (?:e|eh|is|sao|foi|=|:) \\S+");

    private FiltroDeSegredos() {
    }

    public static boolean contemSegredo(String texto) {
        if (texto == null || texto.isBlank()) {
            return false;
        }
        for (Pattern padrao : PADROES_DE_VALOR) {
            if (padrao.matcher(texto).find()) {
                return true;
            }
        }
        String normalizado = Textos.semAcento(texto).toLowerCase(Locale.ROOT)
                .replace("=", " = ").replace(":", " : ").replaceAll("\\s+", " ");
        return ATRIBUICAO_DE_SEGREDO.matcher(normalizado).find();
    }
}
