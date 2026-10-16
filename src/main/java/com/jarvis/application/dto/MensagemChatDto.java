package com.jarvis.application.dto;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Uma linha do chat exibida na interface.
 */
public record MensagemChatDto(Remetente remetente, String texto, LocalTime hora) {

    private static final DateTimeFormatter FORMATO_DA_HORA = DateTimeFormatter.ofPattern("HH:mm");

    public enum Remetente {
        VOCE("Você"),
        JARVIS("Jarvis"),
        SISTEMA("Sistema");

        private final String rotulo;

        Remetente(String rotulo) {
            this.rotulo = rotulo;
        }

        public String rotulo() {
            return rotulo;
        }
    }

    public static MensagemChatDto voce(String texto) {
        return new MensagemChatDto(Remetente.VOCE, texto, LocalTime.now());
    }

    public static MensagemChatDto jarvis(String texto) {
        return new MensagemChatDto(Remetente.JARVIS, texto, LocalTime.now());
    }

    public static MensagemChatDto sistema(String texto) {
        return new MensagemChatDto(Remetente.SISTEMA, texto, LocalTime.now());
    }

    /** Texto pronto para a área de chat, por exemplo {@code [14:05] Você: olá}. */
    public String formatar() {
        return "[" + hora.format(FORMATO_DA_HORA) + "] " + remetente.rotulo() + ": " + texto;
    }
}
