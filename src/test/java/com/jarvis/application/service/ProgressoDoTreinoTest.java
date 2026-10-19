package com.jarvis.application.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgressoDoTreinoTest {

    @Test
    void contaQuantosFaltamEAvisaQuandoJaDaParaTreinar() {
        assertTrue(JarvisApplicationService.progressoDoTreino(1).startsWith("Já são 1 exemplo de 200"));
        assertTrue(JarvisApplicationService.progressoDoTreino(57).contains("57 exemplos de 200"));
        String pronto = JarvisApplicationService.progressoDoTreino(200);
        assertTrue(pronto.contains("já dá para treinar") && pronto.contains("treino/preparar.py"), pronto);
    }
}
