package com.jarvis.infrastructure.voice.audio;

import com.jarvis.domain.voice.FalhaDeVozException;
import com.jarvis.domain.voice.MicrophoneRecorder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.TargetDataLine;

/**
 * Captura de microfone com {@code javax.sound.sampled}: PCM de 16 bits, mono, little-endian.
 * A captura roda em uma thread própria; ao parar, o áudio é gravado em um WAV temporário.
 */
public class JavaSoundMicrophoneRecorder implements MicrophoneRecorder {

    private static final int DURACAO_MINIMA_MS = 300;

    private final AudioFormat formato;
    private final int limiteDeBytes;
    private final Object trava = new Object();

    private TargetDataLine linha;
    private Thread threadDeCaptura;
    private ByteArrayOutputStream capturado;
    private volatile boolean capturando;
    private volatile double nivelAtual;
    private volatile Runnable aoSilencio;
    private int silencioParaEnviarMs = 3000;

    public JavaSoundMicrophoneRecorder(int taxaDeAmostragemHz, int duracaoMaximaEmSegundos) {
        if (taxaDeAmostragemHz <= 0 || duracaoMaximaEmSegundos <= 0) {
            throw new IllegalArgumentException("Taxa de amostragem e duração máxima devem ser positivas.");
        }
        this.formato = new AudioFormat(taxaDeAmostragemHz, 16, 1, true, false);
        this.limiteDeBytes = taxaDeAmostragemHz * formato.getFrameSize() * duracaoMaximaEmSegundos;
    }

    /** Quanto silêncio, depois de você falar, termina a gravação sozinha (padrão 1 s). */
    public JavaSoundMicrophoneRecorder comSilencioParaEnviar(int milissegundos) {
        this.silencioParaEnviarMs = milissegundos;
        return this;
    }

    @Override
    public void aoSilencio(Runnable acao) {
        this.aoSilencio = acao;
    }

    @Override
    public void iniciar() {
        synchronized (trava) {
            if (linha != null) {
                throw new FalhaDeVozException("Já existe uma gravação em andamento.");
            }
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, formato);
            if (!AudioSystem.isLineSupported(info)) {
                throw new FalhaDeVozException(
                        "Nenhum microfone compatível encontrado (PCM 16 bits, mono). Verifique se há um microfone conectado e permitido.");
            }
            try {
                TargetDataLine nova = (TargetDataLine) AudioSystem.getLine(info);
                nova.open(formato);
                nova.start();
                ByteArrayOutputStream saida = new ByteArrayOutputStream();
                linha = nova;
                capturado = saida;
                capturando = true;
                threadDeCaptura = Thread.ofPlatform()
                        .daemon()
                        .name("jarvis-microfone")
                        .start(() -> capturar(nova, saida));
            } catch (LineUnavailableException | SecurityException e) {
                throw new FalhaDeVozException("Não foi possível abrir o microfone: " + e.getMessage(), e);
            }
        }
    }

    @Override
    public Path parar() {
        byte[] pcm;
        synchronized (trava) {
            if (linha == null) {
                throw new FalhaDeVozException("Nenhuma gravação em andamento.");
            }
            pcm = encerrar();
        }
        long bytesPorSegundo = (long) (formato.getSampleRate() * formato.getFrameSize());
        long duracaoEmMs = pcm.length * 1000L / bytesPorSegundo;
        if (duracaoEmMs < DURACAO_MINIMA_MS) {
            throw new FalhaDeVozException("A gravação ficou curta demais. Segure a fala por um instante e tente de novo.");
        }
        try {
            Path arquivo = Files.createTempFile("jarvis-recording-", ".wav");
            try (AudioInputStream audio = new AudioInputStream(
                    new ByteArrayInputStream(pcm), formato, pcm.length / formato.getFrameSize())) {
                AudioSystem.write(audio, AudioFileFormat.Type.WAVE, arquivo.toFile());
            }
            return arquivo;
        } catch (IOException e) {
            throw new FalhaDeVozException("Não foi possível salvar a gravação: " + e.getMessage(), e);
        }
    }

    @Override
    public void cancelar() {
        synchronized (trava) {
            if (linha != null) {
                encerrar();
            }
        }
    }

    @Override
    public double nivel() {
        return nivelAtual;
    }

    @Override
    public boolean gravando() {
        synchronized (trava) {
            return linha != null;
        }
    }

    /** Deve ser chamado com {@code trava} adquirida. Devolve o que foi capturado. */
    private byte[] encerrar() {
        capturando = false;
        TargetDataLine atual = linha;
        Thread thread = threadDeCaptura;
        ByteArrayOutputStream saida = capturado;
        linha = null;
        threadDeCaptura = null;
        capturado = null;

        atual.stop();
        atual.close();
        try {
            thread.join(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return saida.toByteArray();
    }

    private void capturar(TargetDataLine origem, ByteArrayOutputStream destino) {
        byte[] bloco = new byte[1024];
        DetectorDeSilencio silencio = new DetectorDeSilencio(silencioParaEnviarMs);
        boolean avisou = false;
        while (capturando) {
            int lidos = origem.read(bloco, 0, bloco.length);
            if (lidos <= 0) {
                break;
            }
            nivelAtual = NivelDeAudio.rms(bloco, 0, lidos);
            destino.write(bloco, 0, lidos);
            long duracaoDoBlocoMs = lidos * 1000L / ((long) formato.getFrameSize() * (int) formato.getSampleRate());
            if (!avisou && silencio.alimentar(nivelAtual, duracaoDoBlocoMs)) {
                avisou = true;
                Runnable acao = aoSilencio;
                if (acao != null) {
                    acao.run(); // só avisa a interface; quem para a gravação é ela
                }
            }
            if (destino.size() >= limiteDeBytes) {
                capturando = false;
            }
        }
        nivelAtual = 0;
    }
}
