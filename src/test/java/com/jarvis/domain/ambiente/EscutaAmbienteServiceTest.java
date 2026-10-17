package com.jarvis.domain.ambiente;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.ambiente.Fakes.CapturaFalsa;
import com.jarvis.domain.ambiente.Fakes.CiclosEmMemoria;
import com.jarvis.domain.ambiente.Fakes.LeitorFalso;
import com.jarvis.domain.ambiente.Fakes.PerfilEmMemoria;
import com.jarvis.domain.ambiente.Fakes.PessoasEmMemoria;
import com.jarvis.domain.ambiente.Fakes.RelogioMutavel;
import com.jarvis.domain.ambiente.Fakes.TranscritorFalso;
import com.jarvis.domain.pessoa.Pergunta;
import com.jarvis.domain.pessoa.Pessoa;
import com.jarvis.domain.pessoa.PessoaService;
import com.jarvis.domain.pessoa.Tom;
import com.jarvis.domain.voice.AudioFala;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EscutaAmbienteServiceTest {

    private static final double F0_DO_USUARIO = 115;
    private static final double F0_DE_OUTRA_PESSOA = 220;

    private final RelogioMutavel relogio = new RelogioMutavel();
    private final CapturaFalsa captura = new CapturaFalsa();
    private final TranscritorFalso transcritor = new TranscritorFalso();
    private final LeitorFalso leitor = new LeitorFalso();
    private final PerfilEmMemoria perfilRepo = new PerfilEmMemoria();
    private final CiclosEmMemoria ciclosRepo = new CiclosEmMemoria();
    private final PessoasEmMemoria pessoasRepo = new PessoasEmMemoria();
    private final PessoaService pessoas = new PessoaService(pessoasRepo, relogio, "Yan", true);
    private final PerfilDeVoz perfil = new PerfilDeVoz();
    private final CiclosDeRotina ciclos = new CiclosDeRotina(relogio);
    private boolean ouvidoLocal = true;
    private boolean filtrarSensiveis = true;
    private final java.util.List<com.jarvis.domain.diario.Anotacao> gravadas = new java.util.ArrayList<>();
    private final com.jarvis.domain.diario.DiarioDeConversas diario = new com.jarvis.domain.diario.DiarioDeConversas(
            new com.jarvis.domain.diario.DiarioRepository() {
                public java.util.List<com.jarvis.domain.diario.Anotacao> listar() {
                    return gravadas;
                }

                public void salvar(java.util.List<com.jarvis.domain.diario.Anotacao> a) {
                    gravadas.clear();
                    gravadas.addAll(a);
                }
            }, relogio, java.util.List::of);

    private EscutaAmbienteService servico(boolean permitida) {
        return new EscutaAmbienteService(captura, transcritor, leitor, perfil, perfilRepo, ciclos, ciclosRepo, pessoas,
                () -> ouvidoLocal, permitida, filtrarSensiveis, Runnable::run, relogio, diario);
    }

    private void calibrar() {
        for (int i = 0; i < 6; i++) {
            perfil.aprender(AnalisadorDeVoz.analisar(Sinais.voz(F0_DO_USUARIO, 1.5, 0.3), Sinais.TAXA).orElseThrow());
        }
    }

    private Trecho trecho(double f0, double segundos) {
        return new Trecho(Sinais.voz(f0, segundos, 0.3), Sinais.TAXA, relogio.instant());
    }

    // --- ligar ----------------------------------------------------------------------------

    @Test
    void naoLigaSemPermissaoNaConfiguracao() {
        EscutaAmbienteService s = servico(false);

        RegraDeNegocioException erro = assertThrows(RegraDeNegocioException.class, s::ligar);

        assertTrue(erro.getMessage().contains("bloqueada"));
        assertFalse(s.ligada());
        assertFalse(captura.ativa);
    }

    @Test
    void naoLigaComOuvidoNaNuvem() {
        ouvidoLocal = false;
        EscutaAmbienteService s = servico(true);

        RegraDeNegocioException erro = assertThrows(RegraDeNegocioException.class, s::ligar);

        assertTrue(erro.getMessage().contains("nuvem"));
        assertFalse(captura.ativa);
    }

    @Test
    void ligaEDesligaEContaEstado() {
        EscutaAmbienteService s = servico(true);

        String ligada = s.ligar();
        assertTrue(s.ligada() && captura.ativa);
        assertTrue(ligada.startsWith("Escuta ambiente ligada."));
        assertTrue(ligada.contains("faltam 5 falas"));
        assertEquals(ligada, s.ligar(), "ligar de novo só informa o estado");

        assertEquals("Escuta ambiente desligada.", s.desligar());
        assertFalse(captura.ativa);
        assertEquals("A escuta ambiente já estava desligada.", s.desligar());
    }

    @Test
    void falhaDoMicrofoneNaoDeixaLigadaPelaMetade() {
        captura.falhaAoIniciar = Fakes.falha("sem microfone");
        EscutaAmbienteService s = servico(true);

        assertThrows(RuntimeException.class, s::ligar);

        assertFalse(s.ligada());
    }

    // --- aprender a voz do usuário ----------------------------------------------------------

    @Test
    void aprendeATonalidadeDoUsuarioACadaFalaComOJarvis() {
        leitor.audio = new AudioFala(Sinais.voz(F0_DO_USUARIO, 1.5, 0.3), Sinais.TAXA);
        EscutaAmbienteService s = servico(true);

        for (int i = 0; i < 5; i++) {
            s.aprenderVozDoUsuario(Path.of("fala.wav"));
        }

        assertTrue(perfil.calibrado());
        assertEquals(5, perfilRepo.gravacoes);
        assertEquals(5, perfilRepo.salvo.amostras());
        assertTrue(s.status().contains("Conheço o tom da sua voz (5 falas)"));
    }

    @Test
    void naoAprendeSeAEscutaNaoFoiPermitidaENuncaFalhaAConversa() {
        leitor.audio = new AudioFala(Sinais.voz(F0_DO_USUARIO, 1.5, 0.3), Sinais.TAXA);
        servico(false).aprenderVozDoUsuario(Path.of("fala.wav"));
        assertEquals(0, perfil.amostras());

        leitor.falha = Fakes.falha("arquivo ruim");
        servico(true).aprenderVozDoUsuario(Path.of("fala.wav"));
        assertEquals(0, perfil.amostras());
    }

    private VozesConhecidas vozesEmMemoria(java.util.Map<String, VozesConhecidas.Voz> disco) {
        return new VozesConhecidas(new VozesConhecidas.Repositorio() {
            public java.util.Map<String, VozesConhecidas.Voz> carregar() {
                return new java.util.HashMap<>(disco);
            }

            public void salvar(java.util.Map<String, VozesConhecidas.Voz> v) {
                disco.clear();
                disco.putAll(v);
            }
        });
    }

    @Test
    void naFalaPeloBotaoAVozDeOutraPessoaNaoContaminaOPerfilDoDono() {
        calibrar();
        int antes = perfil.amostras();
        leitor.audio = new AudioFala(Sinais.voz(F0_DE_OUTRA_PESSOA, 1.5, 0.3), Sinais.TAXA);
        EscutaAmbienteService s = servico(true);

        s.aprenderVozDoUsuario(Path.of("fala.wav"));

        assertEquals(antes, perfil.amostras(), "a voz de outra pessoa não pode entrar no perfil do dono");
        assertEquals(Falante.OUTRO, s.consumirQuemChamou(Duration.ofSeconds(30)).orElseThrow().falante());
    }

    @Test
    void naFalaPeloBotaoReconheceOdonoEAPessoaApresentadaPeloNome() {
        calibrar();
        java.util.Map<String, VozesConhecidas.Voz> disco = new java.util.HashMap<>();
        EscutaAmbienteService s = servico(true);
        s.usarVozesConhecidas(vozesEmMemoria(disco));
        Caracteristicas dela = AnalisadorDeVoz.analisar(Sinais.voz(F0_DE_OUTRA_PESSOA, 1.5, 0.3), Sinais.TAXA).orElseThrow();
        for (int i = 0; i < 3; i++) {
            s.vozesConhecidasParaTeste().memorizar("Natália", dela.f0(), dela.zcr(), dela.timbre());
        }

        leitor.audio = new AudioFala(Sinais.voz(F0_DE_OUTRA_PESSOA, 1.5, 0.3), Sinais.TAXA);
        s.aprenderVozDoUsuario(Path.of("fala.wav"));
        EscutaAmbienteService.QuemChamou ela = s.consumirQuemChamou(Duration.ofSeconds(30)).orElseThrow();
        assertEquals("Natália", ela.nome());

        leitor.audio = new AudioFala(Sinais.voz(F0_DO_USUARIO, 1.5, 0.3), Sinais.TAXA);
        s.aprenderVozDoUsuario(Path.of("fala.wav"));
        EscutaAmbienteService.QuemChamou eu = s.consumirQuemChamou(Duration.ofSeconds(30)).orElseThrow();
        assertEquals(Falante.USUARIO, eu.falante());
        assertEquals(null, eu.nome());
    }

    @Test
    void dizerQueEssaEAMinhaVozRefazOPerfilQuandoEleFoiMisturadoComOutrasVozes() {
        calibrar();
        leitor.audio = new AudioFala(Sinais.voz(F0_DE_OUTRA_PESSOA, 1.5, 0.3), Sinais.TAXA);
        EscutaAmbienteService s = servico(true);
        s.aprenderVozDoUsuario(Path.of("fala.wav"));
        EscutaAmbienteService.QuemChamou quem = s.consumirQuemChamou(Duration.ofSeconds(30)).orElseThrow();
        double antes = perfil.mediaF0();

        s.ensinarMinhaVoz(quem);

        assertTrue(Math.abs(perfil.mediaF0() - quem.medidas().f0()) < Math.abs(antes - quem.medidas().f0()));
        assertEquals(3, perfil.amostras(), "o perfil recomeçou só com a voz ensinada");
    }

    // --- processar falas ------------------------------------------------------------------

    @Test
    void falaDoUsuarioSoConta_naoETranscrita() {
        calibrar();
        EscutaAmbienteService s = servico(true);
        s.ligar();

        s.processar(trecho(F0_DO_USUARIO + 3, 3));

        assertEquals(0, transcritor.chamadas);
        assertTrue(ciclos.exportar().usuario().length > 0);
        assertEquals(3, java.util.Arrays.stream(ciclos.exportar().usuario()).sum());
        assertEquals(0, java.util.Arrays.stream(ciclos.exportar().outros()).sum());
        assertEquals(1, ciclosRepo.gravacoes);
    }

    @Test
    void semCalibragemNadaEhTranscritoMasOCicloNaoContaTambem() {
        EscutaAmbienteService s = servico(true);
        s.ligar();

        s.processar(trecho(F0_DE_OUTRA_PESSOA, 3));

        assertEquals(0, transcritor.chamadas);
        assertEquals(0, java.util.Arrays.stream(ciclos.exportar().outros()).sum());
    }

    @Test
    void falaDeOutraPessoaEhTranscritaEViraPalavrasChaveEPergunta() {
        calibrar();
        transcritor.resposta = t -> "vamos jantar sexta no restaurante novo, o restaurante é perto do shopping";
        EscutaAmbienteService s = servico(true);
        s.ligar();

        s.processar(trecho(F0_DE_OUTRA_PESSOA, 22));
        assertEquals(1, transcritor.chamadas);
        assertEquals(22, java.util.Arrays.stream(ciclos.exportar().outros()).sum());

        assertTrue(s.perguntas(true).isEmpty(), "ainda está no meio da conversa");
        relogio.avancar(Duration.ofMinutes(5));
        List<Pergunta> comAssuntos = s.perguntas(true);
        List<Pergunta> semAssuntos = s.perguntas(false);

        assertEquals(1, comAssuntos.size());
        assertEquals("voz:voz a", comAssuntos.get(0).chave());
        assertTrue(comAssuntos.get(0).texto().contains("voz a"));
        assertTrue(comAssuntos.get(0).texto().contains("restaurante"), comAssuntos.get(0).texto());
        assertFalse(semAssuntos.get(0).texto().contains("restaurante"), "com cérebro na nuvem não vão palavras de terceiros");
        assertTrue(semAssuntos.get(0).texto().contains("Quem era?"));
    }

    @Test
    void conversaCurtaNaoGeraPergunta() {
        calibrar();
        transcritor.resposta = t -> "bom dia pessoal tudo bem";
        EscutaAmbienteService s = servico(true);
        s.ligar();

        s.processar(trecho(F0_DE_OUTRA_PESSOA, 5));
        relogio.avancar(Duration.ofMinutes(10));

        assertTrue(s.perguntas(true).isEmpty());
    }

    @Test
    void textoComSegredoOuAssuntoSensivelNaoViraPalavraChave() {
        calibrar();
        EscutaAmbienteService s = servico(true);
        s.ligar();

        transcritor.resposta = t -> "minha senha do banco é abc12345 anota aí";
        s.processar(trecho(F0_DE_OUTRA_PESSOA, 11));
        transcritor.resposta = t -> "ela está com depressão e faz tratamento médico por causa da religião, falamos sobre futebol";
        s.processar(trecho(F0_DE_OUTRA_PESSOA, 11));
        relogio.avancar(Duration.ofMinutes(5));

        String texto = s.perguntas(true).get(0).texto();
        assertFalse(texto.contains("abc12345") || texto.contains("senha") || texto.contains("banco"), texto);
        assertFalse(texto.contains("depress") || texto.contains("religi") || texto.contains("tratamento"), texto);
        assertTrue(texto.contains("futebol"), texto);
    }

    @Test
    void falhaNaTranscricaoNaoDerrubaEAindaContaOTempo() {
        calibrar();
        transcritor.resposta = t -> {
            throw Fakes.falha("whisper fora do ar");
        };
        EscutaAmbienteService s = servico(true);
        s.ligar();

        s.processar(trecho(F0_DE_OUTRA_PESSOA, 22));
        relogio.avancar(Duration.ofMinutes(5));

        assertEquals(22, java.util.Arrays.stream(ciclos.exportar().outros()).sum());
        assertEquals(1, s.perguntas(true).size());
    }

    @Test
    void seOOuvidoDeixarDeSerLocalDesligaEntaoNadaVaiParaANuvem() {
        calibrar();
        EscutaAmbienteService s = servico(true);
        s.ligar();
        ouvidoLocal = false;

        s.processar(trecho(F0_DE_OUTRA_PESSOA, 5));

        assertFalse(s.ligada());
        assertFalse(captura.ativa);
        assertEquals(0, transcritor.chamadas);
    }

    @Test
    void desligadaIgnoraTrechosQueChegarem() {
        calibrar();
        EscutaAmbienteService s = servico(true);

        s.processar(trecho(F0_DE_OUTRA_PESSOA, 5));

        assertEquals(0, transcritor.chamadas);
        assertEquals(0, ciclosRepo.gravacoes);
    }

    @Test
    void trechosVindosDaCapturaPassamPeloExecutor() {
        calibrar();
        transcritor.resposta = t -> "conversa sobre viagem de férias";
        EscutaAmbienteService s = servico(true);
        s.ligar();

        captura.destino.accept(trecho(F0_DE_OUTRA_PESSOA, 5));

        assertEquals(1, transcritor.chamadas);
    }

    // --- quem era? ------------------------------------------------------------------------

    private EscutaAmbienteService comConversaDaVozA(String texto, double segundos) {
        calibrar();
        transcritor.resposta = t -> texto;
        EscutaAmbienteService s = servico(true);
        s.ligar();
        s.processar(trecho(F0_DE_OUTRA_PESSOA, segundos));
        relogio.avancar(Duration.ofMinutes(5));
        return s;
    }

    @Test
    void desligarGuardaNoDiarioEmDiscoAsPalavrasDeVozesNaoIdentificadas() {
        EscutaAmbienteService s = comConversaDaVozA("planejando a viagem de férias para praia", 30);
        assertTrue(gravadas.isEmpty(), "enquanto a conversa não acaba, só em memória");

        s.desligar();
        s.desligar();

        assertEquals(1, gravadas.size());
        assertEquals("ambiente", gravadas.get(0).origem());
        assertEquals(java.util.List.of("voz a"), gravadas.get(0).pessoas());
        assertTrue(gravadas.get(0).palavras().contains("viagem"), gravadas.get(0).palavras().toString());
    }

    @Test
    void conversaIdentificadaVaiParaODiarioComONomeEUmaVezSo() {
        EscutaAmbienteService s = comConversaDaVozA("planejando a viagem de férias para praia", 30);

        s.identificarVoz("voz a", "Maria");
        s.desligar();

        assertEquals(1, gravadas.size());
        assertEquals(java.util.List.of("Maria"), gravadas.get(0).pessoas());
    }

    @Test
    void identificarVozRegistraAInteracaoNaPessoaComAssuntos() {
        EscutaAmbienteService s = comConversaDaVozA("planejando a viagem de férias para praia", 30);

        String resposta = s.identificarVoz("voz a", "Maria");

        assertTrue(resposta.contains("registrei 1 conversa"), resposta);
        Pessoa maria = pessoas.buscar("Maria").orElseThrow();
        assertEquals(1, maria.interacoes().size());
        assertEquals("ambiente", maria.interacoes().get(0).origem());
        assertEquals(Tom.NEUTRO, maria.interacoes().get(0).tom());
        assertTrue(maria.interacoes().get(0).resumo().contains("Conversa de uns 1 min por volta das 14:00"), maria.interacoes().get(0).resumo());
        assertTrue(maria.interacoes().get(0).resumo().contains("viagem"), maria.interacoes().get(0).resumo());
        assertTrue(s.perguntas(true).isEmpty(), "depois de identificada, a voz deixa de ser perguntada");
    }

    @Test
    void identificarAceitaSoALetraEPessoaJaCadastrada() {
        pessoas.registrar("Maria", com.jarvis.domain.pessoa.Relacao.FAMILIA, null, null);
        EscutaAmbienteService s = comConversaDaVozA("conversa sobre o almoço de domingo", 30);

        s.identificarVoz("A", "maria");

        assertEquals(1, pessoas.listar().stream().filter(p -> p.nome().equals("Maria")).count());
        assertEquals(1, pessoas.buscar("Maria").orElseThrow().interacoes().size());
    }

    @Test
    void vozJaIdentificadaRegistraAsProximasConversasSozinhaQuandoTerminam() {
        EscutaAmbienteService s = comConversaDaVozA("conversa sobre o almoço de domingo", 30);
        s.identificarVoz("voz a", "Maria");
        relogio.avancar(Duration.ofHours(1));

        transcritor.resposta = t -> "agora falando de trabalho e reunião";
        s.processar(trecho(F0_DE_OUTRA_PESSOA, 15));
        assertEquals(1, pessoas.buscar("Maria").orElseThrow().interacoes().size(), "ainda em andamento");
        relogio.avancar(Duration.ofMinutes(5));
        s.perguntas(true);

        assertEquals(2, pessoas.buscar("Maria").orElseThrow().interacoes().size());
    }

    @Test
    void ignorarDescartaAVozParaSempre() {
        EscutaAmbienteService s = comConversaDaVozA("noticiário falando de economia", 30);

        assertTrue(s.identificarVoz("voz a", "TV").contains("ignoro"));
        assertTrue(s.perguntas(true).isEmpty());
        int chamadas = transcritor.chamadas;
        s.processar(trecho(F0_DE_OUTRA_PESSOA, 30));
        assertEquals(chamadas, transcritor.chamadas, "voz ignorada nem é transcrita");
        assertTrue(pessoas.listar().isEmpty());
    }

    @Test
    void identificarVozInexistenteOuSemNomeExplicaOProblema() {
        EscutaAmbienteService s = comConversaDaVozA("conversa sobre o almoço de domingo", 30);

        RegraDeNegocioException desconhecida = assertThrows(RegraDeNegocioException.class, () -> s.identificarVoz("voz z", "Maria"));
        assertTrue(desconhecida.getMessage().contains("voz a"));
        assertThrows(RegraDeNegocioException.class, () -> s.identificarVoz("voz a", "  "));
        assertTrue(pessoas.listar().isEmpty());
    }

    @Test
    void conversasNaoIdentificadasExpiramEmSeisHoras() {
        EscutaAmbienteService s = comConversaDaVozA("conversa sobre o almoço de domingo", 30);
        assertEquals(1, s.perguntas(true).size());

        relogio.avancar(Duration.ofHours(7));

        assertTrue(s.perguntas(true).isEmpty());
        assertTrue(s.identificarVoz("voz a", "Maria").contains("registrei 0 conversas"));
        assertTrue(pessoas.buscar("Maria").isEmpty() || pessoas.buscar("Maria").get().interacoes().isEmpty());
    }

    @Test
    void duasVozesDiferentesViramDuasPerguntas() {
        calibrar();
        transcritor.resposta = t -> "conversa comprida sobre assuntos variados";
        EscutaAmbienteService s = servico(true);
        s.ligar();
        s.processar(trecho(F0_DE_OUTRA_PESSOA, 22));
        s.processar(trecho(300, 22));
        relogio.avancar(Duration.ofMinutes(5));

        List<String> chaves = s.perguntas(false).stream().map(Pergunta::chave).toList();

        assertEquals(List.of("voz:voz a", "voz:voz b"), chaves);
        assertTrue(s.status().contains("Vozes ainda sem nome: 2."));
    }

    @Test
    void resumoDeRotinasUsaOsCiclosAcumulados() {
        EscutaAmbienteService s = servico(true);
        assertTrue(s.resumoDeRotinas().startsWith("Ainda estou coletando"));
    }

    // --- chamado por voz ------------------------------------------------------------------

    private ComandoPorVoz comandoParaTeste(java.util.List<String> pedidos, java.util.concurrent.ScheduledExecutorService agendador) {
        ComandoPorVoz comando = new ComandoPorVoz(agendador, java.time.Clock.systemUTC(), Duration.ofMillis(200));
        comando.ouvir(new ComandoPorVoz.Ouvinte() {
            public void janelaAberta() {
            }

            public void janelaFechadaSemPedido() {
            }

            public void enviar(String pedido) {
                pedidos.add(pedido);
            }
        });
        return comando;
    }

    @Test
    void jarvisDitoPorVozQueOPerfilTomouPorOutraPessoaAindaChamaOJarvis() throws Exception {
        calibrar();
        java.util.concurrent.ScheduledExecutorService agendador = java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
        try {
            java.util.List<String> pedidos = new java.util.concurrent.CopyOnWriteArrayList<>();
            EscutaAmbienteService s = servico(true);
            s.usarComandoPorVoz(comandoParaTeste(pedidos, agendador));
            s.ligar();
            transcritor.resposta = t -> "Jarvis, que horas são?";

            s.processar(trecho(F0_DE_OUTRA_PESSOA, 1.5));
            Thread.sleep(700);

            assertEquals(List.of("que horas são?"), pedidos);
            EscutaAmbienteService.QuemChamou quem = s.consumirQuemChamou(Duration.ofSeconds(30)).orElseThrow();
            assertEquals(Falante.OUTRO, quem.falante());
            assertTrue(quem.rotulo() != null);
            assertTrue(s.consumirQuemChamou(Duration.ofSeconds(30)).isEmpty(), "só pode ser consumido uma vez");
        } finally {
            agendador.shutdownNow();
        }
    }

    @Test
    void cadaChamadoDoUsuarioAfinaOPerfilDaVoz() throws Exception {
        calibrar();
        java.util.concurrent.ScheduledExecutorService agendador = java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
        try {
            EscutaAmbienteService s = servico(true);
            s.usarComandoPorVoz(comandoParaTeste(new java.util.concurrent.CopyOnWriteArrayList<>(), agendador));
            s.ligar();
            int antes = perfil.amostras();
            transcritor.resposta = t -> "Jarvis, abre a agenda";

            s.processar(trecho(F0_DO_USUARIO, 1.5));

            assertTrue(perfil.amostras() > antes, "o perfil devia ter aprendido com o chamado");
            assertEquals(Falante.USUARIO, s.consumirQuemChamou(Duration.ofSeconds(30)).orElseThrow().falante());
        } finally {
            agendador.shutdownNow();
        }
    }

    @Test
    void conversaDeOutraPessoaSemJarvisContinuaSoVirandoPalavrasChave() throws Exception {
        calibrar();
        java.util.concurrent.ScheduledExecutorService agendador = java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
        try {
            java.util.List<String> pedidos = new java.util.concurrent.CopyOnWriteArrayList<>();
            EscutaAmbienteService s = servico(true);
            s.usarComandoPorVoz(comandoParaTeste(pedidos, agendador));
            s.ligar();
            transcritor.resposta = t -> "vamos jantar macarrão hoje";

            s.processar(trecho(F0_DE_OUTRA_PESSOA, 21));
            Thread.sleep(400);

            assertTrue(pedidos.isEmpty());
            assertTrue(s.consumirQuemChamou(Duration.ofSeconds(30)).isEmpty());
            assertEquals(1, transcritor.chamadas);
        } finally {
            agendador.shutdownNow();
        }
    }

    // --- vozes que ficam gravadas ---------------------------------------------------------

    @Test
    void quemFoiApresentadoEhReconhecidoDeNovoDepoisDeReabrirOJarvis() {
        calibrar();
        java.util.Map<String, VozesConhecidas.Voz> disco = new java.util.HashMap<>();
        VozesConhecidas.Repositorio repo = new VozesConhecidas.Repositorio() {
            public java.util.Map<String, VozesConhecidas.Voz> carregar() {
                return new java.util.HashMap<>(disco);
            }

            public void salvar(java.util.Map<String, VozesConhecidas.Voz> v) {
                disco.clear();
                disco.putAll(v);
            }
        };
        EscutaAmbienteService primeira = servico(true);
        primeira.usarVozesConhecidas(new VozesConhecidas(repo));
        primeira.ligar();
        primeira.processar(trecho(F0_DE_OUTRA_PESSOA, 3));
        primeira.identificarVoz("voz a", "Natalia");
        assertEquals(1, disco.size());
        primeira.desligar();

        // "reabre o app": serviço novo, agrupador novo, mas as vozes vêm do disco
        EscutaAmbienteService segunda = servico(true);
        segunda.usarVozesConhecidas(new VozesConhecidas(repo));
        segunda.ligar();
        segunda.processar(trecho(F0_DE_OUTRA_PESSOA, 3));

        assertEquals("Natalia", segunda.nomeDaVoz("voz a").orElseThrow());
    }

    @Test
    void vozDesconhecidaContinuaSemNome() {
        calibrar();
        EscutaAmbienteService s = servico(true);
        s.usarVozesConhecidas(new VozesConhecidas(new VozesConhecidas.Repositorio() {
            public java.util.Map<String, VozesConhecidas.Voz> carregar() {
                return java.util.Map.of("Natalia", new VozesConhecidas.Voz(150, 0.05, 5));
            }

            public void salvar(java.util.Map<String, VozesConhecidas.Voz> v) {
            }
        }));
        s.ligar();
        s.processar(trecho(F0_DE_OUTRA_PESSOA, 3));

        assertTrue(s.nomeDaVoz("voz a").isEmpty());
    }

    // --- ensinar vozes por comando ---------------------------------------------------------

    private ComandoPorVoz comandoSimples(java.util.concurrent.ScheduledExecutorService agendador) {
        ComandoPorVoz comando = new ComandoPorVoz(agendador, java.time.Clock.systemUTC(), Duration.ofMillis(100));
        comando.ouvir(new ComandoPorVoz.Ouvinte() {
            public void janelaAberta() {
            }

            public void janelaFechadaSemPedido() {
            }

            public void enviar(String pedido) {
            }
        });
        return comando;
    }

    @Test
    void essaEAMinhaVozEnsinaOPerfilComPesoDeVariasFalas() throws Exception {
        calibrar();
        java.util.concurrent.ScheduledExecutorService agendador = java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
        try {
            EscutaAmbienteService s = servico(true);
            s.usarComandoPorVoz(comandoSimples(agendador));
            s.ligar();
            transcritor.resposta = t -> "Jarvis, essa é a minha voz";
            s.processar(trecho(F0_DO_USUARIO, 2));
            EscutaAmbienteService.QuemChamou quem = s.consumirQuemChamou(Duration.ofSeconds(30)).orElseThrow();
            int antes = perfil.amostras();

            String resposta = s.ensinarMinhaVoz(quem);

            assertTrue(perfil.amostras() >= antes + 3, resposta);
            assertTrue(perfilRepo.salvo != null);
        } finally {
            agendador.shutdownNow();
        }
    }

    @Test
    void essaVozEDaNataliaGravaAVozMesmoSemApresentacaoAntes() throws Exception {
        calibrar();
        java.util.concurrent.ScheduledExecutorService agendador = java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
        try {
            java.util.Map<String, VozesConhecidas.Voz> disco = new java.util.HashMap<>();
            EscutaAmbienteService s = servico(true);
            s.usarVozesConhecidas(new VozesConhecidas(new VozesConhecidas.Repositorio() {
                public java.util.Map<String, VozesConhecidas.Voz> carregar() {
                    return new java.util.HashMap<>(disco);
                }

                public void salvar(java.util.Map<String, VozesConhecidas.Voz> v) {
                    disco.clear();
                    disco.putAll(v);
                }
            }));
            s.usarComandoPorVoz(comandoSimples(agendador));
            s.ligar();
            transcritor.resposta = t -> "Jarvis, essa voz é da Natalia";
            s.processar(trecho(F0_DE_OUTRA_PESSOA, 2));
            EscutaAmbienteService.QuemChamou quem = s.consumirQuemChamou(Duration.ofSeconds(30)).orElseThrow();

            s.ensinarVozDe(quem, "Natalia");

            assertTrue(disco.containsKey("Natalia"));
            assertEquals(3, disco.get("Natalia").amostras());
            assertTrue(disco.get("Natalia").timbre() != null && disco.get("Natalia").timbre().length == 8);
            assertThrows(RegraDeNegocioException.class, () -> s.ensinarVozDe(null, "Ana"));
            assertThrows(RegraDeNegocioException.class, () -> s.ensinarMinhaVoz(null));
        } finally {
            agendador.shutdownNow();
        }
    }

    @Test
    void chamadoDeVozIndeterminadaNaoEnsinaOPerfilDoUsuario() throws Exception {
        calibrar();
        java.util.concurrent.ScheduledExecutorService agendador = java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
        try {
            EscutaAmbienteService s = servico(true);
            s.usarComandoPorVoz(comandoSimples(agendador));
            s.ligar();
            transcritor.resposta = t -> "Jarvis, que horas são?";
            int antes = perfil.amostras();

            s.processar(trecho(F0_DO_USUARIO + 25, 2));   // entre a sua voz e a de outra pessoa

            assertEquals(antes, perfil.amostras());
        } finally {
            agendador.shutdownNow();
        }
    }
}
