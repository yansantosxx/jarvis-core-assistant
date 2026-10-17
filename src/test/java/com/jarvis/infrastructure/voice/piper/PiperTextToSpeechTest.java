package com.jarvis.infrastructure.voice.piper;

import com.jarvis.domain.voice.AudioFala;
import com.jarvis.domain.voice.FalhaDeVozException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PiperTextToSpeechTest {

    private static Path criarWav(Path destino, int taxa, int canais) throws IOException {
        byte[] pcm = new byte[taxa * 2 * canais / 10];   // 100 ms
        for (int i = 0; i < pcm.length; i += 2) {
            pcm[i] = (byte) (i % 50);
        }
        AudioFormat formato = new AudioFormat(taxa, 16, canais, true, false);
        try (AudioInputStream audio = new AudioInputStream(new ByteArrayInputStream(pcm), formato, pcm.length / formato.getFrameSize())) {
            AudioSystem.write(audio, AudioFileFormat.Type.WAVE, destino.toFile());
        }
        return destino;
    }

    private static boolean windows() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }

    @Test
    void leWavMonoDe16BitsNaTaxaDoArquivo(@TempDir Path pasta) throws IOException {
        Path wav = criarWav(pasta.resolve("voz.wav"), 22050, 1);

        AudioFala audio = PiperTextToSpeech.lerWav(wav);

        assertEquals(22050, audio.taxaDeAmostragemHz());
        assertEquals(4410, audio.pcm().length);
    }

    @Test
    void recusaWavEstereoEArquivoQueNaoEhAudio(@TempDir Path pasta) throws IOException {
        Path estereo = criarWav(pasta.resolve("estereo.wav"), 22050, 2);
        Path lixo = Files.writeString(pasta.resolve("lixo.wav"), "isto nao e um wav");

        assertThrows(FalhaDeVozException.class, () -> PiperTextToSpeech.lerWav(estereo));
        assertThrows(FalhaDeVozException.class, () -> PiperTextToSpeech.lerWav(lixo));
    }

    @Test
    void semExecutavelOuSemVozAvisaOndeProcurar(@TempDir Path pasta) throws IOException {
        Path voz = Files.write(pasta.resolve("voz.onnx"), new byte[]{1});

        FalhaDeVozException semExe = assertThrows(FalhaDeVozException.class,
                () -> new PiperTextToSpeech(pasta.resolve("piper.exe"), voz).sintetizar("oi"));
        FalhaDeVozException semVoz = assertThrows(FalhaDeVozException.class,
                () -> new PiperTextToSpeech(voz, pasta.resolve("nao-existe.onnx")).sintetizar("oi"));

        assertTrue(semExe.getMessage().contains("Piper não encontrado"));
        assertTrue(semVoz.getMessage().contains("Voz do Piper não encontrada"));
    }

    @Test
    void executaOProgramaEnviaOTextoPelaEntradaPadraoELeOWavGerado(@TempDir Path pasta) throws IOException {
        if (windows()) {
            return; // o executável falso abaixo é um script sh
        }
        Path wavPronto = criarWav(pasta.resolve("pronto.wav"), 22050, 1);
        Path textoRecebido = pasta.resolve("texto.txt");
        Path falso = pasta.resolve("piper-falso.sh");
        // piper -m <modelo> -f <saida>: guarda o texto da entrada padrão e escreve o WAV em <saida>
        Files.writeString(falso, "#!/bin/sh\ncat > '" + textoRecebido + "'\ncp '" + wavPronto + "' \"$4\"\n");
        falso.toFile().setExecutable(true);
        Path voz = Files.write(pasta.resolve("voz.onnx"), new byte[]{1});

        AudioFala audio = new PiperTextToSpeech(falso, voz).sintetizar("Bom dia, senhor.");

        assertEquals(22050, audio.taxaDeAmostragemHz());
        assertEquals("Bom dia, senhor.", Files.readString(textoRecebido).strip());
    }

    @Test
    void erroDoProgramaViraFalhaComOCodigoESaida(@TempDir Path pasta) throws IOException {
        if (windows()) {
            return;
        }
        Path falso = pasta.resolve("piper-quebrado.sh");
        Files.writeString(falso, "#!/bin/sh\ncat > /dev/null\necho 'modelo corrompido' >&2\nexit 3\n");
        falso.toFile().setExecutable(true);
        Path voz = Files.write(pasta.resolve("voz.onnx"), new byte[]{1});

        FalhaDeVozException falha = assertThrows(FalhaDeVozException.class,
                () -> new PiperTextToSpeech(falso, voz).sintetizar("oi"));

        assertTrue(falha.getMessage().contains("código 3"));
        assertTrue(falha.getMessage().contains("modelo corrompido"));
    }

    @Test
    void tomMenorDeixaAVozMaisGraveMudandoATaxaEPedindoFalaMaisRapida(@TempDir Path pasta) throws IOException {
        if (windows()) {
            return;
        }
        Path wavPronto = criarWav(pasta.resolve("pronto.wav"), 22050, 1);
        Path argumentos = pasta.resolve("args.txt");
        Path falso = pasta.resolve("piper-falso.sh");
        Files.writeString(falso, "#!/bin/sh\ncat > /dev/null\necho \"$@\" > '" + argumentos + "'\ncp '" + wavPronto + "' \"$4\"\n");
        falso.toFile().setExecutable(true);
        Path voz = Files.write(pasta.resolve("voz.onnx"), new byte[]{1});

        AudioFala grave = new PiperTextToSpeech(falso, voz).comTom(0.9).sintetizar("Bom dia.");

        assertEquals(19845, grave.taxaDeAmostragemHz());
        assertTrue(Files.readString(argumentos).contains("--length_scale 0.900"), Files.readString(argumentos));
    }

    @Test
    void textoLongoViraTrechosCurtosNoFimDasFrases() {
        String frase = "Esta é uma frase de tamanho médio para o teste do Piper.";
        String texto = (frase + " ").repeat(12).strip();

        java.util.List<String> trechos = PiperTextToSpeech.dividir(texto);

        org.junit.jupiter.api.Assertions.assertTrue(trechos.size() > 1);
        for (String t : trechos) {
            org.junit.jupiter.api.Assertions.assertTrue(t.length() <= 220, t.length() + "");
            org.junit.jupiter.api.Assertions.assertTrue(t.endsWith("."), t);
        }
        org.junit.jupiter.api.Assertions.assertEquals(1, PiperTextToSpeech.dividir("Oi, tudo bem?").size());
    }

    @Test
    void fraseGigantesSemPontuacaoTambemEQuebrada() {
        String texto = "palavra ".repeat(120).strip();

        for (String t : PiperTextToSpeech.dividir(texto)) {
            org.junit.jupiter.api.Assertions.assertTrue(t.length() <= 221, t.length() + "");
        }
    }
}
