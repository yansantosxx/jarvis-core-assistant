package com.jarvis.infrastructure.voice.audio;

import com.jarvis.domain.voice.AudioFala;
import com.jarvis.domain.voice.AudioPlayer;
import com.jarvis.domain.voice.FalhaDeVozException;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;

/**
 * Reproduz o PCM sintetizado pelas caixas de som com {@code javax.sound.sampled}.
 * {@link #reproduzir(AudioFala)} bloqueia até o fim, então deve rodar fora da thread da interface.
 */
public class JavaSoundAudioPlayer implements AudioPlayer {

    private static final int TAMANHO_DO_BLOCO = 1024;

    private volatile SourceDataLine linhaAtual;
    private volatile boolean interrompido;
    private volatile double nivelAtual;

    @Override
    public void reproduzir(AudioFala audio) {
        AudioFormat formato = new AudioFormat(audio.taxaDeAmostragemHz(), 16, 1, true, false);
        DataLine.Info info = new DataLine.Info(SourceDataLine.class, formato);
        if (!AudioSystem.isLineSupported(info)) {
            throw new FalhaDeVozException("Nenhuma saída de áudio compatível encontrada.");
        }
        interrompido = false;
        try (SourceDataLine linha = (SourceDataLine) AudioSystem.getLine(info)) {
            linha.open(formato);
            linha.start();
            linhaAtual = linha;

            byte[] dados = audio.pcm();
            int posicao = 0;
            while (posicao < dados.length && !interrompido) {
                int tamanho = Math.min(TAMANHO_DO_BLOCO, dados.length - posicao);
                nivelAtual = NivelDeAudio.rms(dados, posicao, tamanho);
                posicao += linha.write(dados, posicao, tamanho);
            }
            if (!interrompido) {
                linha.drain();
            }
        } catch (LineUnavailableException e) {
            throw new FalhaDeVozException("Não foi possível abrir a saída de áudio: " + e.getMessage(), e);
        } finally {
            linhaAtual = null;
            nivelAtual = 0;
        }
    }

    @Override
    public double nivel() {
        return nivelAtual;
    }

    @Override
    public void parar() {
        interrompido = true;
        SourceDataLine linha = linhaAtual;
        if (linha != null) {
            linha.stop();
            linha.flush();
        }
    }
}
