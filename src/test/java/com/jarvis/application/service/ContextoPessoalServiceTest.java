package com.jarvis.application.service;

import com.jarvis.domain.ambiente.CapturaContinua;
import com.jarvis.domain.ambiente.CiclosDeRotina;
import com.jarvis.domain.ambiente.EscutaAmbienteService;
import com.jarvis.domain.ambiente.PerfilDeVoz;
import com.jarvis.domain.ambiente.Trecho;
import com.jarvis.domain.pessoa.Arquetipo;
import com.jarvis.domain.pessoa.Indagador;
import com.jarvis.domain.pessoa.Pessoa;
import com.jarvis.domain.pessoa.PessoaRepository;
import com.jarvis.domain.pessoa.PessoaService;
import com.jarvis.domain.pessoa.Relacao;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContextoPessoalServiceTest {

    private final Clock relogio = Clock.systemUTC();
    private final List<Pessoa> banco = new ArrayList<>();
    private final PessoaService pessoas = new PessoaService(new PessoaRepository() {
        public List<Pessoa> listarTodas() {
            return List.copyOf(banco);
        }

        public void salvar(Pessoa p) {
            banco.removeIf(x -> x.id().equals(p.id()));
            banco.add(p);
        }

        public Optional<Pessoa> remover(String id) {
            return Optional.empty();
        }
    }, relogio, "Yan", true);

    private ContextoPessoalService servico(boolean cerebroLocal) {
        EscutaAmbienteService escuta = new EscutaAmbienteService(new CapturaContinua() {
            public void iniciar(Consumer<Trecho> c) {
            }

            public void parar() {
            }

            public boolean ativa() {
                return false;
            }
        }, t -> "", p -> null, new PerfilDeVoz(), com.jarvis.domain.ambiente.RepositoriosNulos.perfil(), new CiclosDeRotina(relogio), com.jarvis.domain.ambiente.RepositoriosNulos.ciclos(), pessoas,
                () -> true, true, true, Runnable::run, relogio);
        return new ContextoPessoalService(pessoas, escuta, new Indagador(relogio, Duration.ofHours(12)),
                () -> cerebroLocal, new LimitesDoContextoPessoal(1800, 2));
    }

    @Test
    void comCerebroLocalEntregaPessoasRotinasEAsDuasPerguntasMaisImportantes() {
        pessoas.protagonista();
        pessoas.registrar("Maria", Relacao.FAMILIA, Arquetipo.CUIDADOR, "faz mestrado");
        pessoas.registrar("Ana", Relacao.INDEFINIDA, null, null);

        ContextoPessoalService.ContextoPessoal c = servico(true).montar();

        assertTrue(c.pessoas().contains("Maria (Família), arquétipo Cuidador"));
        assertTrue(c.rotinas().startsWith("Ainda estou coletando"));
        assertEquals(2, c.perguntas().split("\n").length);
        assertTrue(c.perguntas().contains("Qual destes arquétipos"));
        assertTrue(c.perguntas().contains("Quem é Ana para você"));
    }

    @Test
    void naoRepeteAsMesmasPerguntasNaMensagemSeguinte() {
        pessoas.protagonista();
        ContextoPessoalService s = servico(true);

        assertTrue(s.montar().perguntas().contains("Qual destes arquétipos"));
        assertEquals("(nenhuma)", s.montar().perguntas());
    }

    @Test
    void comCerebroNaNuvemOcultaPessoasERotinasEPerguntaSoSemCitarNinguem() {
        pessoas.protagonista();
        pessoas.registrar("Maria", Relacao.FAMILIA, Arquetipo.CUIDADOR, "faz mestrado");
        pessoas.registrar("Ana", Relacao.INDEFINIDA, null, null);

        ContextoPessoalService.ContextoPessoal c = servico(false).montar();

        assertFalse(c.pessoas().contains("Maria"));
        assertTrue(c.pessoas().startsWith("(oculto:"));
        assertTrue(c.rotinas().startsWith("(oculto:"));
        assertTrue(c.perguntas().contains("Qual destes arquétipos"));
        assertFalse(c.perguntas().contains("Ana"));
    }

    @Test
    void falhaInternaNuncaDerrubaAConversa() {
        PessoaService quebrado = new PessoaService(new PessoaRepository() {
            public List<Pessoa> listarTodas() {
                throw new IllegalStateException("arquivo corrompido");
            }

            public void salvar(Pessoa p) {
            }

            public Optional<Pessoa> remover(String id) {
                return Optional.empty();
            }
        }, relogio, "Yan", true);
        ContextoPessoalService s = new ContextoPessoalService(quebrado, null, new Indagador(relogio, Duration.ofHours(1)),
                () -> true, new LimitesDoContextoPessoal(100, 1));

        ContextoPessoalService.ContextoPessoal c = s.montar();

        assertEquals("(indisponível)", c.pessoas());
        assertEquals("(nenhuma)", c.perguntas());
    }
}
