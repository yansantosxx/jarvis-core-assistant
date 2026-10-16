package com.jarvis.domain.github;

import java.util.regex.Pattern;

/**
 * Pedido de criação de repositório. Valida o nome antes de qualquer chamada de rede.
 */
public record NovoRepositorio(String nome, String descricao, boolean privado) {

    private static final Pattern NOME_VALIDO = Pattern.compile("[A-Za-z0-9._-]{1,100}");

    public NovoRepositorio {
        if (nome == null || !NOME_VALIDO.matcher(nome.trim()).matches()
                || nome.trim().equals(".") || nome.trim().equals("..")) {
            throw new IllegalArgumentException(
                    "Nome de repositório inválido. Use apenas letras, números, '.', '-' e '_' (até 100 caracteres), sem espaços.");
        }
        nome = nome.trim();
        descricao = descricao == null ? "" : descricao.trim();
    }
}
