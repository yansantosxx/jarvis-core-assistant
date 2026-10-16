package com.jarvis.infrastructure.tool;

import com.jarvis.domain.ambiente.CapturaContinua;
import com.jarvis.domain.ambiente.CiclosDeRotina;
import com.jarvis.domain.ambiente.EscutaAmbienteService;
import com.jarvis.domain.ambiente.PerfilDeVoz;
import com.jarvis.domain.ambiente.Trecho;
import com.jarvis.domain.pessoa.PessoaService;
import com.jarvis.domain.pessoa.Pessoa;
import com.jarvis.domain.pessoa.PessoaRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TenenteAmbienteToolsTest {

    private static final class CapturaNula implements CapturaContinua {
        boolean ativa;

        @Override
        public void iniciar(Consumer<Trecho> aoCapturarFala) {
            ativa = true;
        }

        @Override
        public void parar() {
            ativa = false;
        }

        @Override
        public boolean ativa() {
            return ativa;
        }
    }

    private static TenenteAmbienteTools ferramentas(boolean permitida, boolean local, boolean cerebroLocal) {
        Clock relogio = Clock.systemUTC();
        PessoaRepository repo = new PessoaRepository() {
            final List<Pessoa> l = new ArrayList<>();

            public List<Pessoa> listarTodas() {
                return List.copyOf(l);
            }

            public void salvar(Pessoa p) {
                l.removeIf(x -> x.id().equals(p.id()));
                l.add(p);
            }

            public Optional<Pessoa> remover(String id) {
                return Optional.empty();
            }
        };
        EscutaAmbienteService escuta = new EscutaAmbienteService(new CapturaNula(), t -> "", p -> null, new PerfilDeVoz(),
                com.jarvis.domain.ambiente.RepositoriosNulos.perfil(), new CiclosDeRotina(relogio), com.jarvis.domain.ambiente.RepositoriosNulos.ciclos(), new PessoaService(repo, relogio, "Yan", true),
                () -> local, permitida, Runnable::run, relogio);
        return new TenenteAmbienteTools(escuta, () -> cerebroLocal);
    }

    @Test
    void ligaStatusEDesliga() {
        TenenteAmbienteTools tools = ferramentas(true, true, true);

        assertTrue(tools.controlarEscutaAmbiente("ligar").startsWith("Escuta ambiente ligada."));
        assertTrue(tools.controlarEscutaAmbiente("Status").contains("ligada"));
        assertEquals("Escuta ambiente desligada.", tools.controlarEscutaAmbiente("desligar"));
    }

    @Test
    void recusasViramTextoClaro() {
        assertTrue(ferramentas(false, true, true).controlarEscutaAmbiente("ligar").contains("jarvis.ambiente.permitida=true"));
        assertTrue(ferramentas(true, false, true).controlarEscutaAmbiente("ligar").contains("ouvido local"));
        assertTrue(ferramentas(true, true, true).controlarEscutaAmbiente("pular").contains("ligar, desligar ou status"));
    }

    @Test
    void identificarVozSemTerOuvidoNinguemExplica() {
        String r = ferramentas(true, true, true).identificarVoz("voz a", "Maria");
        assertTrue(r.startsWith("Não foi possível concluir:") && r.contains("nenhuma voz foi captada"), r);
    }

    @Test
    void rotinasFicamBloqueadasComCerebroNaNuvem() {
        assertTrue(ferramentas(true, true, true).consultarRotinas().startsWith("Ainda estou coletando"));
        assertTrue(ferramentas(true, true, false).consultarRotinas().contains("só neste computador"));
    }
}
