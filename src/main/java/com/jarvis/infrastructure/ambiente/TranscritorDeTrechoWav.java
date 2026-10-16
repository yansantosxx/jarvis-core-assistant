package com.jarvis.infrastructure.ambiente;

import com.jarvis.domain.ambiente.TranscritorDeTrecho;
import com.jarvis.domain.ambiente.Trecho;
import com.jarvis.domain.voice.FalhaDeVozException;
import com.jarvis.domain.voice.SpeechToText;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Transcreve um {@link Trecho} com o ouvido ativo: grava um WAV temporário (que só o seu usuário
 * consegue ler), transcreve e apaga o arquivo em seguida, aconteça o que acontecer.
 */
public class TranscritorDeTrechoWav implements TranscritorDeTrecho {

    private final SpeechToText ouvido;

    public TranscritorDeTrechoWav(SpeechToText ouvido) {
        this.ouvido = ouvido;
    }

    @Override
    public String transcrever(Trecho trecho) {
        Path arquivo = null;
        try {
            arquivo = Files.createTempFile("jarvis-ambiente-", ".wav");
            AudioFormat formato = new AudioFormat(trecho.taxaHz(), 16, 1, true, false);
            try (AudioInputStream audio = new AudioInputStream(
                    new ByteArrayInputStream(trecho.pcm()), formato, trecho.pcm().length / 2)) {
                AudioSystem.write(audio, AudioFileFormat.Type.WAVE, arquivo.toFile());
            }
            return ouvido.transcrever(arquivo);
        } catch (IOException e) {
            throw new FalhaDeVozException("Não foi possível preparar o áudio para transcrição: " + e.getMessage(), e);
        } finally {
            if (arquivo != null) {
                try {
                    Files.deleteIfExists(arquivo);
                } catch (IOException ignorado) {
                    arquivo.toFile().deleteOnExit();
                }
            }
        }
    }
}
