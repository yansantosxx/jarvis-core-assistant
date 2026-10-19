package com.jarvis.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.provedor.Opcao;
import com.jarvis.domain.provedor.Peca;
import com.jarvis.domain.provedor.SeletorDeProvedor;
import com.jarvis.domain.voice.SpeechToText;
import com.jarvis.domain.voice.TextToSpeech;
import com.jarvis.infrastructure.provedor.ChatModelSelecionavel;
import com.jarvis.infrastructure.provedor.Sondas;
import com.jarvis.infrastructure.provedor.SpeechToTextSelecionavel;
import com.jarvis.infrastructure.provedor.TextToSpeechSelecionavel;
import com.jarvis.infrastructure.voice.elevenlabs.ElevenLabsTextToSpeech;
import com.jarvis.infrastructure.persistence.json.JsonPreferenciaDeVoz;
import com.jarvis.infrastructure.voice.piper.CatalogoDeVozesPiper;
import com.jarvis.infrastructure.voice.piper.PiperTextToSpeech;
import com.jarvis.infrastructure.voice.whisper.WhisperSpeechToText;
import dev.langchain4j.model.anthropic.AnthropicChatModel;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.ollama.OllamaChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/**
 * Monta os três interruptores (cérebro, ouvido, voz) com as lâmpadas de cada um.
 *
 * <p>Cada lâmpada é criada só quando acesa pela primeira vez, então nenhuma chave de API é
 * necessária para abrir o app. O que está aceso ao abrir vem de {@code jarvis.*.ativo}
 * (padrão: Ollama, whisper.cpp e Piper, tudo gratuito e local).
 *
 * <p>Há um único {@link ChatModel} no contexto ({@link ChatModelSelecionavel}); é ele que o
 * General recebe (via {@code FabricaDeGeneraisLangChain}), e ele consulta o interruptor a cada mensagem.
 */
@Configuration
public class ProvedoresConfiguration {

    // --- Cérebro ------------------------------------------------------------------------

    @Bean
    SeletorDeProvedor<ChatModel> seletorCerebro(HttpClient http, ObjectMapper mapper, JarvisProperties propriedades) {
        JarvisProperties.Cerebro c = propriedades.cerebro();
        boolean privado = propriedades.privacidade().somenteLocal();
        if (privado) {
            SomenteLocal.exigir(c.ollama().baseUrl(), "o Ollama (OLLAMA_BASE_URL)");
            SomenteLocal.exigirOpcaoLocal(c.ativo(), "ollama", "o cérebro (JARVIS_CEREBRO)");
        }

        Opcao<ChatModel> ollama = new Opcao<>("ollama", "Ollama", c.ollama().modelo(), true,
                () -> OllamaChatModel.builder()
                        .baseUrl(c.ollama().baseUrl())
                        .modelName(c.ollama().modelo())
                        .temperature(c.ollama().temperatura())
                        .numCtx(c.ollama().contexto())
                        .timeout(Duration.ofSeconds(c.ollama().timeoutSegundos()))
                        .build(),
                () -> Sondas.ollama(http, mapper, c.ollama().baseUrl(), c.ollama().modelo()));

        Opcao<ChatModel> claude = new Opcao<>("claude", "Claude", c.claude().modelo(), false,
                () -> AnthropicChatModel.builder()
                        .apiKey(c.claude().apiKey())
                        .modelName(c.claude().modelo())
                        .temperature(c.claude().temperatura())
                        .maxTokens(c.claude().maxTokens())
                        .timeout(Duration.ofSeconds(60))
                        .maxRetries(2)
                        .build(),
                () -> bloqueioExterno(privado, () -> Sondas.chave(c.claude().apiKey(), "ANTHROPIC_API_KEY")));

        Opcao<ChatModel> groq = new Opcao<>("groq", "Groq", c.groq().modelo(), false,
                () -> OpenAiChatModel.builder()
                        .baseUrl(c.groq().baseUrl())
                        .apiKey(c.groq().apiKey())
                        .modelName(c.groq().modelo())
                        .temperature(c.groq().temperatura())
                        .timeout(Duration.ofSeconds(60))
                        .maxRetries(2)
                        .build(),
                () -> bloqueioExterno(privado, () -> Sondas.chave(c.groq().apiKey(), "GROQ_API_KEY")));

        return new SeletorDeProvedor<>(Peca.CEREBRO, List.of(ollama, claude, groq), c.ativo());
    }

    @Bean
    ChatModel chatModel(SeletorDeProvedor<ChatModel> seletorCerebro) {
        return new ChatModelSelecionavel(seletorCerebro);
    }

    // --- Ouvido -------------------------------------------------------------------------

    @Bean
    SeletorDeProvedor<SpeechToText> seletorOuvido(HttpClient http, ObjectMapper mapper, JarvisProperties propriedades,
                                                  org.springframework.beans.factory.ObjectProvider<com.jarvis.domain.pessoa.PessoaService> pessoas) {
        JarvisProperties.Ouvido o = propriedades.ouvido();
        boolean privado = propriedades.privacidade().somenteLocal();
        if (privado) {
            SomenteLocal.exigir(o.whisperLocal().baseUrl(), "o whisper.cpp (WHISPER_BASE_URL)");
            SomenteLocal.exigirOpcaoLocal(o.ativo(), "whisper-local", "o ouvido (JARVIS_OUVIDO)");
        }
        // os nomes das pessoas da vida do dono vão como dica ao Whisper e corrigem grafias quase certas; lidos a cada fala
        java.util.function.Supplier<List<String>> nomes = () -> {
            List<String> termos = new java.util.ArrayList<>(o.vocabulario());
            com.jarvis.domain.pessoa.PessoaService servico = pessoas.getIfAvailable();
            if (servico != null) {
                servico.listar().forEach(p -> termos.add(p.nome()));
            }
            return termos;
        };
        java.util.function.Supplier<com.jarvis.domain.voice.VocabularioDeFala> vocabulario =
                () -> new com.jarvis.domain.voice.VocabularioDeFala(o.dica(), nomes, o.correcoes());
        String raizLocal = Sondas.raizDe(o.whisperLocal().baseUrl());

        Opcao<SpeechToText> local = new Opcao<>("whisper-local", "Whisper local", "whisper.cpp", true,
                () -> new WhisperSpeechToText(http, mapper, "", o.whisperLocal().baseUrl(), "whisper-1",
                        o.idioma(), false, "").comVocabulario(vocabulario.get()),
                () -> Sondas.servidorNoAr(http, "o servidor do whisper.cpp", raizLocal,
                        "inicie o whisper-server, veja 'Como instalar' no README"));

        Opcao<SpeechToText> groq = new Opcao<>("groq", "Groq Whisper", o.groq().modelo(), false,
                () -> new WhisperSpeechToText(http, mapper, o.groq().apiKey(), o.groq().baseUrl(),
                        o.groq().modelo(), o.idioma(), true, "GROQ_API_KEY").comVocabulario(vocabulario.get()),
                () -> bloqueioExterno(privado, () -> Sondas.chave(o.groq().apiKey(), "GROQ_API_KEY")));

        Opcao<SpeechToText> openai = new Opcao<>("openai", "OpenAI Whisper", o.openai().modelo(), false,
                () -> new WhisperSpeechToText(http, mapper, o.openai().apiKey(), o.openai().baseUrl(),
                        o.openai().modelo(), o.idioma(), true, "OPENAI_API_KEY").comVocabulario(vocabulario.get()),
                () -> bloqueioExterno(privado, () -> Sondas.chave(o.openai().apiKey(), "OPENAI_API_KEY")));

        return new SeletorDeProvedor<>(Peca.OUVIDO, List.of(local, groq, openai), o.ativo());
    }

    @Bean
    SpeechToText speechToText(SeletorDeProvedor<SpeechToText> seletorOuvido) {
        return new SpeechToTextSelecionavel(seletorOuvido);
    }

    // --- Voz ----------------------------------------------------------------------------

    /** As vozes do Piper instaladas (pasta da voz padrão) e a escolhida pelo usuário, guardada em disco. */
    @Bean
    CatalogoDeVozesPiper catalogoDeVozesPiper(ObjectMapper mapper, JarvisProperties propriedades) {
        Path padrao = Path.of(propriedades.voz().piper().modelo());
        Path pasta = padrao.toAbsolutePath().getParent();
        return new CatalogoDeVozesPiper(pasta, padrao,
                new JsonPreferenciaDeVoz(mapper, Path.of(propriedades.voz().preferencia())));
    }

    /** Piper + vozes do Windows (femininas inclusas) numa lista só, para o painel e para o comando de voz. */
    @Bean
    @org.springframework.context.annotation.Primary
    com.jarvis.infrastructure.voice.CatalogoCombinado catalogoDeVozes(CatalogoDeVozesPiper piper, ObjectMapper mapper,
                                                                      JarvisProperties propriedades) {
        return new com.jarvis.infrastructure.voice.CatalogoCombinado(piper,
                com.jarvis.infrastructure.voice.windows.VozesDoWindows.padrao(),
                new JsonPreferenciaDeVoz(mapper, Path.of(propriedades.voz().preferencia())));
    }

    @Bean
    com.jarvis.infrastructure.voice.windows.VozesDoWindows vozesDoWindows() {
        return com.jarvis.infrastructure.voice.windows.VozesDoWindows.padrao();
    }

    @Bean
    SeletorDeProvedor<TextToSpeech> seletorVoz(HttpClient http, ObjectMapper mapper, JarvisProperties propriedades,
                                               CatalogoDeVozesPiper catalogo,
                                               com.jarvis.infrastructure.voice.CatalogoCombinado combinado,
                                               com.jarvis.infrastructure.voice.windows.VozesDoWindows windows) {
        JarvisProperties.Voz v = propriedades.voz();
        boolean privado = propriedades.privacidade().somenteLocal();
        if (privado) {
            SomenteLocal.exigirOpcaoLocal(v.ativo(), "piper", "a voz (JARVIS_VOZ)");
        }
        Path executavel = Path.of(v.piper().executavel());

        Opcao<TextToSpeech> piper = new Opcao<>("piper", "Piper", "voz local (escolha a voz abaixo)", true,
                () -> new com.jarvis.infrastructure.voice.VozRoteada(
                        new PiperTextToSpeech(executavel, catalogo::modeloAtual).comTom(v.piper().tom()), windows, combinado),
                () -> Sondas.arquivos("o Piper", executavel, catalogo.modeloAtual()));

        JarvisProperties.Voz.ElevenLabs e = v.elevenlabs();
        Opcao<TextToSpeech> eleven = new Opcao<>("elevenlabs", "ElevenLabs", e.modelId(), false,
                () -> new ElevenLabsTextToSpeech(http, mapper, e.apiKey(), e.baseUrl(), e.voiceId(),
                        e.modelId(), e.outputFormat()),
                () -> bloqueioExterno(privado, () -> Sondas.chaveEVoz(e.apiKey(), e.voiceId())));

        return new SeletorDeProvedor<>(Peca.VOZ, List.of(piper, eleven), v.ativo());
    }

    @Bean
    TextToSpeech textToSpeech(SeletorDeProvedor<TextToSpeech> seletorVoz, JarvisProperties propriedades) {
        com.jarvis.infrastructure.config.JarvisProperties.Voz.Robotica robo = propriedades.voz().robotica();
        return new com.jarvis.domain.voice.TextToSpeechRobotico(new TextToSpeechSelecionavel(seletorVoz),
                new com.jarvis.domain.voice.EfeitoRobotico(robo.intensidade()), robo::ativa);
    }

    /** No modo privado, as opções externas ficam apagadas na lâmpada, com o motivo, mesmo que haja chave. */
    private static com.jarvis.domain.provedor.Disponibilidade bloqueioExterno(boolean privado,
            java.util.function.Supplier<com.jarvis.domain.provedor.Disponibilidade> normal) {
        return privado
                ? com.jarvis.domain.provedor.Disponibilidade.indisponivel(
                        "modo privado: modelos externos desligados para proteger seus dados (jarvis.privacidade.somente-local)")
                : normal.get();
    }
}
