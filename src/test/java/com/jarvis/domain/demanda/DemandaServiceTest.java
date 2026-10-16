package com.jarvis.domain.demanda;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DemandaServiceTest {

    /** Repositório falso em memória, só para isolar a regra de negócio. */
    private static final class RepositorioFalso implements DemandaRepository {
        private final List<Demanda> demandas = new ArrayList<>(List.of(
                new Demanda("DEM-001", "Login", "Erro 500", Prioridade.ALTA, StatusDemanda.EM_ANDAMENTO),
                new Demanda("DEM-002", "Docs", "Atualizar API", Prioridade.MEDIA, StatusDemanda.PENDENTE),
                new Demanda("DEM-003", "CI", "Migrar pipeline", Prioridade.ALTA, StatusDemanda.PENDENTE)));
        int gravacoes;

        @Override
        public List<Demanda> listarTodas() {
            return List.copyOf(demandas);
        }

        @Override
        public Optional<Demanda> buscarPorId(String id) {
            return demandas.stream().filter(d -> d.id().equalsIgnoreCase(id.trim())).findFirst();
        }

        @Override
        public void salvar(Demanda demanda) {
            demandas.replaceAll(d -> d.id().equals(demanda.id()) ? demanda : d);
            gravacoes++;
        }
    }

    @Test
    void buscarPorPrioridadeFiltraSomenteOsDoNivelPedido() {
        DemandaService servico = new DemandaService(new RepositorioFalso());

        List<Demanda> altas = servico.buscarPorPrioridade(Prioridade.ALTA);

        assertEquals(2, altas.size());
        assertEquals(List.of("DEM-001", "DEM-003"), altas.stream().map(Demanda::id).toList());
    }

    @Test
    void atualizarStatusPersisteAAlteracao() {
        RepositorioFalso repositorio = new RepositorioFalso();
        DemandaService servico = new DemandaService(repositorio);

        Demanda atualizada = servico.atualizarStatus("DEM-002", StatusDemanda.CONCLUIDA);

        assertEquals(StatusDemanda.CONCLUIDA, atualizada.status());
        assertEquals(StatusDemanda.CONCLUIDA, repositorio.buscarPorId("DEM-002").orElseThrow().status());
        assertEquals(1, repositorio.gravacoes);
    }

    @Test
    void atualizarParaOMesmoStatusNaoGrava() {
        RepositorioFalso repositorio = new RepositorioFalso();
        DemandaService servico = new DemandaService(repositorio);

        servico.atualizarStatus("DEM-002", StatusDemanda.PENDENTE);

        assertEquals(0, repositorio.gravacoes);
    }

    @Test
    void idInexistenteLancaDemandaNaoEncontrada() {
        DemandaService servico = new DemandaService(new RepositorioFalso());

        DemandaNaoEncontradaException erro = assertThrows(DemandaNaoEncontradaException.class,
                () -> servico.atualizarStatus("DEM-999", StatusDemanda.CONCLUIDA));

        assertEquals("Demanda 'DEM-999' não encontrada.", erro.getMessage());
    }

    @Test
    void idNaoDependeDeCaixaNemDeEspacos() {
        DemandaService servico = new DemandaService(new RepositorioFalso());

        assertEquals("DEM-002", servico.buscarPorId("  dem-002 ").id());
    }

    @Test
    void prioridadeEStatusAceitamTextoLivre() {
        assertEquals(Prioridade.MEDIA, Prioridade.fromTexto("média"));
        assertEquals(Prioridade.ALTA, Prioridade.fromTexto(" alta "));
        assertEquals(StatusDemanda.EM_ANDAMENTO, StatusDemanda.fromTexto("em andamento"));
        assertEquals(StatusDemanda.CONCLUIDA, StatusDemanda.fromTexto("Concluída"));
        assertThrows(IllegalArgumentException.class, () -> Prioridade.fromTexto("urgentissima"));
        assertThrows(IllegalArgumentException.class, () -> StatusDemanda.fromTexto("talvez"));
        assertThrows(IllegalArgumentException.class, () -> StatusDemanda.fromTexto(" "));
    }
}
