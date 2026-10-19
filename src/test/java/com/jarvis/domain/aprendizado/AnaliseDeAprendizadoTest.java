package com.jarvis.domain.aprendizado;

import com.jarvis.domain.aprendizado.RegistroDeAprendizado.Registro;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnaliseDeAprendizadoTest {

    private static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");
    /** Domingo, 18/10/2026, 22:35 em São Paulo. */
    private static final Instant AGORA = Instant.parse("2026-10-18T22:35:00-03:00");

    private static Registro antes(long minutos, Evento e) {
        return new Registro(AGORA.minusSeconds(minutos * 60), e);
    }

    @Test
    void somaPontosPorPeriodoDeDezMinutosAlinhadoAoRelogio() {
        List<Registro> r = List.of(
                antes(2, Evento.MEMORIA_NOVA),          // 22:33 -> período 22:30 (em andamento): 3
                antes(4, Evento.EXEMPLO_APROVADO),      // 22:31 -> 22:30: +4
                antes(8, Evento.PESSOA_NOVA),           // 22:27 -> 22:20: 3
                antes(14, Evento.EXEMPLO_CORRIGIDO),    // 22:21 -> 22:20: +5
                antes(300, Evento.NOTA),                // fora da janela de 3 horas
                antes(1, Evento.CONVERSA));             // conversa não soma pontos
        AnaliseDeAprendizado a = new AnaliseDeAprendizado(r, AGORA, ZONA);

        int[] p = a.pontos(AnaliseDeAprendizado.Janela.DEZ_MINUTOS);

        assertEquals(18, p.length);
        assertEquals(7, p[17], "22:30 a 22:40");
        assertEquals(8, p[16], "22:20 a 22:30");
        assertEquals(0, p[15]);
    }

    @Test
    void relatorioComparaOUltimoPeriodoCompletoComAMediaDosAnteriores() {
        List<Registro> r = new ArrayList<>();
        for (int i = 0; i < 6; i++) {          // um fato a cada hora, nas 6 horas anteriores
            r.add(antes(95 + i * 60, Evento.MEMORIA_NOVA));
        }
        for (int i = 0; i < 4; i++) {          // e uma rajada de 4 respostas aprovadas na última hora completa
            r.add(antes(50 + i, Evento.EXEMPLO_APROVADO));
        }
        String texto = new AnaliseDeAprendizado(r, AGORA, ZONA).relatorio(AnaliseDeAprendizado.Janela.HORA);

        assertTrue(texto.contains("hora a hora"), texto);
        assertTrue(texto.contains("Último período completo (21:00 a 22:00): 19 pontos") || texto.contains("Último período completo (21:00 a 22:00): 16 pontos"), texto);
        assertTrue(texto.contains("Ritmo acima do normal"), texto);
        assertTrue(texto.contains("Gráfico:"), texto);
        assertTrue(texto.contains("Hoje até agora:"), texto);
    }

    @Test
    void semNenhumPontoDizOQueFazer() {
        String texto = new AnaliseDeAprendizado(List.of(), AGORA, ZONA).relatorio(AnaliseDeAprendizado.Janela.DIA);

        assertTrue(texto.contains("Nenhum ponto"), texto);
        assertTrue(new AnaliseDeAprendizado(List.of(), AGORA, ZONA).visaoGeral(() -> 0).contains("Nota"));
    }

    @Test
    void notaDeZeroAteCemComOsQuatroPilares() {
        List<Registro> r = new ArrayList<>();
        for (int dia = 0; dia < 7; dia++) {
            long base = dia * 1440L + 30;
            r.add(antes(base, Evento.EXEMPLO_APROVADO));
            r.add(antes(base + 1, Evento.EXEMPLO_APROVADO));
            r.add(antes(base + 2, Evento.EXEMPLO_CORRIGIDO));
            for (int c = 0; c < 10; c++) {
                r.add(antes(base + 3 + c, Evento.CONVERSA));
            }
        }
        r.add(antes(40, Evento.FALHA));
        AnaliseDeAprendizado a = new AnaliseDeAprendizado(r, AGORA, ZONA);

        String texto = a.valeAPenaContinuar(150);

        assertTrue(texto.contains("Nota "), texto);
        assertTrue(texto.contains("150 exemplos"), texto);
        assertTrue(texto.contains("14 boas, 7 corrigidas") || texto.contains("66%") || texto.contains("67%"), texto);
        assertTrue(texto.contains("1,4 falhas a cada 100 conversas") || texto.contains("1,4 falhas"), texto);
        assertTrue(texto.contains("7 dos últimos 7 dias"), texto);
        assertTrue(texto.contains("Veredito: vale a pena"), texto);
        assertTrue(texto.contains("não mede inteligência"), texto);
    }

    @Test
    void poucosDadosFicamNeutrosEPedemMaisAvaliacoes() {
        String texto = new AnaliseDeAprendizado(List.of(antes(5, Evento.EXEMPLO_APROVADO)), AGORA, ZONA).valeAPenaContinuar(1);

        assertTrue(texto.contains("amostra pequena"), texto);
        assertTrue(texto.contains("só 0 conversas"), texto);
        assertTrue(texto.contains("Abaixo de 50"), texto);
        assertTrue(texto.contains("pouco sinal") || texto.contains("continuar coletando"), texto);
    }

    @Test
    void registroPersisteEReabre(@TempDir Path pasta) {
        Path arquivo = pasta.resolve("dados/aprendizado.log");
        Clock relogio = Clock.fixed(AGORA, ZONA);
        RegistroDeAprendizado primeiro = new RegistroDeAprendizado(arquivo, relogio);

        primeiro.ocorreu(Evento.MEMORIA_NOVA);
        primeiro.ocorreu(Evento.FALHA);

        List<Registro> reaberto = new RegistroDeAprendizado(arquivo, relogio).todos();
        assertEquals(2, reaberto.size());
        assertEquals(Evento.MEMORIA_NOVA, reaberto.get(0).evento());
        assertEquals(AGORA, reaberto.get(1).quando());
    }
}
