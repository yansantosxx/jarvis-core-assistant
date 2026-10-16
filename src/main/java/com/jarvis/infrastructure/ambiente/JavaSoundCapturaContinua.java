package com.jarvis.infrastructure.ambiente;

import com.jarvis.domain.ambiente.CapturaContinua;
import com.jarvis.domain.ambiente.DetectorDeFala;
import com.jarvis.domain.ambiente.Trecho;
import com.jarvis.domain.voice.FalhaDeVozException;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.TargetDataLine;
import java.time.Clock;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Microfone aberto o tempo todo ({@code javax.sound.sampled}, PCM 16 bits mono). Um
 * {@link DetectorDeFala} recorta as falas; o silêncio é descartado na hora. Enquanto o Jarvis
 * fala ou você grava para ele (e por 1,5 s depois), tudo o que for captado é jogado fora, para
 * ele não ouvir a si mesmo nem transcrever o que você diz a ele.
 */
public class JavaSoundCapturaContinua implements CapturaContinua {

    private static final long FOLGA_APOS_OCUPADO_MS = 1500;
    private static final double MAXIMO_DE_SEGUNDOS_POR_TRECHO = 20;

    private final int taxaHz;
    private final Clock clock;
    private final BooleanSupplier jarvisOcupado;
    private final Object trava = new Object();

    private TargetDataLine linha;
    private Thread thread;
    private volatile boolean capturando;

    /** @param jarvisOcupado verdadeiro enquanto o Jarvis fala ou o usuário grava */
    public JavaSoundCapturaContinua(int taxaHz, Clock clock, BooleanSupplier jarvisOcupado) {
        this.taxaHz = taxaHz;
        this.clock = clock;
        this.jarvisOcupado = jarvisOcupado;
    }

    @Override
    public void iniciar(Consumer<Trecho> aoCapturarFala) {
        synchronized (trava) {
            if (linha != null) {
                return;
            }
            AudioFormat formato = new AudioFormat(taxaHz, 16, 1, true, false);
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, formato);
            if (!AudioSystem.isLineSupported(info)) {
                throw new FalhaDeVozException("Nenhum microfone compatível encontrado para a escuta ambiente.");
            }
            try {
                TargetDataLine nova = (TargetDataLine) AudioSystem.getLine(info);
                nova.open(formato);
                nova.start();
                linha = nova;
                capturando = true;
                thread = Thread.ofPlatform().daemon().name("jarvis-escuta-ambiente")
                        .start(() -> capturar(nova, aoCapturarFala));
            } catch (LineUnavailableException | SecurityException e) {
                throw new FalhaDeVozException("Não foi possível abrir o microfone para a escuta ambiente: " + e.getMessage(), e);
            }
        }
    }

    @Override
    public void parar() {
        TargetDataLine atual;
        Thread t;
        synchronized (trava) {
            atual = linha;
            t = thread;
            linha = null;
            thread = null;
            capturando = false;
        }
        if (atual != null) {
            atual.stop();
            atual.close();
        }
        if (t != null && t != Thread.currentThread()) {
            try {
                t.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public boolean ativa() {
        synchronized (trava) {
            return linha != null;
        }
    }

    private void capturar(TargetDataLine origem, Consumer<Trecho> aoCapturarFala) {
        DetectorDeFala detector = new DetectorDeFala(taxaHz, clock, MAXIMO_DE_SEGUNDOS_POR_TRECHO, aoCapturarFala);
        byte[] bloco = new byte[taxaHz / 50 * 2 * 5]; // 100 ms
        long ocupadoAte = 0;
        while (capturando) {
            int lidos = origem.read(bloco, 0, bloco.length);
            if (lidos <= 0) {
                break;
            }
            long agora = System.currentTimeMillis();
            if (jarvisOcupado.getAsBoolean()) {
                ocupadoAte = agora + FOLGA_APOS_OCUPADO_MS;
            }
            if (agora < ocupadoAte) {
                detector.descartar();
            } else {
                detector.alimentar(bloco, lidos);
            }
        }
        detector.descartar();
    }
}
