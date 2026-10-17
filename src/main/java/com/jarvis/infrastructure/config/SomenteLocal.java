package com.jarvis.infrastructure.config;

import java.net.URI;
import java.util.Locale;

/**
 * Garante que os serviços de IA (modelo de linguagem, ouvido) estão no próprio computador. Se alguém apontar
 * o endereço do Ollama ou do whisper.cpp para a internet (por uma variável de ambiente, por exemplo), o Jarvis
 * recusa abrir: as conversas e as pessoas da sua vida nunca saem da máquina.
 */
public final class SomenteLocal {

    private SomenteLocal() {
    }

    /** @throws IllegalStateException se o endereço não for da própria máquina */
    public static void exigir(String endereco, String servico) {
        if (!ehLocal(endereco)) {
            throw new IllegalStateException("Recusei " + servico + " em \"" + endereco + "\": o Jarvis só usa IA no próprio computador "
                    + "(localhost ou 127.0.0.1), para que suas informações pessoais nunca saiam daqui.");
        }
    }

    /** No modo privado, só a opção local pode ser a acesa ao abrir. */
    public static void exigirOpcaoLocal(String escolhida, String idLocal, String peca) {
        if (escolhida != null && !escolhida.equalsIgnoreCase(idLocal)) {
            throw new IllegalStateException("Recusei " + peca + " = \"" + escolhida + "\": o modo privado (jarvis.privacidade.somente-local) "
                    + "só aceita a opção local \"" + idLocal + "\", para que suas informações pessoais nunca saiam do computador.");
        }
    }

    static boolean ehLocal(String endereco) {
        if (endereco == null || endereco.isBlank()) {
            return false;
        }
        String host;
        try {
            host = URI.create(endereco.strip()).getHost();
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (host == null) {
            return false;
        }
        String h = host.toLowerCase(Locale.ROOT);
        if (h.startsWith("[") && h.endsWith("]")) {
            h = h.substring(1, h.length() - 1);
        }
        return h.equals("localhost") || h.equals("::1") || h.equals("0:0:0:0:0:0:0:1") || h.matches("127(\\.\\d{1,3}){3}");
    }
}
