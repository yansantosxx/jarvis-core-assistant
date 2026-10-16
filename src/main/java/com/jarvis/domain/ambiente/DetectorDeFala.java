package com.jarvis.domain.ambiente;

import java.io.ByteArrayOutputStream;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;

/**
 * Recorta falas de um fluxo contínuo de PCM (16 bits, mono, little-endian) por volume: começa
 * quando há som acima do ruído de fundo por 120 ms, termina após 800 ms de silêncio, descarta
 * o que dura menos de 1 s e corta falas muito longas. O silêncio nunca é entregue.
 * Não é thread-safe: use sempre da mesma thread.
 */
public class DetectorDeFala {

    static final int QUADRO_MS = 20;
    private static final int QUADROS_PARA_COMECAR = 6;
    private static final int QUADROS_DE_SILENCIO_PARA_ENCERRAR = 40;
    private static final int QUADROS_ANTES = 15;
    private static final int QUADROS_DE_CAUDA = 10;
    private static final double SEGUNDOS_MINIMOS = 1.0;
    private static final int QUADROS_COM_SOM_MINIMOS = 30;
    private static final double LIMIAR_MINIMO = 0.02;

    private final int taxaHz;
    private final Clock clock;
    private final Consumer<Trecho> saida;
    private final int bytesPorQuadro;
    private final int maximoDeQuadros;

    private final ByteArrayOutputStream pendente = new ByteArrayOutputStream();
    private final Deque<byte[]> anteriores = new ArrayDeque<>();
    private final List<byte[]> candidatos = new ArrayList<>();
    private final ByteArrayOutputStream segmento = new ByteArrayOutputStream();
    private int quadrosDoSegmento;
    private int quadrosComSom;
    private int quadrosDeSilencio;
    private boolean falando;
    private double ruido = 0.005;

    public DetectorDeFala(int taxaHz, Clock clock, double maximoDeSegundos, Consumer<Trecho> saida) {
        if (taxaHz <= 0 || maximoDeSegundos <= 0) {
            throw new IllegalArgumentException("Taxa e duração máxima devem ser positivas.");
        }
        this.taxaHz = taxaHz;
        this.clock = clock;
        this.saida = saida;
        this.bytesPorQuadro = taxaHz * QUADRO_MS / 1000 * 2;
        this.maximoDeQuadros = (int) (maximoDeSegundos * 1000 / QUADRO_MS);
    }

    public void alimentar(byte[] dados, int tamanho) {
        pendente.write(dados, 0, tamanho);
        byte[] tudo = pendente.toByteArray();
        int usado = 0;
        while (tudo.length - usado >= bytesPorQuadro) {
            byte[] quadro = new byte[bytesPorQuadro];
            System.arraycopy(tudo, usado, quadro, 0, bytesPorQuadro);
            usado += bytesPorQuadro;
            processar(quadro);
        }
        pendente.reset();
        pendente.write(tudo, usado, tudo.length - usado);
    }

    /** Joga fora o que estava sendo captado (por exemplo, porque o Jarvis estava falando). */
    public void descartar() {
        pendente.reset();
        anteriores.clear();
        candidatos.clear();
        segmento.reset();
        quadrosDoSegmento = 0;
        quadrosComSom = 0;
        quadrosDeSilencio = 0;
        falando = false;
    }

    /** Entrega a fala em andamento, se for longa o bastante. */
    public void encerrar() {
        if (falando) {
            finalizar(0);
        }
        descartar();
    }

    private void processar(byte[] quadro) {
        double rms = NivelRms.de(quadro);
        double limiar = Math.max(LIMIAR_MINIMO, ruido * 3);
        boolean comSom = rms > limiar;
        if (!falando) {
            if (comSom) {
                candidatos.add(quadro);
                if (candidatos.size() >= QUADROS_PARA_COMECAR) {
                    falando = true;
                    quadrosDeSilencio = 0;
                    for (byte[] antes : anteriores) {
                        segmento.write(antes, 0, antes.length);
                        quadrosDoSegmento++;
                    }
                    anteriores.clear();
                    for (byte[] c : candidatos) {
                        segmento.write(c, 0, c.length);
                        quadrosDoSegmento++;
                        quadrosComSom++;
                    }
                    candidatos.clear();
                }
            } else {
                for (byte[] c : candidatos) {
                    guardarAntes(c);
                }
                candidatos.clear();
                guardarAntes(quadro);
                ruido = 0.95 * ruido + 0.05 * rms;
            }
            return;
        }
        segmento.write(quadro, 0, quadro.length);
        quadrosDoSegmento++;
        quadrosDeSilencio = comSom ? 0 : quadrosDeSilencio + 1;
        if (comSom) {
            quadrosComSom++;
        }
        if (quadrosDeSilencio >= QUADROS_DE_SILENCIO_PARA_ENCERRAR) {
            finalizar(quadrosDeSilencio - QUADROS_DE_CAUDA);
        } else if (quadrosDoSegmento >= maximoDeQuadros) {
            finalizar(0);
        }
    }

    private void guardarAntes(byte[] quadro) {
        anteriores.addLast(quadro);
        while (anteriores.size() > QUADROS_ANTES) {
            anteriores.removeFirst();
        }
    }

    /** @param quadrosAAparar quantos quadros de silêncio no fim do segmento serão cortados */
    private void finalizar(int quadrosAAparar) {
        byte[] bytes = segmento.toByteArray();
        int cortar = Math.max(0, quadrosAAparar) * bytesPorQuadro;
        int tamanho = Math.max(0, bytes.length - cortar);
        double segundos = tamanho / 2.0 / taxaHz;
        if (segundos >= SEGUNDOS_MINIMOS && quadrosComSom >= QUADROS_COM_SOM_MINIMOS) {
            byte[] pcm = new byte[tamanho];
            System.arraycopy(bytes, 0, pcm, 0, tamanho);
            long ms = (long) (bytes.length / 2.0 / taxaHz * 1000);
            saida.accept(new Trecho(pcm, taxaHz, Instant.now(clock).minusMillis(ms)));
        }
        segmento.reset();
        quadrosDoSegmento = 0;
        quadrosComSom = 0;
        quadrosDeSilencio = 0;
        falando = false;
    }
}
