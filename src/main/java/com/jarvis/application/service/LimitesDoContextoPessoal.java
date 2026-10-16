package com.jarvis.application.service;

/**
 * Quanto do universo pessoal entra no prompt a cada mensagem.
 *
 * @param caracteresDePessoas máximo de caracteres do panorama de pessoas
 * @param perguntasPorVez     máximo de perguntas sugeridas ao General por mensagem
 */
public record LimitesDoContextoPessoal(int caracteresDePessoas, int perguntasPorVez) {
}
