package com.jarvis.application.service;

import com.jarvis.domain.general.GeneralJarvis;
import com.jarvis.domain.voice.AudioPlayer;
import com.jarvis.domain.voice.MicrophoneRecorder;
import com.jarvis.domain.voice.SpeechToText;
import com.jarvis.domain.voice.TextToSpeech;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Casos de uso do Jarvis, chamados pela interface: conversar com o General, gravar e transcrever
 * a voz do usuário e falar uma resposta. Todos os métodos BLOQUEIAM (rede, microfone, áudio);
 * a interface é responsável por chamá-los fora da thread do JavaFX.
 */
@Service
public class JarvisApplicationService {

    private static final Logger log = LoggerFactory.getLogger(JarvisApplicationService.class);

    private final GeneralJarvis general;
    private final MicrophoneRecorder microfone;
    private final SpeechToText transcritor;
    private final TextToSpeech sintetizador;
    private final AudioPlayer reprodutor;

    public JarvisApplicationService(GeneralJarvis general, MicrophoneRecorder microfone,
                                    SpeechToText transcritor, TextToSpeech sintetizador,
                                    AudioPlayer reprodutor) {
        this.general = general;
        this.microfone = microfone;
        this.transcritor = transcritor;
        this.sintetizador = sintetizador;
        this.reprodutor = reprodutor;
    }

    /** Envia a mensagem ao General Jarvis (que aciona os Tenentes se precisar) e devolve a resposta. */
    public String conversar(String mensagem) {
        if (mensagem == null || mensagem.isBlank()) {
            throw new IllegalArgumentException("Digite ou diga alguma coisa.");
        }
        log.debug("Mensagem para o General: {} caracteres", mensagem.length());
        return general.conversar(mensagem.trim());
    }

    public void iniciarGravacao() {
        microfone.iniciar();
    }

    /** Para a gravação, transcreve (ouvido ativo) e apaga o arquivo temporário. */
    public String pararGravacaoETranscrever() {
        Path wav = microfone.parar();
        try {
            return transcritor.transcrever(wav);
        } finally {
            try {
                Files.deleteIfExists(wav);
            } catch (IOException e) {
                log.warn("Não foi possível apagar a gravação temporária {}", wav, e);
            }
        }
    }

    /** Sintetiza o texto (voz ativa) e toca nas caixas de som, até o fim. */
    public void falar(String texto) {
        String falavel = TextoParaFala.limpar(texto);
        if (falavel.isEmpty()) {
            return;
        }
        reprodutor.reproduzir(sintetizador.sintetizar(falavel));
    }

    /**
     * Volume atual de áudio (microfone ou fala do Jarvis), de 0 a 1. Barato e sem bloqueio:
     * a interface consulta a cada quadro para animar o plasma.
     */
    public double nivelDeAudio() {
        return Math.max(microfone.nivel(), reprodutor.nivel());
    }

    @PreDestroy
    public void encerrar() {
        microfone.cancelar();
        reprodutor.parar();
    }
}
