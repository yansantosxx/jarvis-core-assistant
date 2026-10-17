package com.jarvis.domain.lembrete;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.infrastructure.persistence.json.JsonLembreteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LembreteServiceTest {

    private static final LocalDateTime INICIO = LocalDateTime.of(2026, 10, 16, 10, 0); // sexta

    private static ObjectMapper mapper() {
        return new ObjectMapper().registerModule(new JavaTimeModule()).disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    private static LembreteService servico(Path pasta, RelogioMutavel relogio) {
        return new LembreteService(new JsonLembreteRepository(mapper(), pasta.resolve("lembretes.json")), relogio);
    }

    @Test
    void criaListaEPersisteNoDisco(@TempDir Path pasta) {
        RelogioMutavel relogio = new RelogioMutavel(INICIO);
        Lembrete a = servico(pasta, relogio).criar("Remédio", INICIO.plusHours(2), Recorrencia.NENHUMA);
        servico(pasta, relogio).criar("Reunião", INICIO.plusHours(1), Recorrencia.NENHUMA);

        List<Lembrete> lista = servico(pasta, relogio).listar(); // outra instância: leu do arquivo

        assertEquals("LEM-001", a.id());
        assertEquals(List.of("Reunião", "Remédio"), lista.stream().map(Lembrete::texto).toList());
    }

    @Test
    void recusaHorarioPassadoTextoVazioESegredo(@TempDir Path pasta) {
        LembreteService s = servico(pasta, new RelogioMutavel(INICIO));

        assertThrows(RegraDeNegocioException.class, () -> s.criar("x", INICIO.minusHours(1), Recorrencia.NENHUMA));
        assertThrows(RegraDeNegocioException.class, () -> s.criar("  ", INICIO.plusHours(1), Recorrencia.NENHUMA));
        assertThrows(RegraDeNegocioException.class, () -> s.criar("a senha é 123456", INICIO.plusHours(1), Recorrencia.NENHUMA));
    }

    @Test
    void umaVezSoDisparaEDesapareceERepetidoSeReagenda(@TempDir Path pasta) {
        RelogioMutavel relogio = new RelogioMutavel(INICIO);
        LembreteService s = servico(pasta, relogio);
        s.criar("Uma vez", INICIO.plusMinutes(10), Recorrencia.NENHUMA);
        s.criar("Todo dia", INICIO.plusMinutes(10), Recorrencia.DIARIA);

        assertTrue(s.vencidos().isEmpty());
        relogio.avancar(Duration.ofMinutes(11));
        List<LembreteService.Disparo> disparos = s.vencidos();

        assertEquals(2, disparos.size());
        assertTrue(disparos.stream().noneMatch(LembreteService.Disparo::atrasado));
        assertTrue(s.vencidos().isEmpty()); // não dispara duas vezes
        assertEquals(List.of("Todo dia"), s.listar().stream().map(Lembrete::texto).toList());
        assertEquals(INICIO.plusDays(1).plusMinutes(10), s.listar().get(0).quando());
    }

    @Test
    void lembreteQueFicouParaTrasComOJarvisFechadoVemMarcadoComoAtrasado(@TempDir Path pasta) {
        RelogioMutavel relogio = new RelogioMutavel(INICIO);
        LembreteService s = servico(pasta, relogio);
        s.criar("Pagar boleto", INICIO.plusMinutes(5), Recorrencia.NENHUMA);

        relogio.avancar(Duration.ofHours(3));

        assertTrue(s.vencidos().get(0).atrasado());
    }

    @Test
    void adiarECancelar(@TempDir Path pasta) {
        RelogioMutavel relogio = new RelogioMutavel(INICIO);
        LembreteService s = servico(pasta, relogio);
        s.criar("A", INICIO.plusMinutes(5), Recorrencia.NENHUMA);

        Lembrete adiado = s.adiar("lem-001", 60);
        assertEquals(INICIO.plusHours(1), adiado.quando());
        assertEquals("A", s.cancelar("LEM-001").texto());
        assertThrows(RegraDeNegocioException.class, () -> s.cancelar("LEM-001"));
        assertThrows(RegraDeNegocioException.class, () -> s.adiar("LEM-001", 0));
    }

    @Test
    void idsNaoSeRepetemDepoisDeCancelar(@TempDir Path pasta) {
        LembreteService s = servico(pasta, new RelogioMutavel(INICIO));
        s.criar("A", INICIO.plusHours(1), Recorrencia.NENHUMA);
        Lembrete b = s.criar("B", INICIO.plusHours(1), Recorrencia.NENHUMA);
        s.cancelar("LEM-001");

        assertEquals("LEM-003", s.criar("C", INICIO.plusHours(1), Recorrencia.NENHUMA).id());
        assertEquals("LEM-002", b.id());
    }

    @Test
    void avisadorEntregaOTextoCertoENuncaLancaExcecao(@TempDir Path pasta) {
        RelogioMutavel relogio = new RelogioMutavel(INICIO);
        LembreteService s = servico(pasta, relogio);
        s.criar("Ligar para a mãe", INICIO.plusMinutes(5), Recorrencia.NENHUMA);
        List<String> avisos = new ArrayList<>();
        AvisadorDeLembretes avisador = new AvisadorDeLembretes(s, avisos::add);

        avisador.verificar();
        assertTrue(avisos.isEmpty());
        relogio.avancar(Duration.ofMinutes(6));
        avisador.verificar();
        avisador.verificar();

        assertEquals(List.of("Lembrete das 10:05: Ligar para a mãe"), avisos);
        new AvisadorDeLembretes(s, t -> {
            throw new IllegalStateException("falhou");
        }).verificar(); // sem exceção
    }

    @Test
    void lembreteRelativoDisparaNoSegundoCertoENaoNoInicioDoMinuto(@TempDir Path pasta) {
        RelogioMutavel relogio = new RelogioMutavel(INICIO.plusSeconds(45)); // 10:00:45
        LembreteService s = servico(pasta, relogio);
        s.criar("Beber água", s.agora().plusMinutes(1), Recorrencia.NENHUMA); // 10:01:45

        relogio.avancar(Duration.ofSeconds(30)); // 10:01:15: ainda não
        assertTrue(s.vencidos().isEmpty());
        relogio.avancar(Duration.ofSeconds(31)); // 10:01:46
        assertEquals(1, s.vencidos().size());
    }
}
