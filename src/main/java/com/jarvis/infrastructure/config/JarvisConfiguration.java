package com.jarvis.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.application.service.Avaliador;
import com.jarvis.application.service.HistoricoDeAvaliacoes;
import com.jarvis.application.service.JarvisApplicationService;
import com.jarvis.application.service.LimitesDoContextoPessoal;
import com.jarvis.application.service.LimitesDoPrompt;
import com.jarvis.application.service.ResumoDoDia;
import com.jarvis.application.service.TemasDePesquisa;
import com.jarvis.domain.agenda.AgendaRepository;
import com.jarvis.domain.agenda.AgendaService;
import com.jarvis.domain.agente.Agente;
import com.jarvis.domain.agente.Coordenador;
import com.jarvis.domain.ambiente.CapturaContinua;
import com.jarvis.domain.ambiente.CiclosDeRotina;
import com.jarvis.domain.ambiente.CiclosRepository;
import com.jarvis.domain.ambiente.ComandoPorVoz;
import com.jarvis.domain.ambiente.EscutaAmbienteService;
import com.jarvis.domain.ambiente.PerfilDeVoz;
import com.jarvis.domain.ambiente.PerfilDeVozRepository;
import com.jarvis.domain.ambiente.TranscritorDeTrecho;
import com.jarvis.domain.ambiente.VozesConhecidas;
import com.jarvis.domain.aprendizado.RegistroDeAprendizado;
import com.jarvis.domain.avaliacao.Respondedor;
import com.jarvis.domain.conhecimento.ConhecimentoRepository;
import com.jarvis.domain.conhecimento.ConhecimentoService;
import com.jarvis.domain.conhecimento.Embedder;
import com.jarvis.domain.demanda.DemandaRepository;
import com.jarvis.domain.demanda.DemandaService;
import com.jarvis.domain.diario.DiarioDeConversas;
import com.jarvis.domain.diario.DiarioRepository;
import com.jarvis.domain.documento.Proposta;
import com.jarvis.domain.documento.RascunhoDoDocumento;
import com.jarvis.domain.financa.FinancaService;
import com.jarvis.domain.general.FabricaDeGenerais;
import com.jarvis.domain.general.FabricaProfunda;
import com.jarvis.domain.general.Grupo;
import com.jarvis.domain.general.MontadorDePrompt;
import com.jarvis.domain.general.RoteadorDeIntencao;
import com.jarvis.domain.github.GitHubGateway;
import com.jarvis.domain.habito.HabitosDeUso;
import com.jarvis.domain.impedimento.RegistroDeImpedimentos;
import com.jarvis.domain.lembrete.AvisadorDeLembretes;
import com.jarvis.domain.lembrete.LembreteRepository;
import com.jarvis.domain.lembrete.LembreteService;
import com.jarvis.domain.memoria.MemoriaRepository;
import com.jarvis.domain.memoria.MemoriaService;
import com.jarvis.domain.pessoa.Indagador;
import com.jarvis.domain.pessoa.Pessoa;
import com.jarvis.domain.pessoa.PessoaRepository;
import com.jarvis.domain.pessoa.PessoaService;
import com.jarvis.domain.privacidade.PoliticaDePrivacidade;
import com.jarvis.domain.provedor.SeletorDeProvedor;
import com.jarvis.domain.voice.AtenuadorDeVolume;
import com.jarvis.domain.voice.AudioPlayer;
import com.jarvis.domain.voice.LeitorDeAudio;
import com.jarvis.domain.voice.MicrophoneRecorder;
import com.jarvis.domain.voice.SpeechToText;
import com.jarvis.infrastructure.ambiente.JavaSoundCapturaContinua;
import com.jarvis.infrastructure.ambiente.LeitorDeWav;
import com.jarvis.infrastructure.ambiente.TranscritorDeTrechoWav;
import com.jarvis.infrastructure.arquivos.LeitorDeDocumentos;
import com.jarvis.infrastructure.arquivos.LeitorDeImagem;
import com.jarvis.infrastructure.arquivos.ServicoDeArquivos;
import com.jarvis.infrastructure.backup.AgendadorDeBackup;
import com.jarvis.infrastructure.backup.ServicoDeBackup;
import com.jarvis.infrastructure.conhecimento.AtualizadorDeFontesPublicas;
import com.jarvis.infrastructure.conhecimento.EmbedderDesligado;
import com.jarvis.infrastructure.conhecimento.IndexadorDaPasta;
import com.jarvis.infrastructure.conhecimento.OllamaEmbedder;
import com.jarvis.infrastructure.conhecimento.PastaDeConhecimento;
import com.jarvis.infrastructure.documento.ServicoDeDocumentos;
import com.jarvis.infrastructure.general.FabricaDeGeneraisLangChain;
import com.jarvis.infrastructure.general.LeitorDePrompts;
import com.jarvis.infrastructure.github.KohsukeGitHubGateway;
import com.jarvis.infrastructure.lembrete.AgendadorDeLembretes;
import com.jarvis.infrastructure.lembrete.NotificadorDaInterface;
import com.jarvis.infrastructure.mcp.PonteMcp;
import com.jarvis.infrastructure.persistence.json.JsonCiclosRepository;
import com.jarvis.infrastructure.persistence.json.JsonConhecimentoRepository;
import com.jarvis.infrastructure.persistence.json.JsonDemandaRepository;
import com.jarvis.infrastructure.persistence.json.JsonDiarioRepository;
import com.jarvis.infrastructure.persistence.json.JsonFinancaRepository;
import com.jarvis.infrastructure.persistence.json.JsonHabitosRepository;
import com.jarvis.infrastructure.persistence.json.JsonImpedimentoRepository;
import com.jarvis.infrastructure.persistence.json.JsonLembreteRepository;
import com.jarvis.infrastructure.persistence.json.JsonMemoriaRepository;
import com.jarvis.infrastructure.persistence.json.JsonPerfilDeVozRepository;
import com.jarvis.infrastructure.persistence.json.JsonPessoaRepository;
import com.jarvis.infrastructure.persistence.json.JsonVozesConhecidasRepository;
import com.jarvis.infrastructure.persistence.memory.AgendaExemplo;
import com.jarvis.infrastructure.persistence.memory.InMemoryAgendaRepository;
import com.jarvis.infrastructure.provedor.PoliticaDoCerebro;
import com.jarvis.infrastructure.rotina.AgendadorDeRotinas;
import com.jarvis.infrastructure.sandbox.ExecutorDeProcesso;
import com.jarvis.infrastructure.sandbox.ServicoDeSandbox;
import com.jarvis.infrastructure.seguranca.ProtecaoDeDiretorios;
import com.jarvis.infrastructure.tool.TenenteAgendaTools;
import com.jarvis.infrastructure.tool.TenenteAmbienteTools;
import com.jarvis.infrastructure.tool.TenenteAnaliseTools;
import com.jarvis.infrastructure.tool.TenenteArquivosTools;
import com.jarvis.infrastructure.tool.TenenteConhecimentoTools;
import com.jarvis.infrastructure.tool.TenenteContasTools;
import com.jarvis.infrastructure.tool.TenenteDemandasTools;
import com.jarvis.infrastructure.tool.TenenteDocumentosTools;
import com.jarvis.infrastructure.tool.TenenteFinancasTools;
import com.jarvis.infrastructure.tool.TenenteGitHubTools;
import com.jarvis.infrastructure.tool.TenenteLembretesTools;
import com.jarvis.infrastructure.tool.TenenteMemoriaTools;
import com.jarvis.infrastructure.tool.TenentePessoasTools;
import com.jarvis.infrastructure.tool.TenenteSandboxTools;
import com.jarvis.infrastructure.tool.TenenteTextoTools;
import com.jarvis.infrastructure.tool.TenenteWebTools;
import com.jarvis.infrastructure.tool.ToolSupport;
import com.jarvis.infrastructure.voice.audio.AtenuadorDeVolumeWindows;
import com.jarvis.infrastructure.voice.audio.AtenuadorNulo;
import com.jarvis.infrastructure.voice.audio.JavaSoundAudioPlayer;
import com.jarvis.infrastructure.voice.audio.JavaSoundMicrophoneRecorder;
import com.jarvis.infrastructure.web.ServicoDeWeb;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.ollama.OllamaChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.net.URI;
import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Liga o domínio (classes Java puras) às implementações da infraestrutura.
 * Cérebro, ouvido e voz (as "lâmpadas") ficam em {@link ProvedoresConfiguration}. O General
 * Jarvis é montado por {@link FabricaDeGeneraisLangChain}, com o modelo de lá, o {@link ChatMemory}
 * daqui e os beans com {@code @Tool} do grupo que a mensagem exige.
 */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(JarvisProperties.class)
public class JarvisConfiguration {

    // --- General: roteamento, prompt e ferramentas por grupo -----------------------------

    /** Escolhe os Tenentes de cada mensagem sem usar o modelo; conhece os nomes das pessoas cadastradas. */
    @Bean
    RoteadorDeIntencao roteadorDeIntencao(PessoaService pessoas, PonteMcp ponte) {
        return new RoteadorDeIntencao(() -> pessoas.listar().stream()
                .filter(p -> !PessoaService.ID_PROTAGONISTA.equals(p.id()))
                .map(Pessoa::nome)
                .toList(), ponte::palavrasGatilho);
    }

    /** Monta as instruções de cada mensagem dentro de ~1,7 caractere por token da janela do modelo. */
    @Bean
    MontadorDePrompt montadorDePrompt(JarvisProperties propriedades, Clock clock) {
        int orcamento = (int) (propriedades.cerebro().ollama().contexto() * 1.7);
        // qwen3 "pensa" antes de responder (lento demais para conversa por voz): o interruptor /no_think desliga isso
        boolean semPensar = propriedades.cerebro().ollama().modelo().toLowerCase(Locale.ROOT).startsWith("qwen3");
        return new MontadorDePrompt(semPensar
                ? nome -> "base".equals(nome) ? LeitorDePrompts.ler(nome).strip() + "\n\n/no_think" : LeitorDePrompts.ler(nome)
                : LeitorDePrompts::ler, clock, orcamento);
    }

    /**
     * O teste de inteligência: cada pergunta vai ao modelo aceso, sozinha e sem memória, com as instruções do Jarvis.
     * Perguntas de texto e de conta recebem as ferramentas exatas (como no uso real); nenhuma outra ferramenta entra,
     * para o teste nunca mexer na agenda, na memória ou nos arquivos.
     */
    @Bean
    Avaliador avaliador(ChatModel modelo, MontadorDePrompt montador, JarvisProperties propriedades, Clock clock,
                        TenenteTextoTools texto, TenenteContasTools contas) {
        Map<Grupo, Object> seguras = new EnumMap<>(Grupo.class);
        seguras.put(Grupo.TEXTO, texto);
        seguras.put(Grupo.CONTAS, contas);
        Respondedor respondedor = (instrucoes, pergunta) -> {
            Set<Grupo> grupos = EnumSet.noneOf(Grupo.class);
            grupos.addAll(new RoteadorDeIntencao(List::of).rotear(pergunta));
            grupos.retainAll(seguras.keySet());
            if (grupos.isEmpty()) {
                return modelo.chat(SystemMessage.from(instrucoes), UserMessage.from(pergunta)).aiMessage().text();
            }
            FabricaDeGenerais soParaEsta = new FabricaDeGeneraisLangChain(modelo, MessageWindowChatMemory.withMaxMessages(10), seguras, null);
            return soParaEsta.para(grupos).conversar(pergunta, montador.montar(grupos, new MontadorDePrompt.Contexto(null, null, null, null, null)));
        };
        JarvisProperties.Cerebro c = propriedades.cerebro();
        return new Avaliador(respondedor,
                () -> montador.montar(Set.of(), new MontadorDePrompt.Contexto(null, null, null, null, null)),
                () -> c.ativo() + ("ollama".equals(c.ativo()) ? ":" + c.ollama().modelo() : "claude".equals(c.ativo()) ? ":" + c.claude().modelo() : "groq".equals(c.ativo()) ? ":" + c.groq().modelo() : ""),
                new HistoricoDeAvaliacoes(Path.of(propriedades.avaliacao().arquivo())), clock);
    }

    @Bean
    FabricaDeGenerais fabricaDeGenerais(ChatModel modelo, ChatMemory memoria,
                                        TenenteAgendaTools agenda, TenenteDemandasTools demandas,
                                        TenenteGitHubTools github, TenenteMemoriaTools memoriaTools,
                                        TenenteConhecimentoTools conhecimento, TenentePessoasTools pessoas,
                                        TenenteAmbienteTools ambiente, TenenteLembretesTools lembretes,
                                        TenenteArquivosTools arquivos, TenenteFinancasTools financas, TenenteDocumentosTools documentos, TenenteAnaliseTools analise, TenenteWebTools web,
                                        TenenteSandboxTools sandbox, TenenteTextoTools texto, TenenteContasTools contas, PonteMcp ponte) {
        return new FabricaDeGeneraisLangChain(modelo, memoria,
                ferramentasDosTenentes(agenda, demandas, github, memoriaTools, conhecimento, pessoas, ambiente, lembretes, arquivos, financas, documentos, analise, web, sandbox, texto, contas),
                ponte::provedor);
    }

    /**
     * O "pensa com calma": o mesmo Jarvis (memória e ferramentas) com o modelo profundo do Ollama e um tempo maior.
     * Fora do Ollama não existe (a frase só liga o raciocínio no modelo de sempre).
     */
    @Bean
    FabricaProfunda fabricaProfunda(JarvisProperties propriedades, ChatMemory memoria,
                                    TenenteAgendaTools agenda, TenenteDemandasTools demandas,
                                    TenenteGitHubTools github, TenenteMemoriaTools memoriaTools,
                                    TenenteConhecimentoTools conhecimento, TenentePessoasTools pessoas,
                                    TenenteAmbienteTools ambiente, TenenteLembretesTools lembretes,
                                    TenenteArquivosTools arquivos, TenenteFinancasTools financas, TenenteDocumentosTools documentos, TenenteAnaliseTools analise, TenenteWebTools web,
                                    TenenteSandboxTools sandbox, TenenteTextoTools texto, TenenteContasTools contas, PonteMcp ponte) {
        JarvisProperties.Cerebro c = propriedades.cerebro();
        String modelo = c.ollama().modeloProfundo();
        if (!"ollama".equals(c.ativo()) || modelo == null || modelo.isBlank()) {
            return new FabricaProfunda(null, "");
        }
        ChatModel profundo = OllamaChatModel.builder()
                .baseUrl(c.ollama().baseUrl())
                .modelName(modelo)
                .temperature(c.ollama().temperatura())
                .numCtx(c.ollama().contexto())
                .timeout(Duration.ofSeconds(c.ollama().timeoutLongoSegundos()))
                .build();
        return new FabricaProfunda(new FabricaDeGeneraisLangChain(profundo, memoria,
                ferramentasDosTenentes(agenda, demandas, github, memoriaTools, conhecimento, pessoas, ambiente, lembretes, arquivos, financas, documentos, analise, web, sandbox, texto, contas),
                ponte::provedor), modelo);
    }

    /**
     * O coordenador dos agentes (Pesquisa, Casa e Agenda, Memória e Pessoas). Cada agente tem a sua própria fábrica
     * com uma memória curta só dele, para vários poderem trabalhar ao mesmo tempo sem embaralhar a conversa.
     */
    @Bean
    Coordenador coordenador(ChatModel modelo, FabricaDeGenerais fabricaPrincipal,
                            TenenteAgendaTools agenda, TenenteDemandasTools demandas,
                            TenenteGitHubTools github, TenenteMemoriaTools memoriaTools,
                            TenenteConhecimentoTools conhecimento, TenentePessoasTools pessoas,
                            TenenteAmbienteTools ambiente, TenenteLembretesTools lembretes,
                            TenenteArquivosTools arquivos, TenenteFinancasTools financas, TenenteDocumentosTools documentos, TenenteAnaliseTools analise, TenenteWebTools web, TenenteSandboxTools sandbox, TenenteTextoTools texto, TenenteContasTools contas,
                            PonteMcp ponte, @Qualifier("jarvisExecutor") ExecutorService executor) {
        Map<Grupo, Object> ferramentas =
                ferramentasDosTenentes(agenda, demandas, github, memoriaTools, conhecimento, pessoas, ambiente, lembretes, arquivos, financas, documentos, analise, web, sandbox, texto, contas);
        Map<Agente, FabricaDeGenerais> fabricas = new EnumMap<>(Agente.class);
        for (Agente agente : Agente.values()) {
            fabricas.put(agente, new FabricaDeGeneraisLangChain(modelo, MessageWindowChatMemory.withMaxMessages(8), ferramentas, ponte::provedor));
        }
        return new Coordenador(fabricas::get, fabricaPrincipal, executor);
    }

    private static Map<Grupo, Object> ferramentasDosTenentes(TenenteAgendaTools agenda, TenenteDemandasTools demandas,
                                                             TenenteGitHubTools github, TenenteMemoriaTools memoriaTools,
                                                             TenenteConhecimentoTools conhecimento, TenentePessoasTools pessoas,
                                                             TenenteAmbienteTools ambiente, TenenteLembretesTools lembretes,
                                                             TenenteArquivosTools arquivos, TenenteFinancasTools financas,
                                                             TenenteDocumentosTools documentos, TenenteAnaliseTools analise, TenenteWebTools web,
                                                             TenenteSandboxTools sandbox, TenenteTextoTools texto, TenenteContasTools contas) {
        Map<Grupo, Object> ferramentas = new EnumMap<>(Grupo.class);
        ferramentas.put(Grupo.AGENDA, agenda);
        ferramentas.put(Grupo.DEMANDAS, demandas);
        ferramentas.put(Grupo.GITHUB, github);
        ferramentas.put(Grupo.MEMORIA, memoriaTools);
        ferramentas.put(Grupo.CONHECIMENTO, conhecimento);
        ferramentas.put(Grupo.PESSOAS, pessoas);
        ferramentas.put(Grupo.AMBIENTE, ambiente);
        ferramentas.put(Grupo.LEMBRETES, lembretes);
        ferramentas.put(Grupo.ARQUIVOS, arquivos);
        ferramentas.put(Grupo.FINANCAS, financas);
        ferramentas.put(Grupo.DOCUMENTOS, documentos);
        ferramentas.put(Grupo.ANALISE, analise);
        ferramentas.put(Grupo.WEB, web);
        ferramentas.put(Grupo.SANDBOX, sandbox);
        ferramentas.put(Grupo.TEXTO, texto);
        ferramentas.put(Grupo.CONTAS, contas);
        return ferramentas;
    }

    // --- Lembretes, hábitos, arquivos, finanças e pontes MCP -----------------------------------

    @Bean
    ServicoDeWeb servicoDeWeb(ObjectMapper mapper, JarvisProperties propriedades) {
        return new ServicoDeWeb(ServicoDeWeb.baixadorPadrao(), mapper,
                propriedades.web().googleApiKey(), propriedades.web().googleCseId(), propriedades.web().ativa());
    }

    @Bean
    AtualizadorDeFontesPublicas atualizadorDeFontesPublicas(
            ConhecimentoService conhecimento, JarvisProperties propriedades,
            @Qualifier("jarvisExecutor") ExecutorService executor) {
        JarvisProperties.FontesPublicas f = propriedades.fontesPublicas();
        var feeds = AtualizadorDeFontesPublicas.deTextos(f.feeds());
        if (feeds.isEmpty()) {
            feeds = AtualizadorDeFontesPublicas.padrao();
        }
        // modo privado: nada de ir buscar coisa na internet por conta própria
        boolean ativo = f.ativo() && !propriedades.privacidade().somenteLocal() && propriedades.web().ativa();
        return new AtualizadorDeFontesPublicas(conhecimento,
                ServicoDeWeb.baixadorPadrao(), feeds, ativo, executor);
    }

    @Bean
    ApplicationRunner fontesPublicasAoAbrir(AtualizadorDeFontesPublicas atualizador) {
        return argumentos -> atualizador.aoAbrir();
    }

    @Bean
    LembreteRepository lembreteRepository(ObjectMapper mapper, JarvisProperties propriedades) {
        return new JsonLembreteRepository(mapper, Path.of(propriedades.lembretes().arquivo()));
    }

    @Bean
    LembreteService lembreteService(LembreteRepository repositorio, Clock clock) {
        return new LembreteService(repositorio, clock);
    }

    @Bean
    NotificadorDaInterface notificadorDaInterface() {
        return new NotificadorDaInterface();
    }

    /** As palavras das pesquisas na web (só neste computador), para o resumo trazer notícia do assunto que você mais pesquisa. */
    @Bean
    TemasDePesquisa temasDePesquisa(Clock clock) {
        return new TemasDePesquisa(Path.of("data/privado/temas-de-pesquisa.json"), clock);
    }

    /** O resumo do dia: agenda, lembretes de hoje, gastos dos últimos 7 dias e uma manchete do seu assunto. */
    @Bean
    ResumoDoDia resumoDoDia(AgendaService agenda, LembreteService lembretes, FinancaService financas, TemasDePesquisa temas,
                            ServicoDeWeb web, JarvisProperties propriedades, Clock clock) {
        JarvisProperties.Resumo r = propriedades.resumo();
        LocalTime horario;
        try {
            horario = LocalTime.parse(r.horario().strip().length() == 4 ? "0" + r.horario().strip() : r.horario().strip());
        } catch (RuntimeException e) {
            horario = LocalTime.of(7, 30);
        }
        String temaFixo = r.temaDaNoticia() == null ? "" : r.temaDaNoticia().strip();
        return new ResumoDoDia(agenda::listarDoDia, lembretes::listar, financas::lancamentosDo,
                () -> temaFixo.isEmpty() ? temas.maisPesquisado() : Optional.of(temaFixo),
                tema -> manchete(web, tema), clock, horario, r.ativo(), Path.of(r.arquivo()));
    }

    /** A primeira manchete de uma busca por notícias do tema: "título (site)". */
    private static Optional<String> manchete(ServicoDeWeb web, String tema) {
        try {
            return web.buscar("notícias " + tema).resultados().stream().findFirst().map(res -> {
                String site = "";
                try {
                    String host = URI.create(res.link()).getHost();
                    site = host == null ? "" : " (" + host.replaceFirst("^www\\.", "") + ")";
                } catch (RuntimeException e) {
                    // endereço estranho: sem o nome do site
                }
                return res.titulo().strip() + site;
            });
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    @Bean
    AgendadorDeRotinas agendadorDeRotinas(ResumoDoDia resumo, Avaliador avaliador, NotificadorDaInterface notificador,
                                          @Qualifier("jarvisExecutor") ExecutorService executor, ObjectProvider<JarvisApplicationService> servico,
                                          JarvisProperties propriedades, Clock clock) {
        JarvisProperties.Avaliacao a = propriedades.avaliacao();
        return new AgendadorDeRotinas(resumo, avaliador, notificador, executor,
                () -> {
                    JarvisApplicationService s = servico.getIfAvailable();
                    return s == null ? Instant.now(clock) : s.ultimaAtividade();
                },
                // só com o Ollama: o teste manda ~50 perguntas, e numa API paga isso custaria dinheiro toda semana
                () -> a.semanal() && "ollama".equals(propriedades.cerebro().ativo()),
                Duration.ofDays(Math.max(1, a.diasEntreRodadas())), clock);
    }

    @Bean
    AvisadorDeLembretes avisadorDeLembretes(LembreteService lembretes, NotificadorDaInterface notificador) {
        return new AvisadorDeLembretes(lembretes, notificador);
    }

    @Bean
    AgendadorDeLembretes agendadorDeLembretes(AvisadorDeLembretes avisador) {
        return new AgendadorDeLembretes(avisador);
    }

    @Bean
    HabitosDeUso habitosDeUso(ObjectMapper mapper, JarvisProperties propriedades, Clock clock) {
        return new HabitosDeUso(new JsonHabitosRepository(mapper, Path.of(propriedades.habitos().arquivo())), clock);
    }

    @Bean
    FinancaService financaService(ObjectMapper mapper, JarvisProperties propriedades, Clock clock) {
        return new FinancaService(new JsonFinancaRepository(mapper, Path.of(propriedades.financas().arquivo())), clock);
    }

    @Bean
    ServicoDeDocumentos servicoDeDocumentos(JarvisProperties propriedades, Clock clock) {
        String pasta = propriedades.documentos().pasta();
        return new ServicoDeDocumentos(pasta.isBlank() ? Path.of(System.getProperty("user.home"), "Downloads") : Path.of(pasta), clock);
    }

    @Bean
    RascunhoDoDocumento rascunhoDoDocumento(Clock clock) {
        return new RascunhoDoDocumento(clock);
    }

    @Bean
    Proposta.Parte emissorDosDocumentos(JarvisProperties propriedades) {
        JarvisProperties.Documentos.Emissor e = propriedades.documentos().emissor();
        return new Proposta.Parte(e.nome(), e.documento(), e.contato(), e.endereco());
    }

    @Bean
    ServicoDeSandbox servicoDeSandbox(JarvisProperties propriedades) {
        JarvisProperties.Sandbox s = propriedades.sandbox();
        return new ServicoDeSandbox(Path.of(s.pasta()), s.imagem(), s.segundos(), s.memoria(), s.rede(), s.ativa(),
                ExecutorDeProcesso.padrao(ServicoDeSandbox.MAXIMO_DE_SAIDA * 2));
    }

    @Bean
    ServicoDeArquivos servicoDeArquivos(JarvisProperties propriedades, Clock clock, LeitorDeDocumentos leitorDeDocumentos) {
        ServicoDeArquivos arquivos = new ServicoDeArquivos(Path.of(propriedades.arquivos().pasta()), clock.getZone());
        arquivos.usarLeitorDeDocumentos(leitorDeDocumentos);
        return arquivos;
    }

    /** PDF (Java puro), Word e imagens; prints e PDF escaneado vão ao modelo de visão do Ollama (no próprio computador). */
    @Bean
    LeitorDeDocumentos leitorDeDocumentos(HttpClient http, ObjectMapper mapper, JarvisProperties propriedades) {
        JarvisProperties.Cerebro.Ollama o = propriedades.cerebro().ollama();
        if (propriedades.privacidade().somenteLocal()) {
            SomenteLocal.exigir(o.baseUrl(), "o Ollama (OLLAMA_BASE_URL)");
        }
        LeitorDeImagem visao = o.modeloVisao() == null || o.modeloVisao().isBlank() ? null
                : new LeitorDeImagem(http, mapper, o.baseUrl(), o.modeloVisao(), Duration.ofSeconds(o.timeoutLongoSegundos()));
        return new LeitorDeDocumentos(visao);
    }

    @Bean(destroyMethod = "close")
    PonteMcp ponteMcp(JarvisProperties propriedades) {
        return new PonteMcp(propriedades.mcp().servidoresOuVazio().stream()
                .map(s -> new PonteMcp.Servidor(s.nome(), s.comando(), s.url(), s.palavras(), s.ativo()))
                .toList());
    }

    /**
     * Abaixa o volume dos outros programas enquanto o Jarvis ouve e responde. Só no Windows e se
     * ligado; o processo auxiliar só sobe no primeiro uso. O Spring fecha (e restaura o volume) ao encerrar.
     */
    @Bean
    AtenuadorDeVolume atenuadorDeVolume(JarvisProperties propriedades) {
        JarvisProperties.Audio.Atenuacao a = propriedades.audio().atenuacao();
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        if (!a.ativo() || !windows) {
            return new AtenuadorNulo();
        }
        return new AtenuadorDeVolumeWindows(AtenuadorDeVolumeWindows.comandoPadrao(a.script()), a.nivel(), a.limiteSegundos());
    }

    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }

    /** Memória histórica da conversa: janela das últimas N mensagens. */
    @Bean
    ChatMemory chatMemory(JarvisProperties propriedades) {
        return MessageWindowChatMemory.withMaxMessages(propriedades.memory().maxMessages());
    }

    // --- Segurança dos dados pessoais -----------------------------------------------------

    /** Tranca a pasta de dados pessoais antes de qualquer outra coisa rodar. */
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    ApplicationRunner protegerDadosPessoais(JarvisProperties propriedades) {
        return argumentos -> {
            if (propriedades.seguranca().ativo()) {
                ProtecaoDeDiretorios.doSistema(Path.of(propriedades.seguranca().raiz()), Path.of(".gitignore")).proteger();
            }
        };
    }

    // --- Impedimentos ---------------------------------------------------------------------

    @Bean
    RegistroDeAprendizado registroDeAprendizado(JarvisProperties propriedades, Clock clock) {
        return new RegistroDeAprendizado(Path.of(propriedades.aprendizado().arquivo()), clock);
    }

    @Bean
    RegistroDeImpedimentos registroDeImpedimentos(ObjectMapper mapper, JarvisProperties propriedades, Clock clock,
                                                  RegistroDeAprendizado aprendizado) {
        RegistroDeImpedimentos registro = new RegistroDeImpedimentos(
                new JsonImpedimentoRepository(mapper, Path.of(propriedades.impedimentos().arquivo())), clock);
        registro.usarAprendizado(aprendizado);
        ToolSupport.registrarImpedimentosEm(registro); // recusas e falhas das ferramentas também são anotadas
        return registro;
    }

    // --- Diário e backup ----------------------------------------------------------------

    @Bean
    DiarioRepository diarioRepository(ObjectMapper mapper, JarvisProperties propriedades) {
        return new JsonDiarioRepository(mapper, Path.of(propriedades.diario().arquivo()));
    }

    @Bean
    DiarioDeConversas diarioDeConversas(DiarioRepository repositorio, Clock clock, PessoaService pessoas) {
        return new DiarioDeConversas(repositorio, clock, () -> pessoas.listar().stream()
                .filter(p -> !PessoaService.ID_PROTAGONISTA.equals(p.id()))
                .map(Pessoa::nome)
                .toList());
    }

    @Bean
    ServicoDeBackup servicoDeBackup(JarvisProperties propriedades, Clock clock) {
        JarvisProperties.Backup b = propriedades.backup();
        Path destino = Path.of(b.destino());
        if (ServicoDeBackup.pareceNuvem(destino)) {
            org.slf4j.LoggerFactory.getLogger(JarvisConfiguration.class).warn(
                    "A pasta de backups {} parece sincronizada com a nuvem e o backup não é criptografado: seus dados pessoais iriam para lá em texto aberto.", destino);
        }
        return new ServicoDeBackup(Path.of(b.origem()), destino, b.manter(), clock,
                () -> ProtecaoDeDiretorios.doSistema(destino, Path.of(".gitignore")).proteger());
    }

    @Bean
    AgendadorDeBackup agendadorDeBackup(ServicoDeBackup servico, JarvisProperties propriedades,
                                        @Qualifier("jarvisExecutor") ExecutorService executor) {
        JarvisProperties.Backup b = propriedades.backup();
        return new AgendadorDeBackup(servico, b.ativo() && b.aoFechar(), Duration.ofHours(b.idadeMaximaHoras()), executor, b.ativo());
    }

    /** Ao abrir, faz um backup em segundo plano se o último estiver velho e houver mudanças. */
    @Bean
    ApplicationRunner backupAoAbrir(AgendadorDeBackup agendador) {
        return argumentos -> agendador.aoAbrir();
    }

    // --- Demandas -----------------------------------------------------------------------

    @Bean
    DemandaRepository demandaRepository(ObjectMapper mapper, JarvisProperties propriedades) {
        return new JsonDemandaRepository(mapper, Path.of(propriedades.demandas().path()));
    }

    @Bean
    DemandaService demandaService(DemandaRepository repositorio) {
        return new DemandaService(repositorio);
    }

    // --- Agenda -------------------------------------------------------------------------

    @Bean
    AgendaRepository agendaRepository(Clock clock) {
        return new InMemoryAgendaRepository(AgendaExemplo.criar(clock));
    }

    @Bean
    AgendaService agendaService(AgendaRepository repositorio, Clock clock) {
        return new AgendaService(repositorio, clock);
    }

    // --- Memória do usuário e conhecimento (RAG) ------------------------------------------

    @Bean
    MemoriaRepository memoriaRepository(ObjectMapper mapper, JarvisProperties propriedades) {
        return new JsonMemoriaRepository(mapper, Path.of(propriedades.usuario().arquivo()));
    }

    @Bean
    MemoriaService memoriaService(MemoriaRepository repositorio, Clock clock, RegistroDeAprendizado aprendizado) {
        MemoriaService servico = new MemoriaService(repositorio, clock);
        servico.usarAprendizado(aprendizado);
        return servico;
    }

    @Bean
    ConhecimentoRepository conhecimentoRepository(ObjectMapper mapper, JarvisProperties propriedades) {
        return new JsonConhecimentoRepository(mapper, Path.of(propriedades.conhecimento().indice()));
    }

    /** Embeddings locais do Ollama; sem eles a busca segue funcionando só com o vetor lexical. */
    @Bean
    Embedder embedder(HttpClient http, ObjectMapper mapper, JarvisProperties propriedades) {
        JarvisProperties.Conhecimento conhecimento = propriedades.conhecimento();
        if (!conhecimento.embedding().ativo()) {
            return new EmbedderDesligado();
        }
        if (propriedades.privacidade().somenteLocal()) {
            SomenteLocal.exigir(propriedades.cerebro().ollama().baseUrl(), "o Ollama (OLLAMA_BASE_URL)");
        }
        return new OllamaEmbedder(http, mapper, propriedades.cerebro().ollama().baseUrl(), conhecimento.embedding().modelo());
    }

    @Bean
    ConhecimentoService conhecimentoService(ConhecimentoRepository repositorio, Embedder embedder,
                                            JarvisProperties propriedades, RegistroDeAprendizado aprendizado) {
        JarvisProperties.Conhecimento c = propriedades.conhecimento();
        ConhecimentoService servico = new ConhecimentoService(repositorio, embedder, c.trechoCaracteres(), c.sobreposicao());
        servico.usarAprendizado(aprendizado);
        return servico;
    }

    @Bean
    LimitesDoPrompt limitesDoPrompt(JarvisProperties propriedades) {
        return new LimitesDoPrompt(propriedades.usuario().limiteDoPrompt(),
                propriedades.conhecimento().trechosNoPrompt(), propriedades.conhecimento().limiteDoContexto());
    }

    @Bean
    PastaDeConhecimento pastaDeConhecimento(JarvisProperties propriedades) {
        return new PastaDeConhecimento(Path.of(propriedades.conhecimento().pasta()));
    }

    /** Lê a pasta de documentos em segundo plano ao abrir o Jarvis. */
    @Bean
    ApplicationRunner indexarPastaDeConhecimento(ConhecimentoService conhecimento, PastaDeConhecimento pasta,
                                                 @Qualifier("jarvisExecutor") ExecutorService executor) {
        IndexadorDaPasta indexador = new IndexadorDaPasta(conhecimento, pasta.caminho(), executor);
        return argumentos -> indexador.iniciar();
    }

    // --- Pessoas ao redor (personas e arquétipos) ------------------------------------------

    @Bean
    PessoaRepository pessoaRepository(ObjectMapper mapper, JarvisProperties propriedades) {
        return new JsonPessoaRepository(mapper, Path.of(propriedades.pessoas().arquivo()));
    }

    @Bean
    PessoaService pessoaService(PessoaRepository repositorio, Clock clock, JarvisProperties propriedades,
                                RegistroDeAprendizado aprendizado) {
        PessoaService servico = new PessoaService(repositorio, clock, propriedades.usuario().nome(),
                propriedades.pessoas().bloquearDadosSensiveis());
        servico.usarAprendizado(aprendizado);
        return servico;
    }

    @Bean
    Indagador indagador(Clock clock, JarvisProperties propriedades) {
        return new Indagador(clock, Duration.ofHours(propriedades.pessoas().horasEntrePerguntasIguais()));
    }

    @Bean
    PoliticaDePrivacidade politicaDePrivacidade(SeletorDeProvedor<ChatModel> seletorCerebro, JarvisProperties propriedades) {
        return new PoliticaDoCerebro(seletorCerebro, propriedades.pessoas().enviarParaNuvem());
    }

    @Bean
    LimitesDoContextoPessoal limitesDoContextoPessoal(JarvisProperties propriedades) {
        return new LimitesDoContextoPessoal(propriedades.pessoas().limiteDoPrompt(), propriedades.pessoas().perguntasPorVez());
    }

    // --- Escuta ambiente ------------------------------------------------------------------

    @Bean
    PerfilDeVozRepository perfilDeVozRepository(ObjectMapper mapper, JarvisProperties propriedades) {
        return new JsonPerfilDeVozRepository(mapper, Path.of(propriedades.ambiente().vozDoUsuario()));
    }

    @Bean
    PerfilDeVoz perfilDeVoz(PerfilDeVozRepository repositorio) {
        return repositorio.carregar().map(PerfilDeVoz::new).orElseGet(PerfilDeVoz::new);
    }

    @Bean
    CiclosRepository ciclosRepository(ObjectMapper mapper, JarvisProperties propriedades) {
        return new JsonCiclosRepository(mapper, Path.of(propriedades.ambiente().ciclos()));
    }

    @Bean
    CiclosDeRotina ciclosDeRotina(CiclosRepository repositorio, Clock clock) {
        return repositorio.carregar().map(estado -> new CiclosDeRotina(clock, estado)).orElseGet(() -> new CiclosDeRotina(clock));
    }

    @Bean
    LeitorDeAudio leitorDeAudio() {
        return new LeitorDeWav();
    }

    /** O ouvido para a escuta ambiente é o mesmo da conversa (e só vale se for local). */
    @Bean
    TranscritorDeTrecho transcritorDeTrecho(SpeechToText speechToText) {
        return new TranscritorDeTrechoWav(speechToText);
    }

    @Bean
    CapturaContinua capturaContinua(JarvisProperties propriedades, Clock clock, MicrophoneRecorder microfone, AudioPlayer reprodutor) {
        return new JavaSoundCapturaContinua(propriedades.audio().sampleRate(), clock,
                () -> microfone.gravando() || reprodutor.nivel() > 0.01);
    }

    /** Uma fila pequena e uma thread só: se o Whisper local atrasar, as falas mais antigas são descartadas. */
    @Bean(destroyMethod = "shutdownNow")
    ThreadPoolExecutor ambienteExecutor() {
        return new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(8), tarefa -> {
            Thread thread = new Thread(tarefa, "jarvis-ambiente-worker");
            thread.setDaemon(true);
            return thread;
        }, new ThreadPoolExecutor.DiscardOldestPolicy());
    }

    @Bean(destroyMethod = "desligar")
    EscutaAmbienteService escutaAmbienteService(CapturaContinua captura, TranscritorDeTrecho transcritor,
                                                LeitorDeAudio leitor, PerfilDeVoz perfil,
                                                PerfilDeVozRepository perfilRepository, CiclosDeRotina ciclos,
                                                CiclosRepository ciclosRepository, PessoaService pessoas,
                                                SeletorDeProvedor<SpeechToText> seletorOuvido,
                                                @Qualifier("ambienteExecutor") ThreadPoolExecutor executor,
                                                Clock clock, JarvisProperties propriedades, DiarioDeConversas diario,
                                                @Qualifier("agendadorDeVoz") ScheduledExecutorService agendador, ObjectMapper mapper) {
        EscutaAmbienteService escuta = new EscutaAmbienteService(captura, transcritor, leitor, perfil, perfilRepository, ciclos,
                ciclosRepository, pessoas, () -> seletorOuvido.ativo().gratuitoLocal(),
                propriedades.ambiente().permitida(), propriedades.pessoas().bloquearDadosSensiveis(), executor, clock, diario);
        escuta.usarVozesConhecidas(new VozesConhecidas(
                new JsonVozesConhecidasRepository(mapper, Path.of(propriedades.ambiente().vozesConhecidas()))));
        escuta.usarComandoPorVoz(new ComandoPorVoz(agendador, clock, Duration.ofSeconds(propriedades.ambiente().silencioSegundos())));
        return escuta;
    }

    /** Relógio dos prazos do chamado por voz ("Jarvis, ..." + silêncio). */
    @Bean(name = "agendadorDeVoz", destroyMethod = "shutdownNow")
    ScheduledExecutorService agendadorDeVoz() {
        return Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "jarvis-prazo-de-voz");
            t.setDaemon(true);
            return t;
        });
    }

    /** Liga a escuta ambiente ao abrir, se o usuário pediu (jarvis.ambiente.iniciar-ligada). Em segundo plano; falha só vira aviso. */
    @Bean
    ApplicationRunner iniciarEscutaAmbiente(EscutaAmbienteService escuta, JarvisProperties propriedades,
                                            @Qualifier("jarvisExecutor") ExecutorService executor) {
        return argumentos -> {
            if (propriedades.ambiente().permitida() && propriedades.ambiente().iniciarLigada()) {
                executor.execute(() -> {
                    try {
                        escuta.ligar();
                    } catch (RuntimeException e) {
                        org.slf4j.LoggerFactory.getLogger(JarvisConfiguration.class)
                                .warn("Não consegui ligar a escuta ambiente ao abrir: {}", e.getMessage());
                    }
                });
            }
        };
    }

    // --- GitHub -------------------------------------------------------------------------

    @Bean
    GitHubGateway gitHubGateway(JarvisProperties propriedades) {
        return new KohsukeGitHubGateway(propriedades.github().token());
    }

    // --- Voz ----------------------------------------------------------------------------

    @Bean
    HttpClient httpClient() {
        return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    @Bean
    MicrophoneRecorder microphoneRecorder(JarvisProperties propriedades) {
        return new JavaSoundMicrophoneRecorder(
                propriedades.audio().sampleRate(), propriedades.audio().maxRecordingSeconds())
                .comSilencioParaEnviar(propriedades.ambiente().silencioSegundos() * 1000);
    }

    @Bean
    AudioPlayer audioPlayer() {
        return new JavaSoundAudioPlayer();
    }

    // --- Execução em segundo plano ------------------------------------------------------

    /** Threads daemon: não impedem o encerramento do processo ao fechar a janela. */
    @Bean(destroyMethod = "shutdownNow")
    ExecutorService jarvisExecutor() {
        AtomicInteger contador = new AtomicInteger();
        return Executors.newCachedThreadPool(tarefa -> {
            Thread thread = new Thread(tarefa, "jarvis-worker-" + contador.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
    }
}
