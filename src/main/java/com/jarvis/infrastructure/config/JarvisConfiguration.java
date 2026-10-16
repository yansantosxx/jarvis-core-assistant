package com.jarvis.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.agenda.AgendaRepository;
import com.jarvis.domain.agenda.AgendaService;
import com.jarvis.domain.demanda.DemandaRepository;
import com.jarvis.domain.demanda.DemandaService;
import com.jarvis.domain.github.GitHubGateway;
import com.jarvis.domain.voice.AudioPlayer;
import com.jarvis.domain.voice.MicrophoneRecorder;
import com.jarvis.domain.voice.SpeechToText;
import com.jarvis.domain.voice.TextToSpeech;
import com.jarvis.infrastructure.github.KohsukeGitHubGateway;
import com.jarvis.infrastructure.persistence.json.JsonDemandaRepository;
import com.jarvis.infrastructure.persistence.memory.AgendaExemplo;
import com.jarvis.infrastructure.persistence.memory.InMemoryAgendaRepository;
import com.jarvis.infrastructure.voice.audio.JavaSoundAudioPlayer;
import com.jarvis.infrastructure.voice.audio.JavaSoundMicrophoneRecorder;
import com.jarvis.infrastructure.voice.elevenlabs.ElevenLabsTextToSpeech;
import com.jarvis.infrastructure.voice.whisper.WhisperSpeechToText;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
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
 * O modelo Claude é criado pelo starter do LangChain4j a partir de
 * {@code langchain4j.anthropic.chat-model.*}, e o General Jarvis ({@code @AiService})
 * recebe automaticamente o modelo, o {@link ChatMemory} daqui e os beans com {@code @Tool}.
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
    SpeechToText speechToText(HttpClient http, ObjectMapper mapper, JarvisProperties propriedades) {
        JarvisProperties.OpenAi openai = propriedades.openai();
        return new WhisperSpeechToText(http, mapper, openai.apiKey(), openai.baseUrl(),
                openai.whisper().model(), openai.whisper().language());
    }

    @Bean
    TextToSpeech textToSpeech(HttpClient http, ObjectMapper mapper, JarvisProperties propriedades) {
        JarvisProperties.ElevenLabs voz = propriedades.elevenlabs();
        return new ElevenLabsTextToSpeech(http, mapper, voz.apiKey(), voz.baseUrl(),
                voz.voiceId(), voz.modelId(), voz.outputFormat());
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
