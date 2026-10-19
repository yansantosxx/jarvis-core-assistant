package com.jarvis.domain.ambiente;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chamar o Jarvis pela voz, de mãos livres, com a escuta ambiente ligada: quando uma fala
 * começa com "Jarvis", abre uma janela de fala; tudo o que você disser em seguida entra no pedido
 * e, depois de alguns segundos sem você falar (3 por padrão), o pedido é enviado.
 *
 * <p>Fala sem "Jarvis" fora da janela é ignorada aqui (a escuta ambiente continua cuidando dela).
 */
public class ComandoPorVoz {

    /** Quem reage à janela de fala (a interface). Chamado em threads de fundo. */
    public interface Ouvinte {
        /** Ouviu "Jarvis": a janela de fala está aberta. */
        void janelaAberta();

        /** A janela fechou sem pedido (você chamou e não disse nada). */
        void janelaFechadaSemPedido();

        /** O pedido completo, depois do silêncio. */
        void enviar(String pedido);
    }

    private static final Logger log = LoggerFactory.getLogger(ComandoPorVoz.class);

    private static final Pattern CHAMADA = Pattern.compile(
            "(?iu)^\\s*(?:(?:ei|oi|olá|ola|e\\s+aí|e\\s+ai)[\\s,]+)?jarvis(?![\\p{L}])[\\s,.!?:;\\-–]*");
    private static final Duration ESPERA_SE_NADA_FOI_DITO = Duration.ofSeconds(8);
    /** Mesmo com barulho ou conversa ao fundo, o pedido sai no máximo depois disto. */
    private static final Duration MAXIMO_DA_JANELA = Duration.ofSeconds(25);
    private static final Pattern SEM_FALA = Pattern.compile("\\[[^\\]]*]|\\([^)]*\\)|[♪♫*]+");
    private static final Duration FOLGA_MINIMA = Duration.ofMillis(300);
    private static final Duration REVERIFICAR = Duration.ofMillis(100);

    private final ScheduledExecutorService agendador;
    private final Clock clock;
    private final Duration silencio;

    private Ouvinte ouvinte;
    private boolean aberta;
    private final StringBuilder pedido = new StringBuilder();
    private ScheduledFuture<?> prazo;
    private Instant fimDaUltimaFala = Instant.EPOCH;
    private Instant abertaEm = Instant.EPOCH;
    private int transcricoesEmAndamento;

    public ComandoPorVoz(ScheduledExecutorService agendador, Clock clock, Duration silencio) {
        this.agendador = agendador;
        this.clock = clock;
        this.silencio = silencio;
    }

    public synchronized void ouvir(Ouvinte novo) {
        this.ouvinte = novo;
    }

    public synchronized boolean janelaAberta() {
        return aberta;
    }

    /** Marca que uma fala está sendo transcrita: o prazo não vence enquanto houver alguma. */
    public synchronized void transcricaoIniciada() {
        transcricoesEmAndamento++;
    }

    public synchronized void transcricaoTerminada() {
        transcricoesEmAndamento = Math.max(0, transcricoesEmAndamento - 1);
    }

    /**
     * Recebe o texto de uma fala sua (ou de voz indeterminada) e o instante em que ela terminou.
     *
     * @return {@code true} se a fala fez parte de um pedido ao Jarvis
     */
    public synchronized boolean aoTexto(String texto, Instant fimDaFala) {
        if (texto == null || texto.isBlank()) {
            return false;
        }
        // o Whisper escreve ruído como "[Som de futebol]" ou "(música)": isso não é fala e não estende o pedido
        texto = SEM_FALA.matcher(texto).replaceAll(" ").replaceAll("\\s+", " ").strip();
        if (texto.length() < 2 || !texto.matches(".*\\p{L}.*")) {
            return false;
        }
        Matcher chamada = CHAMADA.matcher(texto);
        boolean chamou = chamada.find();
        if (!aberta && !chamou) {
            return false;
        }
        String conteudo = chamou ? texto.substring(chamada.end()).strip() : texto.strip();
        if (!aberta) {
            aberta = true;
            abertaEm = Instant.now(clock);
            pedido.setLength(0);
            avisar(Ouvinte::janelaAberta);
        }
        if (!conteudo.isEmpty()) {
            if (pedido.length() > 0) {
                pedido.append(' ');
            }
            pedido.append(conteudo);
        }
        fimDaUltimaFala = fimDaFala;
        agendar();
        return true;
    }

    /** Fecha a janela sem enviar nada. */
    public synchronized void cancelar() {
        fechar();
    }

    // --- Prazo ----------------------------------------------------------------------------

    private void agendar() {
        if (prazo != null) {
            prazo.cancel(false);
        }
        Duration espera = pedido.length() == 0 ? ESPERA_SE_NADA_FOI_DITO : silencio;
        Instant vence = fimDaUltimaFala.plus(espera);
        Instant limite = abertaEm.plus(MAXIMO_DA_JANELA);
        if (vence.isAfter(limite)) {
            vence = limite;
        }
        Duration falta = Duration.between(Instant.now(clock), vence);
        if (falta.compareTo(FOLGA_MINIMA) < 0) {
            falta = FOLGA_MINIMA;
        }
        try {
            prazo = agendador.schedule(this::vencer, falta.toMillis() + 30, TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException e) {
            log.debug("Agendador de voz encerrado; janela de fala fechada.");
            fechar();
        }
    }

    private void vencer() {
        Ouvinte alvo;
        String texto;
        synchronized (this) {
            if (!aberta) {
                return;
            }
            boolean estourou = !Instant.now(clock).isBefore(abertaEm.plus(MAXIMO_DA_JANELA));
            if (!estourou && (transcricoesEmAndamento > 0 || Instant.now(clock).isBefore(fimDaUltimaFala.plus(pedido.length() == 0 ? ESPERA_SE_NADA_FOI_DITO : silencio)))) {
                // ainda tem fala sendo transcrita (ou o relógio ainda não chegou): olha de novo daqui a pouco
                try {
                    prazo = agendador.schedule(this::vencer, REVERIFICAR.toMillis(), TimeUnit.MILLISECONDS);
                } catch (RejectedExecutionException e) {
                    fechar();
                }
                return;
            }
            texto = pedido.toString().strip();
            alvo = ouvinte;
            fechar();
        }
        if (alvo == null) {
            return;
        }
        try {
            if (texto.isEmpty()) {
                alvo.janelaFechadaSemPedido();
            } else {
                alvo.enviar(texto);
            }
        } catch (RuntimeException e) {
            log.warn("Falha ao entregar o pedido por voz: {}", e.getMessage());
        }
    }

    private void fechar() {
        aberta = false;
        pedido.setLength(0);
        if (prazo != null) {
            prazo.cancel(false);
            prazo = null;
        }
    }

    private void avisar(Consumer<Ouvinte> acao) {
        Ouvinte alvo = ouvinte;
        if (alvo == null) {
            return;
        }
        try {
            acao.accept(alvo);
        } catch (RuntimeException e) {
            log.warn("Falha ao avisar a interface: {}", e.getMessage());
        }
    }
}
