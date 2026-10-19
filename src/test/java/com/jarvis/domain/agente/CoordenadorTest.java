package com.jarvis.domain.agente;

import com.jarvis.domain.general.FabricaDeGenerais;
import com.jarvis.domain.general.GeneralJarvis;
import com.jarvis.domain.general.Grupo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoordenadorTest {

    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final List<String> tarefas = new CopyOnWriteArrayList<>();

    @AfterEach
    void fechar() {
        executor.shutdownNow();
    }

    /** Um "modelo" de mentira: cada agente responde o que o teste mandar, e as tarefas recebidas ficam registradas. */
    private Coordenador coordenador(BiFunction<Agente, String, String> respostas, String respostaFinal) {
        Map<Agente, FabricaDeGenerais> fabricas = new EnumMap<>(Agente.class);
        for (Agente a : Agente.values()) {
            fabricas.put(a, grupos -> (mensagem, sistema) -> {
                tarefas.add(a + ": " + mensagem);
                return respostas.apply(a, mensagem);
            });
        }
        FabricaDeGenerais principal = grupos -> (mensagem, sistema) -> {
            tarefas.add("FINAL: " + mensagem);
            return respostaFinal;
        };
        return new Coordenador(fabricas::get, principal, executor);
    }

    @Test
    void cadaGrupoTemUmAgenteEOPlanoSoTemOsAgentesNecessarios() {
        for (Grupo g : Grupo.values()) {
            assertTrue(Agente.de(g) != null, g.name());
        }
        Map<Agente, Set<Grupo>> plano = Agente.dividir(EnumSet.of(Grupo.AGENDA, Grupo.WEB, Grupo.PESSOAS));
        assertEquals(EnumSet.of(Agente.PESQUISA, Agente.CASA_E_AGENDA, Agente.MEMORIA_E_PESSOAS), plano.keySet());
        assertEquals(Set.of(Grupo.AGENDA), plano.get(Agente.CASA_E_AGENDA));

        assertFalse(Coordenador.precisaDeVarios(EnumSet.of(Grupo.AGENDA, Grupo.LEMBRETES), false));
        assertTrue(Coordenador.precisaDeVarios(EnumSet.of(Grupo.AGENDA), true));   // agenda + pesquisa já feita
        assertTrue(Coordenador.precisaDeVarios(EnumSet.of(Grupo.AGENDA, Grupo.MEMORIA), false));
        assertFalse(Coordenador.precisaDeVarios(EnumSet.noneOf(Grupo.class), false));
    }

    @Test
    void aAgendaEsperaAPesquisaERecebeODadoAchado() {
        Coordenador c = coordenador((agente, tarefa) -> agente == Agente.PESQUISA
                        ? "O próximo jogo do Santos é quarta, 22/10, às 21h30, segundo o Globo Esporte."
                        : "Agendei o jogo para 22/10 das 21h30 às 23h30.",
                "O Santos joga quarta às 21h30 e já marquei na sua agenda.");

        Coordenador.Resultado r = c.coordenar("quando é o jogo do Santos? e marca na agenda", EnumSet.of(Grupo.AGENDA),
                "Fonte: ge.globo.com\nSantos x Fluminense 22/10 21h30", g -> "SISTEMA " + g);

        assertEquals("O Santos joga quarta às 21h30 e já marquei na sua agenda.", r.texto());
        assertEquals(2, r.relatorios().size());
        String tarefaDaAgenda = tarefas.stream().filter(t -> t.startsWith("CASA_E_AGENDA:")).findFirst().orElseThrow();
        assertTrue(tarefaDaAgenda.contains("22/10, às 21h30"), "a agenda devia receber o relatório da pesquisa: " + tarefaDaAgenda);
        String tarefaFinal = tarefas.stream().filter(t -> t.startsWith("FINAL:")).findFirst().orElseThrow();
        assertTrue(tarefaFinal.contains("Agendei o jogo") && tarefaFinal.contains("Globo Esporte"), tarefaFinal);
    }

    @Test
    void agentesIndependentesTrabalhamAoMesmoTempo() throws Exception {
        CountDownLatch pesquisaComecou = new CountDownLatch(1);
        CountDownLatch memoriaComecou = new CountDownLatch(1);
        boolean[] simultaneos = {false, false};
        Coordenador c = coordenador((agente, tarefa) -> {
            try {
                if (agente == Agente.PESQUISA) {
                    pesquisaComecou.countDown();
                    simultaneos[0] = memoriaComecou.await(5, TimeUnit.SECONDS);
                } else if (agente == Agente.MEMORIA_E_PESSOAS) {
                    memoriaComecou.countDown();
                    simultaneos[1] = pesquisaComecou.await(5, TimeUnit.SECONDS);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return "ok " + agente;
        }, "pronto");

        c.coordenar("pesquisa o jogo e anota que a Natália gosta de futebol", EnumSet.of(Grupo.MEMORIA), "trechos", g -> "S");

        assertTrue(simultaneos[0] && simultaneos[1], "a pesquisa e a memória deviam rodar juntas");
    }

    @Test
    void agenteQueFalhaViraRelatorioHonestoENaoDerrubaOResto() {
        Coordenador c = coordenador((agente, tarefa) -> {
            if (agente == Agente.CASA_E_AGENDA) {
                throw new IllegalStateException("a agenda está fora do ar");
            }
            return "Achei: sábado, 25/10, 18h30.";
        }, "Achei o jogo, mas não consegui marcar na agenda.");

        Coordenador.Resultado r = c.coordenar("jogo do Santos e marca", EnumSet.of(Grupo.AGENDA), "trechos", g -> "S");

        assertEquals(2, r.relatorios().size());
        assertTrue(r.relatorios().stream().anyMatch(x -> x.agente() == Agente.CASA_E_AGENDA && x.falhou()));
        assertTrue(tarefas.stream().anyMatch(t -> t.startsWith("FINAL:") && t.contains("(falhou)")));
        assertEquals("Achei o jogo, mas não consegui marcar na agenda.", r.texto());
    }

    @Test
    void aPesquisaComOsTrechosJaProntosNaoUsaFerramentas() {
        List<Set<Grupo>> usados = new ArrayList<>();
        Map<Agente, FabricaDeGenerais> fabricas = new EnumMap<>(Agente.class);
        for (Agente a : Agente.values()) {
            fabricas.put(a, grupos -> {
                usados.add(grupos);
                return (mensagem, sistema) -> "relatório";
            });
        }
        Coordenador c = new Coordenador(fabricas::get, g -> (m, s) -> "final", executor);

        c.coordenar("pedido", EnumSet.of(Grupo.WEB, Grupo.MEMORIA), "trechos lidos", g -> "S");

        assertTrue(usados.contains(EnumSet.noneOf(Grupo.class)), "a pesquisa com dossiê não precisa de ferramentas: " + usados);
    }
}
