package com.jarvis.domain.memoria;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FiltroDeSegredosTest {

    @Test
    void barraChavesETokensConhecidos() {
        assertTrue(FiltroDeSegredos.contemSegredo("minha chave é sk-abcdefghijklmnop1234567890"));
        assertTrue(FiltroDeSegredos.contemSegredo("token ghp_abcdefghijklmnopqrstuvwxyz0123456789"));
        assertTrue(FiltroDeSegredos.contemSegredo("github_pat_11AKSBI7A0abcdefghijklmnopqrstuv"));
        assertTrue(FiltroDeSegredos.contemSegredo("aws AKIAABCDEFGHIJKLMNOP"));
        assertTrue(FiltroDeSegredos.contemSegredo("a8f5f167f44f4964e6c998dee827110c1234abcd"));
    }

    @Test
    void barraSenhasDitasComPalavraEValor() {
        assertTrue(FiltroDeSegredos.contemSegredo("Minha senha é abc123"));
        assertTrue(FiltroDeSegredos.contemSegredo("a senha do wifi é casa2024"));
        assertTrue(FiltroDeSegredos.contemSegredo("password: hunter2"));
        assertTrue(FiltroDeSegredos.contemSegredo("api key = xyz"));
        assertTrue(FiltroDeSegredos.contemSegredo("o pin é 4321"));
    }

    @Test
    void barraCartaoECpf() {
        assertTrue(FiltroDeSegredos.contemSegredo("cartão 4111 1111 1111 1111"));
        assertTrue(FiltroDeSegredos.contemSegredo("cartão 4111-1111-1111-1111"));
        assertTrue(FiltroDeSegredos.contemSegredo("meu CPF é 123.456.789-09"));
        assertTrue(FiltroDeSegredos.contemSegredo("cpf 12345678909"));
    }

    @Test
    void deixaPassarTextoNormal() {
        assertFalse(FiltroDeSegredos.contemSegredo("Prefere reuniões à tarde"));
        assertFalse(FiltroDeSegredos.contemSegredo("Não gosta de trocar de senha com frequência"));
        assertFalse(FiltroDeSegredos.contemSegredo("Aniversário da Ana em 12/03; filha da Maria"));
        assertFalse(FiltroDeSegredos.contemSegredo("Reunião com o cliente em 2026-10-16 às 12:00"));
        assertFalse(FiltroDeSegredos.contemSegredo("Mora em São Paulo, trabalha com Java desde 2015"));
        assertFalse(FiltroDeSegredos.contemSegredo(""));
        assertFalse(FiltroDeSegredos.contemSegredo(null));
    }
}
