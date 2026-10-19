package com.jarvis.infrastructure.voice.piper;

import com.jarvis.domain.voice.AudioFala;
import com.jarvis.domain.voice.FalhaDeVozException;
import com.jarvis.domain.voice.TextToSpeech;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

/**
 * Síntese de fala 100% local com o Piper: roda o executável com o texto na entrada padrão
 * ({@code piper -m voz.onnx -f saida.wav}) e lê o WAV gerado. Sem rede, sem chave, sem custo.
 */
public class PiperTextToSpeech implements TextToSpeech {

    private static final long TEMPO_LIMITE_SEGUNDOS = 60;

    private final Path executavel;
    private final Supplier<Path> modeloAtual;
    private double tom = 1.0;

    public PiperTextToSpeech(Path executavel, Path modelo) {
        this(executavel, () -> modelo);
    }

    /** @param modeloAtual a voz é consultada a cada fala, então trocar de voz vale na próxima frase */
    public PiperTextToSpeech(Path executavel, Supplier<Path> modeloAtual) {
        this.executavel = executavel;
        this.modeloAtual = modeloAtual;
    }

    /**
     * Voz mais grave (e imponente) com abaixo de 1, mais aguda com acima de 1. O áudio é tocado numa taxa
     * proporcional (isso muda o tom) e o Piper fala na velocidade inversa, para o ritmo ficar o mesmo.
     */
    public PiperTextToSpeech comTom(double fator) {
        this.tom = Math.max(0.6, Math.min(1.4, fator));
        return this;
    }

    private static final int TAMANHO_MAXIMO_DO_TRECHO = 220;

    /**
     * Fala textos longos em trechos de até {@value #TAMANHO_MAXIMO_DO_TRECHO} caracteres (quebrados no fim das frases):
     * o Piper cai com "bad allocation" em textos grandes, e um trecho que falha é tentado de novo uma vez.
     */
    @Override
    public AudioFala sintetizar(String texto) {
        List<String> trechos = dividir(texto);
        if (trechos.size() <= 1) {
            return sintetizarComUmaNovaTentativa(texto);
        }
        ByteArrayOutputStream junto = new ByteArrayOutputStream();
        int taxa = 0;
        for (String trecho : trechos) {
            AudioFala parte = sintetizarComUmaNovaTentativa(trecho);
            taxa = parte.taxaDeAmostragemHz();
            junto.writeBytes(parte.pcm());
            junto.writeBytes(new byte[taxa / 8 * 2]);   // ~125 ms de pausa entre os trechos
        }
        return new AudioFala(junto.toByteArray(), taxa);
    }

    private AudioFala sintetizarComUmaNovaTentativa(String texto) {
        try {
            return sintetizarUmTrecho(texto);
        } catch (FalhaDeVozException e) {
            if (e.getMessage() != null && e.getMessage().contains("terminou com erro")) {
                return sintetizarUmTrecho(texto);
            }
            throw e;
        }
    }

    /** Quebra no fim das frases; frase maior que o limite é quebrada em vírgulas ou espaços. Visível para teste. */
    static List<String> dividir(String texto) {
        List<String> saida = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        for (String frase : texto.strip().split("(?<=[.!?…;:])\\s+")) {
            while (frase.length() > TAMANHO_MAXIMO_DO_TRECHO) {
                int corte = frase.lastIndexOf(", ", TAMANHO_MAXIMO_DO_TRECHO);
                if (corte < 40) {
                    corte = frase.lastIndexOf(' ', TAMANHO_MAXIMO_DO_TRECHO);
                }
                if (corte < 40) {
                    corte = TAMANHO_MAXIMO_DO_TRECHO;
                }
                if (atual.length() > 0) {
                    saida.add(atual.toString());
                    atual.setLength(0);
                }
                saida.add(frase.substring(0, corte + 1).strip());
                frase = frase.substring(corte + 1).strip();
            }
            if (atual.length() + frase.length() + 1 > TAMANHO_MAXIMO_DO_TRECHO && atual.length() > 0) {
                saida.add(atual.toString());
                atual.setLength(0);
            }
            if (!frase.isEmpty()) {
                atual.append(atual.length() > 0 ? " " : "").append(frase);
            }
        }
        if (atual.length() > 0) {
            saida.add(atual.toString());
        }
        return saida;
    }

    private AudioFala sintetizarUmTrecho(String texto) {
        Path modelo = modeloAtual.get();
        if (!Files.isRegularFile(executavel)) {
            throw new FalhaDeVozException("Piper não encontrado em " + executavel + ". Veja 'Como instalar' no README.");
        }
        if (!Files.isRegularFile(modelo)) {
            throw new FalhaDeVozException("Voz do Piper não encontrada em " + modelo + ". Veja 'Como instalar' no README.");
        }
        Path saida = null;
        try {
            saida = Files.createTempFile("jarvis-piper-", ".wav");
            List<String> comando = List.of(executavel.toAbsolutePath().toString(),
                    "-m", modelo.toAbsolutePath().toString(),
                    "-f", saida.toAbsolutePath().toString(),
                    "--length_scale", String.format(Locale.ROOT, "%.3f", tom));
            ProcessBuilder construtor = new ProcessBuilder(comando).redirectErrorStream(true);
            Path pasta = executavel.toAbsolutePath().getParent();
            if (pasta != null) {
                construtor.directory(pasta.toFile());
            }
            Process processo = construtor.start();
            try (var entrada = processo.getOutputStream()) {
                entrada.write((texto.strip() + "\n").getBytes(StandardCharsets.UTF_8));
            }
            String log;
            try (InputStream erro = processo.getInputStream()) {
                log = new String(erro.readAllBytes(), StandardCharsets.UTF_8);
            }
            if (!processo.waitFor(TEMPO_LIMITE_SEGUNDOS, TimeUnit.SECONDS)) {
                processo.destroyForcibly();
                throw new FalhaDeVozException("O Piper demorou demais para responder.");
            }
            if (processo.exitValue() != 0) {
                throw new FalhaDeVozException("O Piper terminou com erro (código " + processo.exitValue() + "): "
                        + resumir(log));
            }
            AudioFala falado = lerWav(saida);
            return tom == 1.0 ? falado : new AudioFala(falado.pcm(), (int) Math.round(falado.taxaDeAmostragemHz() * tom));
        } catch (IOException e) {
            throw new FalhaDeVozException("Não foi possível executar o Piper: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FalhaDeVozException("Síntese interrompida.", e);
        } finally {
            if (saida != null) {
                try {
                    Files.deleteIfExists(saida);
                } catch (IOException ignorado) {
                    // arquivo temporário: o sistema limpa depois
                }
            }
        }
    }

    /** Lê um WAV PCM de 16 bits mono e devolve o áudio na taxa do arquivo. Visível para teste. */
    public static AudioFala lerWavPublico(Path arquivo) {
        return lerWav(arquivo);
    }

    static AudioFala lerWav(Path arquivo) {
        try (AudioInputStream audio = AudioSystem.getAudioInputStream(arquivo.toFile())) {
            AudioFormat formato = audio.getFormat();
            if (formato.getSampleSizeInBits() != 16 || formato.getChannels() != 1
                    || formato.isBigEndian() || formato.getEncoding() != AudioFormat.Encoding.PCM_SIGNED) {
                throw new FalhaDeVozException("Formato de áudio inesperado vindo do Piper: " + formato);
            }
            return new AudioFala(audio.readAllBytes(), Math.round(formato.getSampleRate()));
        } catch (UnsupportedAudioFileException | IOException e) {
            throw new FalhaDeVozException("O Piper não gerou um áudio válido: " + e.getMessage(), e);
        }
    }

    private static String resumir(String log) {
        String limpo = log == null ? "" : log.strip();
        return limpo.length() > 300 ? limpo.substring(limpo.length() - 300) : limpo;
    }
}
