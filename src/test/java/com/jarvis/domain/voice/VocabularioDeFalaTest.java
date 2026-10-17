package com.jarvis.domain.voice;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VocabularioDeFalaTest {

    private final VocabularioDeFala vocabulario = new VocabularioDeFala("Conversa em português com o Jarvis.",
            () -> List.of("Natália", "Santos", "Campeonato Brasileiro"), List.of("gar vis=>Jarvis", "linha sem seta"));

    @Test
    void aDicaLevaOsNomesEOsTermosDoDono() {
        String dica = vocabulario.dica();

        assertTrue(dica.startsWith("Conversa em português com o Jarvis."), dica);
        assertTrue(dica.contains("Natália") && dica.contains("Campeonato Brasileiro"), dica);
    }

    @Test
    void nomeSemAcentoOuQuaseCertoVoltaAoNomeCadastrado() {
        assertEquals("A Natália ligou.", vocabulario.corrigir("A Natalia ligou."));
        assertEquals("A Natália ligou.", vocabulario.corrigir("A Natalie ligou."));
    }

    @Test
    void palavraComumNaoEhTrocadaPorNome() {
        assertEquals("O santo do dia e a natureza.", vocabulario.corrigir("O santo do dia e a natureza."));
    }

    @Test
    void correcaoManualEONomeDoJarvisSaoAplicados() {
        assertEquals("Jarvis, abre a agenda", vocabulario.corrigir("Já avisou, abre a agenda"));
        assertEquals("Jarvis liga a luz", vocabulario.corrigir("gar vis liga a luz"));
    }

    @Test
    void semTermosADicaEAFraseBase() {
        assertEquals("Oi.", new VocabularioDeFala("Oi.", List::of, List.of()).dica());
    }

    @Test
    void falhaAoListarNomesNaoQuebraATranscricao() {
        VocabularioDeFala v = new VocabularioDeFala("Oi.", () -> {
            throw new IllegalStateException("sem pessoas");
        }, List.of());
        assertEquals("Oi tudo bem", v.corrigir("Oi tudo bem"));
    }
}
