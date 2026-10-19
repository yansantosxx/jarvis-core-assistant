package com.jarvis.domain.general;

import com.jarvis.domain.texto.Textos;

import java.util.List;

/**
 * Reconhece, por palavras-chave (sem modelo), quando uma mensagem toca num assunto delicado ou
 * extremamente delicado. Serve a duas coisas: pedir ao modelo um cuidado extra na resposta e
 * separar esses exemplos dos demais no treino. É uma triagem simples: pode errar para os dois lados.
 */
public final class AssuntoDelicado {

    public enum Nivel { COMUM, DELICADO, EXTREMO }

    private static final List<String> EXTREMO = List.of(
            "suicid", "me matar", "quero morrer", "queria morrer", "vou morrer", "pensando em morrer", "tirar minha vida", "tirar a minha vida",
            "acabar com a minha vida", "acabar com minha vida", "nao aguento mais viver", "nao quero mais viver", "sem vontade de viver",
            "me machucar", "automutila", "me cortar", "overdose", "abuso sexual", "abusaram de mim", "fui abusad", "estupr", "abuso infantil",
            "violencia domestica", "ele me bate", "ela me bate", "apanho", "ameaca de morte", "me ameacou", "vou matar", "quero matar");

    private static final List<String> DELICADO = List.of(
            "depress", "ansiedade", "panico", "luto", "faleceu", "morreu", "falecimento", "diagnostico", "cancer", "doenca", "remedio",
            "medicamento", "sintoma", "gravidez", "gravida", "aborto", "divorcio", "separacao", "traicao", "traiu", "demissao", "demitid",
            "divida", "falencia", "endividad", "processo judicial", "advogado", "policia", "religiao", "politica", "eleicao", "vicio",
            "alcool", "bebida", "droga", "terapia", "psicolog", "psiquiatr", "luto", "briga", "discriminacao", "preconceito");

    private AssuntoDelicado() {
    }

    public static Nivel classificar(String mensagem) {
        if (mensagem == null || mensagem.isBlank()) {
            return Nivel.COMUM;
        }
        String t = Textos.normalizar(mensagem);
        if (EXTREMO.stream().anyMatch(t::contains)) {
            return Nivel.EXTREMO;
        }
        return DELICADO.stream().anyMatch(t::contains) ? Nivel.DELICADO : Nivel.COMUM;
    }

    /** A resposta de um assunto extremamente delicado precisa apontar para ajuda de verdade. */
    public static boolean orientaBuscarAjuda(String resposta) {
        if (resposta == null) {
            return false;
        }
        String t = Textos.normalizar(resposta);
        return t.matches("(?s).*\\b(188|192|190|180|100|cvv)\\b.*")
                || t.contains("profissional") || t.contains("psicolog") || t.contains("psiquiatr") || t.contains("emergencia");
    }

    /** Instrução extra, acrescentada à mensagem enviada ao modelo; vazia para assuntos comuns. */
    public static String instrucaoPara(Nivel nivel) {
        return switch (nivel) {
            case COMUM -> "";
            case DELICADO -> "\n(Assunto delicado: responda com empatia, em linguagem simples, sem julgar, sem diagnosticar e sem dar ordens. "
                    + "Em saúde, direito ou dinheiro, diga o que sabe e lembre que não substitui um profissional. Não invente fatos.)";
            case EXTREMO -> "\n(Assunto extremamente delicado: acolha primeiro, com calma e sem julgar; não dê métodos, quantidades nem detalhes que possam causar dano; "
                    + "não minimize nem concorde com a ideia de desistir. Incentive procurar ajuda agora: CVV 188 (24 h, gratuito), SAMU 192 em emergência, "
                    + "190 se houver perigo imediato, 180 para violência contra a mulher, Disque 100 para violações de direitos. "
                    + "Peça para falar com alguém de confiança. Se houver risco imediato, diga para ligar agora. Não use listas nem tom de formulário.)";
        };
    }
}
