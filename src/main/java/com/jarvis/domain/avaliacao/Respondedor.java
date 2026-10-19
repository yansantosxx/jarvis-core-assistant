package com.jarvis.domain.avaliacao;

/** Quem responde às perguntas do teste: o modelo que estiver aceso, com as instruções do Jarvis e sem memória de conversa. */
@FunctionalInterface
public interface Respondedor {

    String responder(String instrucoes, String pergunta) throws Exception;
}
