package com.jarvis.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configurações do Jarvis (prefixo {@code jarvis} no application.yml). As chaves secretas
 * vêm de variáveis de ambiente; as de voz e GitHub são opcionais para o app abrir, e o
 * recurso correspondente avisa com clareza quando falta a chave.
 */
@ConfigurationProperties(prefix = "jarvis")
public record JarvisProperties(
        @DefaultValue Memory memory,
        @DefaultValue Demandas demandas,
        @DefaultValue GitHub github,
        @DefaultValue OpenAi openai,
        @DefaultValue ElevenLabs elevenlabs,
        @DefaultValue Audio audio) {

    public record Memory(@DefaultValue("30") int maxMessages) {
    }

    public record Demandas(@DefaultValue("data/demandas.json") String path) {
    }

    public record GitHub(@DefaultValue("") String token) {
    }

    public record OpenAi(
            @DefaultValue("") String apiKey,
            @DefaultValue("https://api.openai.com/v1") String baseUrl,
            @DefaultValue Whisper whisper) {

        public record Whisper(
                @DefaultValue("whisper-1") String model,
                @DefaultValue("pt") String language) {
        }
    }

    public record ElevenLabs(
            @DefaultValue("") String apiKey,
            @DefaultValue("https://api.elevenlabs.io/v1") String baseUrl,
            @DefaultValue("") String voiceId,
            @DefaultValue("eleven_multilingual_v2") String modelId,
            @DefaultValue("pcm_24000") String outputFormat) {
    }

    public record Audio(
            @DefaultValue("16000") int sampleRate,
            @DefaultValue("60") int maxRecordingSeconds) {
    }
}
