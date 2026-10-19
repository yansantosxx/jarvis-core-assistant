package com.jarvis.domain.memoria;

import com.jarvis.domain.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MemoriaServiceTest {

    private static final class RepositorioFalso implements MemoriaRepository {
        final List<Memoria> itens = new ArrayList<>();

        @Override
        public List<Memoria> listarTodas() {
            return List.copyOf(itens);
        }

        @Override
        public void salvar(Memoria memoria) {
            itens.removeIf(m -> m.id().equals(memoria.id()));
            itens.add(memoria);
        }

        @Override
        public Optional<Memoria> remover(String id) {
            Optional<Memoria> achada = itens.stream().filter(m -> m.id().equalsIgnoreCase(id)).findFirst();
            achada.ifPresent(itens::remove);
            return achada;
        }
    }

    /** Relógio que anda 1 minuto a cada leitura, para as memórias terem datas diferentes. */
    private static final class RelogioQueAnda extends Clock {
        private Instant agora = Instant.parse("2026-10-16T12:00:00Z");

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            Instant atual = agora;
            agora = agora.plusSeconds(60);
            return atual;
        }
    }

    private final RepositorioFalso repositorio = new RepositorioFalso();
    private final MemoriaService servico = new MemoriaService(repositorio, new RelogioQueAnda());

    @Test
    void guardaComIdSequencialECategoria() {
        MemoriaService.Resultado a = servico.lembrar("Prefere reuniões à tarde", CategoriaMemoria.PREFERENCIA);
        MemoriaService.Resultado b = servico.lembrar("Filha chama Ana", CategoriaMemoria.PESSOA);

        assertTrue(a.nova());
        assertEquals("MEM-001", a.memoria().id());
        assertEquals("MEM-002", b.memoria().id());
        assertEquals(CategoriaMemoria.PESSOA, b.memoria().categoria());
    }

    @Test
    void naoDuplicaMemoriasPraticamenteIguais() {
        MemoriaService.Resultado primeira = servico.lembrar("Prefere reuniões à tarde", CategoriaMemoria.PREFERENCIA);
        MemoriaService.Resultado repetida = servico.lembrar("  prefere REUNIOES a tarde ", CategoriaMemoria.PREFERENCIA);
        MemoriaService.Resultado parecida = servico.lembrar("Prefere reuniões na parte da tarde", CategoriaMemoria.PREFERENCIA);

        assertFalse(repetida.nova());
        assertEquals(primeira.memoria().id(), repetida.memoria().id());
        assertFalse(parecida.nova());
        assertEquals(1, repositorio.itens.size());
    }

    @Test
    void recusaVazioLongoDemaisESegredo() {
        assertThrows(RegraDeNegocioException.class, () -> servico.lembrar("  ", CategoriaMemoria.FATO));
        assertThrows(RegraDeNegocioException.class, () -> servico.lembrar("x".repeat(301), CategoriaMemoria.FATO));
        RegraDeNegocioException erro = assertThrows(RegraDeNegocioException.class,
                () -> servico.lembrar("Minha senha do banco é abc123", CategoriaMemoria.FATO));

        assertTrue(erro.getMessage().contains("senhas"));
        assertEquals(0, repositorio.itens.size());
    }

    @Test
    void categoriaNulaViraFato() {
        assertEquals(CategoriaMemoria.FATO, servico.lembrar("Trabalha com Java", null).memoria().categoria());
    }

    @Test
    void memoriaCheiaRecusaNovas() {
        for (int i = 0; i < MemoriaService.QUANTIDADE_MAXIMA; i++) {
            repositorio.itens.add(new Memoria("MEM-%03d".formatted(i + 1), "fato numero " + i + " unico" + i,
                    CategoriaMemoria.FATO, Instant.parse("2026-01-01T00:00:00Z")));
        }

        assertThrows(RegraDeNegocioException.class, () -> servico.lembrar("Algo totalmente novo e diferente", CategoriaMemoria.FATO));
    }

    @Test
    void esquecerRemoveEFalhaSeNaoExiste() {
        servico.lembrar("Gosta de café sem açúcar", CategoriaMemoria.PREFERENCIA);

        Memoria removida = servico.esquecer("mem-001");

        assertEquals("Gosta de café sem açúcar", removida.texto());
        assertEquals(0, repositorio.itens.size());
        assertThrows(MemoriaNaoEncontradaException.class, () -> servico.esquecer("MEM-001"));
    }

    @Test
    void idsNaoSaoReaproveitadosDepoisDeEsquecer() {
        servico.lembrar("Primeira coisa importante", CategoriaMemoria.FATO);
        servico.lembrar("Segunda coisa totalmente diferente", CategoriaMemoria.FATO);
        servico.esquecer("MEM-001");

        assertEquals("MEM-003", servico.lembrar("Terceira novidade qualquer aqui", CategoriaMemoria.FATO).memoria().id());
    }

    @Test
    void listaDaMaisRecenteParaAMaisAntiga() {
        servico.lembrar("Antiga lembrança sobre viagens", CategoriaMemoria.FATO);
        servico.lembrar("Nova lembrança sobre trabalho", CategoriaMemoria.FATO);

        assertEquals(List.of("MEM-002", "MEM-001"), servico.listar().stream().map(Memoria::id).toList());
    }

    @Test
    void buscaPorPalavrasIgnorandoAcentoECaixa() {
        servico.lembrar("Prefere reuniões à tarde", CategoriaMemoria.PREFERENCIA);
        servico.lembrar("Corre no parque aos sábados", CategoriaMemoria.ROTINA);

        assertEquals(1, servico.buscar("REUNIAO", 5).size(), "singular acha o plural");
        assertEquals(1, servico.buscar("reuniões tarde", 5).size());
        assertEquals("MEM-002", servico.buscar("quando corro no parque?", 5).get(0).id());
        assertEquals(0, servico.buscar("", 5).size());
    }

    @Test
    void perfilAgrupaPorCategoria() {
        servico.lembrar("Prefere reuniões à tarde", CategoriaMemoria.PREFERENCIA);
        servico.lembrar("Corre no parque aos sábados", CategoriaMemoria.ROTINA);
        servico.lembrar("Gosta de café sem açúcar", CategoriaMemoria.PREFERENCIA);

        String perfil = servico.perfil(2000);

        assertTrue(perfil.startsWith("Preferências:\n- Gosta de café sem açúcar\n- Prefere reuniões à tarde"));
        assertTrue(perfil.contains("Rotinas:\n- Corre no parque aos sábados"));
    }

    @Test
    void perfilVazioDizQueNaoSabeNada() {
        assertEquals("Ainda não sei nada sobre o usuário.", servico.perfil(500));
    }

    @Test
    void perfilRespeitaOLimiteEAvisaDasOmitidas() {
        for (int i = 0; i < 20; i++) {
            servico.lembrar("Fato curioso número " + i + " sobre assunto" + i + " diferente" + i, CategoriaMemoria.FATO);
        }

        String perfil = servico.perfil(300);

        assertTrue(perfil.length() <= 400, "tamanho=" + perfil.length());
        assertTrue(perfil.contains("memórias menos recentes omitidas"));
        assertTrue(perfil.contains("assunto19"), "as mais recentes entram primeiro");
    }

    @Test
    void categoriaAceitaSinonimosEAcentos() {
        assertEquals(CategoriaMemoria.PREFERENCIA, CategoriaMemoria.de("preferência"));
        assertEquals(CategoriaMemoria.ROTINA, CategoriaMemoria.de("Hábito"));
        assertEquals(CategoriaMemoria.PESSOA, CategoriaMemoria.de("família"));
        assertEquals(CategoriaMemoria.META, CategoriaMemoria.de("OBJETIVOS"));
        assertEquals(CategoriaMemoria.FATO, CategoriaMemoria.de("qualquer coisa"));
        assertEquals(CategoriaMemoria.FATO, CategoriaMemoria.de(null));
    }

    @Test
    void fatosParecidosMasDiferentesNaoSaoTratadosComoDuplicados() {
        servico.lembrar("Prefere café sem açúcar", CategoriaMemoria.PREFERENCIA);

        assertTrue(servico.lembrar("Prefere chá sem açúcar", CategoriaMemoria.PREFERENCIA).nova());
    }
}
