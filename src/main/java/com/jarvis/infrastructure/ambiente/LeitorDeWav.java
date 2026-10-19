package com.jarvis.infrastructure.ambiente;

import com.jarvis.domain.voice.AudioFala;
import com.jarvis.domain.voice.FalhaDeVozException;
import com.jarvis.domain.voice.LeitorDeAudio;

import java.io.IOException;
import java.nio.file.Path;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

/** Lê WAV PCM de 16 bits, mono, little-endian (o formato que o gravador do Jarvis produz). */
public class LeitorDeWav implements LeitorDeAudio {

    @Override
    public AudioFala ler(Path arquivoWav) {
        try (AudioInputStream audio = AudioSystem.getAudioInputStream(arquivoWav.toFile())) {
            AudioFormat f = audio.getFormat();
            if (f.getSampleSizeInBits() != 16 || f.getChannels() != 1 || f.isBigEndian()
                    || f.getEncoding() != AudioFormat.Encoding.PCM_SIGNED) {
                throw new FalhaDeVozException("Formato de áudio não suportado: " + f);
            }
            return new AudioFala(audio.readAllBytes(), Math.round(f.getSampleRate()));
        } catch (IOException | UnsupportedAudioFileException e) {
            throw new FalhaDeVozException("Não foi possível ler o áudio " + arquivoWav.getFileName() + ": " + e.getMessage(), e);
        }
    }
}
