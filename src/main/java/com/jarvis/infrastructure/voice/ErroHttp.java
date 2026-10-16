package com.jarvis.infrastructure.voice;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;

/**
 * Extrai uma mensagem legível das respostas de erro da OpenAI ({@code error.message}) e da
 * ElevenLabs ({@code detail.message} ou {@code detail}). Nunca inclui cabeçalhos nem chaves.
 */
public final class ErroHttp {

    private static final int LIMITE_DO_TRECHO = 300;

    private ErroHttp() {
    }

    public static String descrever(ObjectMapper mapper, int status, String corpo) {
        String detalhe = extrair(mapper, corpo);
        return "HTTP " + status + (detalhe.isBlank() ? "" : ": " + detalhe);
    }

    private static String extrair(ObjectMapper mapper, String corpo) {
        if (corpo == null || corpo.isBlank()) {
            return "";
        }
        try {
            JsonNode raiz = mapper.readTree(corpo);
            JsonNode erro = raiz.path("error");
            if (erro.isObject() && erro.hasNonNull("message")) {
                return erro.get("message").asText();
            }
            if (erro.isTextual()) {
                return erro.asText();
            }
            JsonNode detalhe = raiz.path("detail");
            if (detalhe.isObject() && detalhe.hasNonNull("message")) {
                return detalhe.get("message").asText();
            }
            if (detalhe.isTextual()) {
                return detalhe.asText();
            }
        } catch (IOException ignorado) {
            // corpo não é JSON: cai no trecho cru abaixo
        }
        return corpo.length() > LIMITE_DO_TRECHO ? corpo.substring(0, LIMITE_DO_TRECHO) + "…" : corpo;
    }
}
