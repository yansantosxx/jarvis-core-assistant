package com.jarvis.application.service;

import com.jarvis.domain.ambiente.CapturaContinua;
import com.jarvis.domain.ambiente.CiclosDeRotina;
import com.jarvis.domain.ambiente.EscutaAmbienteService;
import com.jarvis.domain.ambiente.PerfilDeVoz;
import com.jarvis.domain.ambiente.RepositoriosNulos;
import com.jarvis.domain.ambiente.Trecho;
import com.jarvis.domain.pessoa.Pessoa;
import com.jarvis.domain.pessoa.PessoaRepository;
import com.jarvis.domain.pessoa.PessoaService;
import com.jarvis.domain.voice.FalhaDeVozException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComandosRapidosTest {

    private boolean aberta;
    private boolean permitida = true;
    private boolean ouvidoLocal = true;
    private RuntimeException falhaDoMicrofone;

    private final CapturaContinua captura = new CapturaContinua() {
        public void iniciar(Consumer<Trecho> c) {
            if (falhaDoMicrofone != null) {
                throw falhaDoMicrofone;
            }
            aberta = true;
        }

        public void parar() {
            aberta = false;
        }

        public boolean ativa() {
            return aberta;
        }
    };

    private ComandosRapidos comandos() {
        Clock relogio = Clock.systemUTC();
        PessoaRepository vazio = new PessoaRepository() {
            public List<Pessoa> listarTodas() {
                return List.of();
            }

            public void salvar(Pessoa p) {
            }

            public Optional<Pessoa> remover(String id) {
                return Optional.empty();
            }
        };
        EscutaAmbienteService escuta = new EscutaAmbienteService(captura, t -> "", p -> null, new PerfilDeVoz(),
                RepositoriosNulos.perfil(), new CiclosDeRotina(relogio), RepositoriosNulos.ciclos(),
                new PessoaService(vazio, relogio, "Yan", false), () -> ouvidoLocal, permitida, false, Runnable::run, relogio);
        return new ComandosRapidos(escuta);
    }

    @Test
    void ligaEDesligaPorFrasesNaturais() {
        ComandosRapidos c = comandos();

        assertTrue(c.interpretar("Ligue a escuta ambiente").orElseThrow().startsWith("Escuta ambiente ligada."));
        assertTrue(aberta);
        assertEquals("Escuta ambiente desligada.", c.interpretar("desligar escuta ambiente").orElseThrow());
        assertFalse(aberta);
        assertTrue(c.interpretar("ativa a escuta ambiente por favor").orElseThrow().contains("ligada"));
        assertEquals("Escuta ambiente desligada.", c.interpretar("Jarvis, desative a escuta!").orElseThrow());
    }

    @Test
    void desligarTemPrioridadeSobreLigarENaoConfundeDesligaComLiga() {
        ComandosRapidos c = comandos();
        c.interpretar("ligue a escuta");

        assertEquals("Escuta ambiente desligada.", c.interpretar("desliga a escuta ambiente").orElseThrow());
    }

    @Test
    void consultaOEstado() {
        ComandosRapidos c = comandos();

        assertTrue(c.interpretar("a escuta ambiente está ligada?").orElseThrow().startsWith("Escuta ambiente desligada."));
        assertTrue(c.interpretar("status da escuta ambiente").isPresent());
    }

    @Test
    void conversaComumEFrasesLongasSeguemParaOModelo() {
        ComandosRapidos c = comandos();

        assertTrue(c.interpretar("o ambiente de trabalho está barulhento hoje").isEmpty());
        assertTrue(c.interpretar("me explique como funciona a escuta ambiente e por que ela liga sozinha às vezes").isEmpty());
        assertTrue(c.interpretar("ligue a luz").isEmpty());
        assertTrue(c.interpretar("").isEmpty());
        assertFalse(aberta);
    }

    @Test
    void recusasViramRespostaClaraEmVezDeErro() {
        permitida = false;
        assertTrue(comandos().interpretar("ligue a escuta ambiente").orElseThrow().contains("bloqueada"));

        permitida = true;
        ouvidoLocal = false;
        assertTrue(comandos().interpretar("ligue a escuta ambiente").orElseThrow().contains("ouvido local"));

        ouvidoLocal = true;
        falhaDoMicrofone = new FalhaDeVozException("sem microfone");
        assertTrue(comandos().interpretar("ligue a escuta ambiente").orElseThrow().contains("sem microfone"));
    }

    @Test
    void comandosDeBackupFazemOuInformam() {
        java.util.List<String> chamadas = new java.util.ArrayList<>();
        com.jarvis.domain.backup.ControleDeBackup backup = new com.jarvis.domain.backup.ControleDeBackup() {
            public String fazerAgora() {
                chamadas.add("fazer");
                return "feito";
            }

            public String situacao() {
                chamadas.add("situacao");
                return "ontem";
            }
        };
        EscutaAmbienteService escuta = null;
        ComandosRapidos c = new ComandosRapidos(escuta, backup);

        assertEquals("feito", c.interpretar("faça um backup agora").orElseThrow());
        assertEquals("feito", c.interpretar("Jarvis, exportar backup").orElseThrow());
        assertEquals("ontem", c.interpretar("quando foi o último backup?").orElseThrow());
        assertTrue(c.interpretar("o backup do meu celular está lento hoje por causa da internet em casa").isEmpty());
        assertTrue(c.interpretar("fale sobre backup").isEmpty());
        assertEquals(List.of("fazer", "fazer", "situacao"), chamadas);
    }

    @Test
    void perguntarOQueNaoDeuCertoMostraOsImpedimentos() {
        ComandosRapidos c = new ComandosRapidos(null, null, () -> "lista");

        assertEquals("lista", c.interpretar("o que você não conseguiu fazer?").orElseThrow());
        assertEquals("lista", c.interpretar("quais foram os impedimentos").orElseThrow());
        assertEquals("lista", c.interpretar("mostre os últimos erros").orElseThrow());
        assertTrue(c.interpretar("quais erros de português tem nesse texto aqui?").isEmpty());
        assertTrue(c.interpretar("eu não consegui dormir").isEmpty());
    }

    @Test
    void trocarEListarAsVozesDoJarvis() {
        java.util.List<String> escolhas = new java.util.ArrayList<>();
        com.jarvis.domain.voice.CatalogoDeVozes catalogo = new com.jarvis.domain.voice.CatalogoDeVozes() {
            final java.util.List<VozLocal> lista = java.util.List.of(new VozLocal("pt_BR-cadu-medium", "Cadu (medium)"),
                    new VozLocal("pt_BR-faber-medium", "Faber (medium)"));

            public java.util.List<VozLocal> listar() {
                return lista;
            }

            public Optional<VozLocal> atual() {
                return Optional.of(lista.get(1));
            }

            public VozLocal escolher(String ref) {
                escolhas.add(ref);
                return lista.get(0);
            }
        };
        ComandosRapidos c = new ComandosRapidos(null, null, null, catalogo);

        assertEquals("Pronto, agora eu falo com a voz Cadu (medium).", c.interpretar("troque a voz para o cadu").orElseThrow());
        assertTrue(c.interpretar("mude para a voz do Faber").isPresent());
        assertEquals("Qual voz? Tenho: Cadu (medium), Faber (medium).", c.interpretar("troque a voz").orElseThrow());
        assertEquals("Vozes que posso usar: Cadu (medium), Faber (medium). Estou com a Faber (medium).",
                c.interpretar("quais vozes você tem?").orElseThrow());
        assertEquals(java.util.List.of("pt_BR-cadu-medium", "pt_BR-faber-medium"), escolhas);
        // a "voz a" da escuta ambiente e conversa comum não são troca de voz
        assertTrue(c.interpretar("a voz a era minha mãe").isEmpty());
        assertTrue(c.interpretar("minha voz está rouca hoje").isEmpty());
    }

    @Test
    void palavrasRepetidasNaFraseNaoQuebram() {
        ComandosRapidos c = comandos();

        assertTrue(c.interpretar("ligue a escuta a escuta").isPresent());
        assertTrue(c.interpretar("o o o").isEmpty());
        assertTrue(new ComandosRapidos(null, null, () -> "x").interpretar("quais quais impedimentos").isPresent());
    }
}
