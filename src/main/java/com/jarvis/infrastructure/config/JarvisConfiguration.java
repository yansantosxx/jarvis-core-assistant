package com.jarvis.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.application.service.LimitesDoPrompt;
import com.jarvis.domain.agenda.AgendaRepository;
import com.jarvis.domain.agenda.AgendaService;
import com.jarvis.domain.conhecimento.ConhecimentoRepository;
import com.jarvis.domain.conhecimento.ConhecimentoService;
import com.jarvis.domain.conhecimento.Embedder;
import com.jarvis.domain.demanda.DemandaRepository;
import com.jarvis.domain.demanda.DemandaService;
import com.jarvis.domain.github.GitHubGateway;
import com.jarvis.domain.memoria.MemoriaRepository;
import com.jarvis.domain.memoria.MemoriaService;
import com.jarvis.domain.voice.AudioPlayer;
import com.jarvis.domain.voice.MicrophoneRecorder;
import com.jarvis.infrastructure.conhecimento.EmbedderDesligado;
import com.jarvis.infrastructure.conhecimento.IndexadorDaPasta;
import com.jarvis.infrastructure.conhecimento.OllamaEmbedder;
import com.jarvis.infrastructure.conhecimento.PastaDeConhecimento;
import com.jarvis.infrastructure.github.KohsukeGitHubGateway;
import com.jarvis.infrastructure.persistence.json.JsonConhecimentoRepository;
import com.jarvis.infrastructure.persistence.json.JsonDemandaRepository;
import com.jarvis.infrastructure.persistence.json.JsonMemoriaRepository;
import com.jarvis.infrastructure.persistence.memory.AgendaExemplo;
import com.jarvis.infrastructure.persistence.memory.InMemoryAgendaRepository;
import com.jarvis.infrastructure.voice.audio.JavaSoundAudioPlayer;
import com.jarvis.infrastructure.voice.audio.JavaSoundMicrophoneRecorder;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Liga o domínio (classes Java puras) às implementações da infraestrutura.
 * Cérebro, ouvido e voz (as "lâmpadas") ficam em {@link ProvedoresConfiguration}. O General
 * Jarvis ({@code @AiService}) recebe automaticamente o modelo de lá, o {@link ChatMemory}
 * daqui e os beans com {@code @Tool}.
 */
@Configuration
@EnableConfigurationProperties(JarvisProperties.class)
public class JarvisConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }

    /** Memória histórica da conversa: janela das últimas N mensagens. */
    @Bean
    ChatMemory chatMemory(JarvisProperties propriedades) {
        return MessageWindowChatMemory.withMaxMessages(propriedades.memory().maxMessages());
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
    MemoriaService memoriaService(MemoriaRepository repositorio, Clock clock) {
        return new MemoriaService(repositorio, clock);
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
        return new OllamaEmbedder(http, mapper, propriedades.cerebro().ollama().baseUrl(), conhecimento.embedding().modelo());
    }

    @Bean
    ConhecimentoService conhecimentoService(ConhecimentoRepository repositorio, Embedder embedder,
                                            JarvisProperties propriedades) {
        JarvisProperties.Conhecimento c = propriedades.conhecimento();
        return new ConhecimentoService(repositorio, embedder, c.trechoCaracteres(), c.sobreposicao());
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
                propriedades.audio().sampleRate(), propriedades.audio().maxRecordingSeconds());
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
