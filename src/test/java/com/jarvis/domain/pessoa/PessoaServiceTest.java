package com.jarvis.domain.pessoa;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.pessoa.ApoioDeTeste.RelogioMutavel;
import com.jarvis.domain.pessoa.ApoioDeTeste.RepositorioEmMemoria;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PessoaServiceTest {

    private final RelogioMutavel relogio = new RelogioMutavel(ApoioDeTeste.AGORA);
    private final RepositorioEmMemoria repositorio = new RepositorioEmMemoria();
    private final PessoaService servico = new PessoaService(repositorio, relogio, "Yan", true);

    @Test
    void protagonistaEhCriadoUmaVezComONomeConfigurado() {
        Pessoa a = servico.protagonista();
        Pessoa b = servico.protagonista();

        assertEquals("PES-000", a.id());
        assertEquals("Yan", a.nome());
        assertTrue(a.protagonista());
        assertEquals(Arquetipo.INDEFINIDO, a.arquetipo());
        assertEquals(1, repositorio.pessoas.size());
        assertEquals(a, b);
    }

    @Test
    void cadastraEAtualizaSemApagarCamposEmBranco() {
        PessoaService.Resultado nova = servico.registrar("Maria", Relacao.de("irmã"), Arquetipo.de("cuidadora"), "faz mestrado");
        PessoaService.Resultado igual = servico.registrar("maria", Relacao.INDEFINIDA, Arquetipo.INDEFINIDO, "  ");

        assertTrue(nova.nova());
        assertEquals("PES-001", nova.pessoa().id());
        assertEquals(Relacao.FAMILIA, nova.pessoa().relacao());
        assertFalse(igual.nova());
        assertEquals(Arquetipo.CUIDADOR, igual.pessoa().arquetipo());
        assertEquals("faz mestrado", igual.pessoa().universo());

        Pessoa mudada = servico.registrar("Maria", Relacao.AMIGO, null, null).pessoa();
        assertEquals(Relacao.AMIGO, mudada.relacao());
        assertEquals(Arquetipo.CUIDADOR, mudada.arquetipo());
    }

    @Test
    void euEONomeDoUsuarioAtualizamOProtagonista() {
        PessoaService.Resultado r = servico.registrar("eu", Relacao.AMIGO, Arquetipo.HEROI, "quer abrir um negócio");
        Pessoa porNome = servico.registrar("Yan", null, Arquetipo.SABIO, null).pessoa();

        assertFalse(r.nova());
        assertEquals("PES-000", r.pessoa().id());
        assertEquals(Relacao.PROTAGONISTA, r.pessoa().relacao(), "a relação do protagonista nunca muda");
        assertEquals("PES-000", porNome.id());
        assertEquals(Arquetipo.SABIO, porNome.arquetipo());
        assertEquals(1, repositorio.pessoas.size());
    }

    @Test
    void definirMeuArquetipoExigeUmArquetipoValido() {
        assertEquals(Arquetipo.EXPLORADOR, servico.definirMeuArquetipo(Arquetipo.EXPLORADOR).arquetipo());
        RegraDeNegocioException erro = assertThrows(RegraDeNegocioException.class,
                () -> servico.definirMeuArquetipo(Arquetipo.INDEFINIDO));
        assertTrue(erro.getMessage().contains("Herói"));
    }

    @Test
    void localizaPorIdNomeParcialENaoAdivinhaQuandoHaDuvida() {
        servico.registrar("Maria Silva", Relacao.AMIGO, null, null);
        servico.registrar("Maria Souza", Relacao.COLEGA, null, null);
        servico.registrar("João", Relacao.CHEFE, null, null);

        assertEquals("PES-003", servico.buscar("joão").orElseThrow().id());
        assertEquals("PES-001", servico.buscar("Maria Silva").orElseThrow().id());
        assertEquals("PES-002", servico.buscar("pes-002").orElseThrow().id());
        assertTrue(servico.buscar("Pedro").isEmpty());
        RegraDeNegocioException erro = assertThrows(RegraDeNegocioException.class, () -> servico.buscar("Maria"));
        assertTrue(erro.getMessage().contains("PES-001") && erro.getMessage().contains("PES-002"));
    }

    @Test
    void naoAnotaDadosSensiveisDeTerceirosMasAceitaOsDoProprioUsuario() {
        servico.registrar("Ana", Relacao.AMIGO, null, null);

        RegraDeNegocioException erro = assertThrows(RegraDeNegocioException.class,
                () -> servico.registrarTraco("Ana", "está com depressão"));
        assertTrue(erro.getMessage().contains("dados sensíveis"));
        assertThrows(RegraDeNegocioException.class, () -> servico.registrarCostume("Ana", "vai à igreja todo domingo"));
        assertThrows(RegraDeNegocioException.class, () -> servico.registrarInteracao("Ana", "falamos do partido dela", Tom.NEUTRO, "conversa"));
        assertThrows(RegraDeNegocioException.class, () -> servico.registrar("Ana", null, null, "faz terapia"));
        assertTrue(servico.buscar("Ana").orElseThrow().tracos().isEmpty());

        // o que o usuário conta sobre si é decisão dele
        Pessoa eu = servico.registrarTraco("eu", "em tratamento médico, por isso cansado");
        assertEquals(1, eu.tracos().size());
    }

    @Test
    void sensiveisPodemSerLiberadosPorConfiguracao() {
        PessoaService liberado = new PessoaService(new RepositorioEmMemoria(), relogio, "Yan", false);
        liberado.registrar("Ana", Relacao.AMIGO, null, null);
        assertEquals(1, liberado.registrarTraco("Ana", "faz terapia às quartas").tracos().size());
    }

    @Test
    void recusaSegredosTextosVaziosOuLongosENomesInvalidos() {
        servico.registrar("Ana", Relacao.AMIGO, null, null);

        assertThrows(RegraDeNegocioException.class, () -> servico.registrarTraco("Ana", "a senha dela é abc12345"));
        assertThrows(RegraDeNegocioException.class, () -> servico.registrarTraco("Ana", " "));
        assertThrows(RegraDeNegocioException.class, () -> servico.registrarTraco("Ana", "x".repeat(201)));
        assertThrows(RegraDeNegocioException.class, () -> servico.registrar("", null, null, null));
        assertThrows(RegraDeNegocioException.class, () -> servico.registrar("A", null, null, null));
    }

    @Test
    void anotarSobreAlguemNovoCriaAPessoaComRelacaoADescobrir() {
        Pessoa p = servico.registrarCostume("Carlos", "liga todo domingo à noite");

        assertEquals("PES-001", p.id());
        assertEquals(Relacao.INDEFINIDA, p.relacao());
        assertEquals(List.of("liga todo domingo à noite"), p.costumes());
    }

    @Test
    void tracosCostumesEInteracoesTemLimite() {
        servico.registrar("Ana", Relacao.AMIGO, null, null);
        for (int i = 0; i < 50; i++) {
            servico.registrarInteracao("Ana", "conversa número " + i, Tom.NEUTRO, "conversa");
        }
        for (int i = 0; i < 15; i++) {
            servico.registrarTraco("Ana", "traço " + i);
        }
        Pessoa ana = servico.buscar("Ana").orElseThrow();

        assertEquals(PessoaService.MAXIMO_DE_INTERACOES, ana.interacoes().size());
        assertEquals("conversa número 49", ana.interacoes().get(ana.interacoes().size() - 1).resumo());
        assertEquals(PessoaService.MAXIMO_DE_TRACOS, ana.tracos().size());
        assertEquals("traço 14", ana.tracos().get(ana.tracos().size() - 1));
    }

    @Test
    void interacaoNaoPodeSerComOProprioUsuario() {
        assertThrows(RegraDeNegocioException.class, () -> servico.registrarInteracao("eu", "conversei comigo", Tom.NEUTRO, "conversa"));
    }

    @Test
    void esquecerRemoveAPessoaMasNaoOProtagonista() {
        servico.protagonista();
        servico.registrar("Ana", Relacao.AMIGO, null, null);

        assertEquals("Ana", servico.esquecer("Ana").nome());
        assertTrue(servico.buscar("Ana").isEmpty());
        assertThrows(PessoaNaoEncontradaException.class, () -> servico.esquecer("Ana"));
        assertThrows(RegraDeNegocioException.class, () -> servico.esquecer("eu"));
    }

    @Test
    void dinamicaDetectaEsfriamentoEMelhora() {
        servico.registrar("Ana", Relacao.AMIGO, null, null);
        Instant inicio = ApoioDeTeste.AGORA.minus(Duration.ofDays(70));
        for (int i = 0; i < 10; i++) {
            servico.registrarInteracao("Ana", "conversa " + i, i < 5 ? Tom.POSITIVO : Tom.TENSO, "conversa", inicio.plus(Duration.ofDays(i * 7L)));
        }
        PessoaService.Dinamica d = servico.dinamica(servico.buscar("Ana").orElseThrow());

        assertEquals(10, d.total());
        assertEquals(5, d.positivas());
        assertEquals(5, d.tensas());
        assertEquals("esfriando", d.tendencia());
        assertEquals(7L, Math.round(d.intervaloMedioEmDias()));
        assertEquals(7L, d.diasDesdeAUltima().longValue());
        assertFalse(d.atrasada());

        servico.registrar("Bia", Relacao.AMIGO, null, null);
        for (int i = 0; i < 10; i++) {
            servico.registrarInteracao("Bia", "conversa " + i, i < 5 ? Tom.TENSO : Tom.POSITIVO, "conversa", inicio.plus(Duration.ofDays(i * 7L)));
        }
        assertEquals("melhorando", servico.dinamica(servico.buscar("Bia").orElseThrow()).tendencia());
    }

    @Test
    void dinamicaSemDadosSuficientesNaoInventaTendencia() {
        servico.registrar("Ana", Relacao.AMIGO, null, null);
        servico.registrarInteracao("Ana", "papo rápido", Tom.TENSO, "conversa");
        PessoaService.Dinamica d = servico.dinamica(servico.buscar("Ana").orElseThrow());

        assertEquals("sem dados suficientes", d.tendencia());
        assertEquals(0L, d.diasDesdeAUltima().longValue());
        assertFalse(d.atrasada());
        assertEquals(null, d.intervaloMedioEmDias());
    }

    @Test
    void atrasoSoApareceQuandoPassaDoRitmoNormalEDe21Dias() {
        servico.registrar("Ana", Relacao.FAMILIA, null, null);
        Instant inicio = ApoioDeTeste.AGORA.minus(Duration.ofDays(100));
        for (int i = 0; i < 4; i++) {
            servico.registrarInteracao("Ana", "conversa " + i, Tom.POSITIVO, "conversa", inicio.plus(Duration.ofDays(i * 5L)));
        }
        // última há 85 dias, ritmo de 5 dias
        assertTrue(servico.dinamica(servico.buscar("Ana").orElseThrow()).atrasada());
        assertTrue(servico.perguntas().stream().anyMatch(p -> p.chave().equals("pessoa:PES-001:atraso") && p.texto().contains("85 dias")));
    }

    @Test
    void fichaMostraArquetipoCostumesEUltimasInteracoes() {
        servico.registrar("Maria", Relacao.FAMILIA, Arquetipo.CUIDADOR, "faz mestrado");
        servico.registrarCostume("Maria", "liga aos domingos");
        servico.registrarInteracao("Maria", "combinamos o almoço", Tom.POSITIVO, "conversa");

        String ficha = servico.ficha(servico.buscar("Maria").orElseThrow());

        assertTrue(ficha.startsWith("PES-001 | Maria | Família | Coadjuvante | Arquétipo: Cuidador (busca proteger e servir"));
        assertTrue(ficha.contains("Universo: faz mestrado"));
        assertTrue(ficha.contains("Costumes: liga aos domingos"));
        assertTrue(ficha.contains("Interações: 1 (1 boas, 0 neutras, 0 tensas)"));
        assertTrue(ficha.contains("16/10 (boa, conversa): combinamos o almoço"));
        assertTrue(ficha.contains("Último contato hoje"));
    }

    @Test
    void panoramaComecaPeloProtagonistaRespeitaOLimiteEAvisaOQueFoiOmitido() {
        assertTrue(servico.panorama(1000).startsWith("Ainda não conheço"));

        servico.definirMeuArquetipo(Arquetipo.HEROI);
        servico.registrar("Maria", Relacao.FAMILIA, Arquetipo.CUIDADOR, "faz mestrado");
        servico.registrarCostume("Maria", "liga aos domingos");
        servico.registrarInteracao("Maria", "almoço", Tom.TENSO, "conversa");
        for (int i = 0; i < 8; i++) {
            servico.registrar("Pessoa Numero" + i, Relacao.AMIGO, null, "universo longo ".repeat(5));
        }

        String completo = servico.panorama(5000);
        String curto = servico.panorama(300);

        assertTrue(completo.startsWith("- O usuário (Yan, o protagonista), arquétipo Herói:"));
        assertTrue(completo.contains("- Maria (Família), arquétipo Cuidador: universo: faz mestrado. costumes: liga aos domingos. último contato hoje."));
        assertTrue(curto.length() < 420);
        assertTrue(curto.contains("pessoas omitidas"));
    }

    @Test
    void listarPoeOProtagonistaPrimeiroEDepoisQuemFoiVistoPorUltimo() {
        servico.protagonista();
        servico.registrar("Antiga", Relacao.AMIGO, null, null);
        relogio.avancar(Duration.ofDays(1));
        servico.registrar("Recente", Relacao.AMIGO, null, null);
        relogio.avancar(Duration.ofDays(1));
        servico.registrarInteracao("Antiga", "papo rápido", Tom.NEUTRO, "conversa");

        List<String> nomes = servico.listar().stream().map(Pessoa::nome).toList();

        assertEquals(List.of("Yan", "Antiga", "Recente"), nomes);
    }

    @Test
    void perguntasSaemDasLacunasNaOrdemDeImportancia() {
        servico.protagonista();
        servico.registrar("Ana", Relacao.INDEFINIDA, null, null);
        servico.registrar("Caio", Relacao.AMIGO, null, null);
        servico.registrarInteracao("Caio", "reunião", Tom.TENSO, "conversa");
        servico.registrarInteracao("Caio", "almoço", Tom.TENSO, "conversa");
        servico.registrarTraco("Caio", "cuida de todos e ajuda sempre");

        List<Pergunta> perguntas = servico.perguntas();
        List<String> chaves = perguntas.stream().map(Pergunta::chave).toList();

        assertTrue(chaves.contains("protagonista:arquetipo"));
        assertTrue(chaves.contains("pessoa:PES-001:relacao"));
        assertTrue(chaves.contains("pessoa:PES-002:tensao"));
        assertTrue(chaves.contains("pessoa:PES-002:arquetipo"));
        assertFalse(chaves.contains("pessoa:PES-001:arquetipo"), "sem pistas nem interações, ainda não vale perguntar");
        Pergunta arquetipo = perguntas.stream().filter(p -> p.chave().equals("pessoa:PES-002:arquetipo")).findFirst().orElseThrow();
        assertTrue(arquetipo.texto().contains("Cuidador"));
        assertTrue(perguntas.stream().filter(p -> p.chave().equals("protagonista:arquetipo")).findFirst().orElseThrow().prioridade() == 0);
    }

    @Test
    void perguntaSomeQuandoALacunaEPreenchida() {
        servico.protagonista();
        servico.definirMeuArquetipo(Arquetipo.SABIO);
        servico.registrar("Ana", Relacao.AMIGO, Arquetipo.AMANTE, "viaja muito");
        servico.registrarInteracao("Ana", "papo rápido", Tom.NEUTRO, "conversa");

        assertTrue(servico.perguntas().isEmpty());
    }

    @Test
    void perguntaSobreUniversoAparecePoisHaInteracaoESemUniverso() {
        servico.registrar("Ana", Relacao.AMIGO, Arquetipo.AMANTE, null);
        servico.registrarInteracao("Ana", "papo rápido", Tom.NEUTRO, "conversa");

        assertTrue(servico.perguntas().stream().anyMatch(p -> p.chave().equals("pessoa:PES-001:universo")));
        assertNotNull(servico.protagonista());
    }

    @Test
    void nomeDoDonoFicaGravadoEApagaAFichaCriadaPorEngano() {
        PessoaService semNome = new PessoaService(new RepositorioEmMemoria(), relogio, null, true);
        assertFalse(semNome.nomeDoProtagonista().isPresent());
        semNome.registrar("Ian", Relacao.INDEFINIDA, Arquetipo.INDEFINIDO, "");   // visita criada por engano

        semNome.definirNomeDoProtagonista("Ian");

        assertEquals("Ian", semNome.nomeDoProtagonista().orElseThrow());
        assertEquals("Ian", semNome.protagonista().nome());
        assertEquals(1, semNome.listar().stream().filter(p -> p.nome().equals("Ian")).count());
    }
}
