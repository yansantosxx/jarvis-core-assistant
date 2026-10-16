package com.jarvis.domain.ambiente;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CiclosDeRotinaTest {

    // 2026-10-16 é sexta-feira
    private static final Instant SEXTA_19H30 = Instant.parse("2026-10-16T19:30:00Z");
    private final Clock relogio = Clock.fixed(SEXTA_19H30, ZoneOffset.UTC);

    private static Instant em(String dataHora) {
        return Instant.parse(dataHora + "Z");
    }

    @Test
    void semDadosSuficientesAvisaQueAindaColeta() {
        CiclosDeRotina ciclos = new CiclosDeRotina(relogio);
        ciclos.registrar(em("2026-10-14T19:00:00"), Falante.OUTRO, 30);

        assertFalse(ciclos.temDados());
        assertTrue(ciclos.resumo(SEXTA_19H30).startsWith("Ainda estou coletando"));
    }

    @Test
    void resumeFaixasDeDiasUteisFimDeSemanaEHorarioAtual() {
        CiclosDeRotina ciclos = new CiclosDeRotina(relogio);
        for (String dia : new String[]{"2026-10-12", "2026-10-13", "2026-10-14", "2026-10-15"}) {
            for (String hora : new String[]{"18", "19", "20"}) {
                ciclos.registrar(em(dia + "T" + hora + ":10:00"), Falante.OUTRO, 300);
            }
            ciclos.registrar(em(dia + "T12:10:00"), Falante.OUTRO, 300);
            ciclos.registrar(em(dia + "T08:10:00"), Falante.USUARIO, 400);
            ciclos.registrar(em(dia + "T22:10:00"), Falante.OUTRO, 5); // muito pouco: fora da faixa
        }
        ciclos.registrar(em("2026-10-17T10:00:00"), Falante.OUTRO, 900);

        String resumo = ciclos.resumo(SEXTA_19H30);

        assertTrue(resumo.contains("Em dias úteis, outras vozes costumam aparecer perto do usuário entre 12h–13h e 18h–21h."), resumo);
        assertTrue(resumo.contains("Nos fins de semana, entre 10h–11h."), resumo);
        assertTrue(resumo.contains("O usuário costuma falar mais perto do microfone entre 8h–9h."), resumo);
        assertTrue(resumo.contains("Agora (sexta-feira, 19h) costuma haver outras pessoas por perto."), resumo);
    }

    @Test
    void horarioSemMovimentoSaiComoTranquilo() {
        CiclosDeRotina ciclos = new CiclosDeRotina(relogio);
        for (int i = 0; i < 5; i++) {
            ciclos.registrar(em("2026-10-" + (12 + i) + "T09:00:00"), Falante.OUTRO, 300);
        }
        assertTrue(ciclos.resumo(SEXTA_19H30).contains("costuma ser um horário tranquilo."));
    }

    @Test
    void indeterminadoENegativosNaoContam() {
        CiclosDeRotina ciclos = new CiclosDeRotina(relogio);
        ciclos.registrar(SEXTA_19H30, Falante.INDETERMINADO, 5000);
        ciclos.registrar(SEXTA_19H30, Falante.OUTRO, -3);
        ciclos.registrar(SEXTA_19H30, Falante.OUTRO, 0);

        assertFalse(ciclos.temDados());
    }

    @Test
    void exportarEReimportarPreservaOsContadores() {
        CiclosDeRotina ciclos = new CiclosDeRotina(relogio);
        ciclos.registrar(em("2026-10-14T19:00:00"), Falante.OUTRO, 700);
        ciclos.registrar(em("2026-10-14T08:00:00"), Falante.USUARIO, 100);

        CiclosDeRotina copia = new CiclosDeRotina(relogio, ciclos.exportar());

        assertEquals(ciclos.resumo(SEXTA_19H30), copia.resumo(SEXTA_19H30));
        assertTrue(copia.temDados());
    }

    @Test
    void estadoComTamanhoErradoEIgnoradoSemQuebrar() {
        CiclosDeRotina copia = new CiclosDeRotina(relogio, new CiclosDeRotina.Estado(new long[3], new long[3]));
        assertFalse(copia.temDados());
    }

    @Test
    void respeitaOFusoHorarioDoRelogio() {
        Clock saoPaulo = Clock.fixed(SEXTA_19H30, ZoneOffset.ofHours(-3));
        CiclosDeRotina ciclos = new CiclosDeRotina(saoPaulo);
        for (int i = 0; i < 4; i++) {
            ciclos.registrar(Instant.parse("2026-10-" + (12 + i) + "T22:00:00Z"), Falante.OUTRO, 300);
        }
        assertTrue(ciclos.resumo(SEXTA_19H30).contains("entre 19h–20h"), ciclos.resumo(SEXTA_19H30));
    }
}
