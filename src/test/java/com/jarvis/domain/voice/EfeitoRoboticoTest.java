package com.jarvis.domain.voice;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EfeitoRoboticoTest {

    /** Uma "fala" de mentira: um tom de 140 Hz com variação de volume, como uma vogal. */
    private static AudioFala vogal() {
        int taxa = 22050;
        int n = taxa;
        byte[] pcm = new byte[n * 2];
        for (int i = 0; i < n; i++) {
            double envelope = 0.5 + 0.5 * Math.sin(2 * Math.PI * 3 * i / taxa);
            int v = (int) (9000 * envelope * Math.sin(2 * Math.PI * 140 * i / taxa));
            pcm[2 * i] = (byte) (v & 0xFF);
            pcm[2 * i + 1] = (byte) ((v >> 8) & 0xFF);
        }
        return new AudioFala(pcm, taxa);
    }

    private static double[] amostras(AudioFala f) {
        double[] r = new double[f.pcm().length / 2];
        for (int i = 0; i < r.length; i++) {
            r[i] = (short) ((f.pcm()[2 * i] & 0xFF) | (f.pcm()[2 * i + 1] << 8));
        }
        return r;
    }

    private static double energia(double[] x) {
        double s = 0;
        for (double v : x) {
            s += v * v;
        }
        return Math.sqrt(s / x.length);
    }

    @Test
    void intensidadeZeroNaoMexeNoAudio() {
        AudioFala f = vogal();
        assertArrayEquals(f.pcm(), new EfeitoRobotico(0).aplicar(f).pcm());
    }

    @Test
    void mantemTamanhoETaxaEMudaOSom() {
        AudioFala f = vogal();
        AudioFala r = new EfeitoRobotico(0.75).aplicar(f);
        assertEquals(f.pcm().length, r.pcm().length);
        assertEquals(f.taxaDeAmostragemHz(), r.taxaDeAmostragemHz());
        assertFalse(Arrays.equals(f.pcm(), r.pcm()));
    }

    @Test
    void naoEstouraEMantemUmVolumeParecido() {
        double[] antes = amostras(vogal());
        double[] depois = amostras(new EfeitoRobotico(1).aplicar(vogal()));
        for (double v : depois) {
            assertTrue(v >= -32768 && v <= 32767);
        }
        double razao = energia(depois) / energia(antes);
        assertTrue(razao > 0.5 && razao < 2.5, "o volume saiu muito diferente: " + razao);
    }

    @Test
    void silencioContinuaSilencio() {
        AudioFala silencio = new AudioFala(new byte[4410], 22050);
        double[] r = amostras(new EfeitoRobotico(1).aplicar(silencio));
        for (double v : r) {
            assertEquals(0, v, 0.0);
        }
    }

    @Test
    void aModulacaoCriaBandasLateraisQueAVozOriginalNaoTinha() {
        // modulação em anel de 62 Hz sobre um tom de 140 Hz gera energia em 202 Hz (140 + 62)
        double[] antes = amostras(vogal());
        double[] depois = amostras(new EfeitoRobotico(0.9).aplicar(vogal()));
        double banda = energiaNaFrequencia(depois, 202, 22050);
        assertTrue(energiaNaFrequencia(antes, 202, 22050) < 1, "o original não devia ter nada em 202 Hz");
        assertTrue(banda > 200, "esperava energia metálica em 202 Hz, veio " + banda);
    }

    /** Amplitude de uma única frequência (um bin de DFT). */
    private static double energiaNaFrequencia(double[] x, double hz, int taxa) {
        double re = 0;
        double im = 0;
        for (int i = 0; i < x.length; i++) {
            double ang = 2 * Math.PI * hz * i / taxa;
            re += x[i] * Math.cos(ang);
            im += x[i] * Math.sin(ang);
        }
        return Math.hypot(re, im) / x.length;
    }

    @Test
    void decoradorSoAplicaQuandoEstaLigado() {
        AudioFala f = vogal();
        boolean[] ligado = {false};
        TextToSpeech origem = t -> f;
        TextToSpeechRobotico tts = new TextToSpeechRobotico(origem, new EfeitoRobotico(0.8), () -> ligado[0]);
        assertArrayEquals(f.pcm(), tts.sintetizar("oi").pcm());
        ligado[0] = true;
        assertFalse(Arrays.equals(f.pcm(), tts.sintetizar("oi").pcm()));
    }
}
