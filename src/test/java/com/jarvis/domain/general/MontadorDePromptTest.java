package com.jarvis.domain.general;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MontadorDePromptTest {

    private final Clock relogio = Clock.fixed(Instant.parse("2026-10-16T21:30:00Z"), ZoneId.of("America/Sao_Paulo"));

    private MontadorDePrompt montador(int orcamento) {
        return new MontadorDePrompt(nome -> "[" + nome + "]", relogio, orcamento);
    }

    private static MontadorDePrompt.Contexto contexto(String perfil, String docs, String pessoas, String rotinas, String perguntas) {
        return new MontadorDePrompt.Contexto(perfil, docs, pessoas, rotinas, perguntas);
    }

    @Test
    void soEntramAsRegrasDosGruposEscolhidosEmOrdemEstavel() {
        String prompt = montador(10_000).montar(Set.of(Grupo.PESSOAS, Grupo.AGENDA), contexto(null, null, null, null, null));

        assertTrue(prompt.startsWith("[base]"), prompt);
        assertTrue(prompt.indexOf("[grupos/agenda]") < prompt.indexOf("[grupos/pessoas]"), prompt);
        assertFalse(prompt.contains("[grupos/github]"));
        assertFalse(prompt.contains("[sem-ferramentas]"));
    }

    @Test
    void semGruposAvisaQueNaoHaFerramentas() {
        String prompt = montador(10_000).montar(Set.of(), contexto(null, null, null, null, null));

        assertTrue(prompt.contains("[sem-ferramentas]"), prompt);
    }

    @Test
    void blocosVaziosOuSemConteudoFicamDeFora() {
        String prompt = montador(10_000).montar(Set.of(), contexto("Gosta de café.", "(nenhum)", "  ", null, "(nenhuma)"));

        assertTrue(prompt.contains("Gosta de café."));
        assertFalse(prompt.contains("(nenhum)"));
        assertFalse(prompt.contains("As pessoas ao redor"));
        assertFalse(prompt.contains("Perguntas que você"));
    }

    @Test
    void dataEHoraVemDoRelogioNoFusoLocal() {
        String prompt = montador(10_000).montar(Set.of(), contexto(null, null, null, null, null));

        assertTrue(prompt.contains("16/10/2026 18:30"), prompt);
    }

    @Test
    void respeitaOOrcamentoCortandoOsBlocosGrandes() {
        String grande = "linha de contexto\n".repeat(2000);

        String prompt = montador(3000).montar(Set.of(Grupo.AGENDA), contexto("Perfil curto.", grande, grande, grande, "Pergunta?"));

        assertTrue(prompt.length() <= 3000, "tamanho " + prompt.length());
        assertTrue(prompt.contains("Perfil curto."), "bloco pequeno entra inteiro");
        assertTrue(prompt.contains("Pergunta?"));
        assertTrue(prompt.contains("…"));
    }

    @Test
    void blocosPequenosNaoSaoPenalizadosPelosGrandes() {
        String grande = "x".repeat(50_000);

        String prompt = montador(2000).montar(Set.of(), contexto("a".repeat(100), grande, null, null, "b".repeat(100)));

        assertTrue(prompt.contains("a".repeat(100)));
        assertTrue(prompt.contains("b".repeat(100)));
    }

    @Test
    void textoDoUsuarioComChavesPassaIntacto() {
        String prompt = montador(10_000).montar(Set.of(), contexto("{{sistema}} {{perfil}}", null, null, null, null));

        assertTrue(prompt.contains("{{sistema}} {{perfil}}"));
    }

    @Test
    void habitosEntramComoBlocoDeContextoQuandoHa() {
        String com = montador(10_000).montar(Set.of(Grupo.LEMBRETES),
                new MontadorDePrompt.Contexto(null, null, null, null, null, "- agenda: 6 pedidos, costuma ser entre 8h e 11h"));
        String sem = montador(10_000).montar(Set.of(Grupo.LEMBRETES), contexto(null, null, null, null, null));

        assertTrue(com.contains("Hábitos comprovados") && com.contains("agenda: 6 pedidos"), com);
        assertFalse(sem.contains("Hábitos comprovados"), sem);
    }
}
