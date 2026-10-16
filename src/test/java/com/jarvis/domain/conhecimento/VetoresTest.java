package com.jarvis.domain.conhecimento;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VetoresTest {

    @Test
    void vetorLexicoTemTamanhoUmEEhDeterministico() {
        float[] a = VetorLexico.de("O contrato do fornecedor vence em março");
        float[] b = VetorLexico.de("O contrato do fornecedor vence em março");

        assertEquals(VetorLexico.DIMENSOES, a.length);
        assertEquals(1.0, Similaridade.cosseno(a, a), 0.0001);
        assertEquals(1.0, Similaridade.cosseno(a, b), 0.0001);
    }

    @Test
    void textoSemPalavrasUteisDaVetorZerado() {
        float[] vazio = VetorLexico.de("o a de");

        assertEquals(0.0, Similaridade.cosseno(vazio, vazio), 0.0001);
    }

    @Test
    void textosParecidosPontuamMaisQueTextosSemRelacao() {
        float[] consulta = VetorLexico.de("contrato do fornecedor");
        float[] relacionado = VetorLexico.de("O contrato do fornecedor vence em março e precisa de revisão");
        float[] semRelacao = VetorLexico.de("Receita de bolo de banana com canela e açúcar mascavo");

        assertTrue(Similaridade.cosseno(consulta, relacionado) > 0.4);
        assertTrue(Similaridade.cosseno(consulta, semRelacao) < 0.15);
    }

    @Test
    void acentoCaixaEPluralNaoAtrapalham() {
        float[] a = VetorLexico.de("Reuniões de EQUIPE");
        float[] b = VetorLexico.de("reuniao equipe");

        assertEquals(1.0, Similaridade.cosseno(a, b), 0.0001);
    }

    @Test
    void ordemDasPalavrasImportaUmPouco() {
        float[] a = VetorLexico.de("banco de dados");
        float[] b = VetorLexico.de("dados do banco");
        float[] c = VetorLexico.de("banco dados");

        assertTrue(Similaridade.cosseno(a, c) > Similaridade.cosseno(a, b));
    }

    @Test
    void normalizarEcossenoComTamanhosDiferentes() {
        float[] n = Similaridade.normalizar(new float[]{3, 4});

        assertEquals(0.6, n[0], 0.0001);
        assertEquals(0.8, n[1], 0.0001);
        assertEquals(0.0, Similaridade.cosseno(n, new float[]{1, 0, 0}), 0.0001);
        assertEquals(0.0, Similaridade.cosseno(null, n), 0.0001);
        assertEquals(0.0, Similaridade.normalizar(new float[]{0, 0})[0], 0.0001);
    }
}
