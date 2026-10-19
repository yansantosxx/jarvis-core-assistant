package com.jarvis.infrastructure.voice.audio;

import com.jarvis.domain.voice.AtenuadorDeVolume;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Atenuação por programa no Windows. Mantém UM processo auxiliar (PowerShell com o script
 * {@code scripts/volume-apps.ps1}, que fala com a Core Audio API) e manda comandos de uma linha
 * por ele: {@code ABAIXAR <fator> <pid>}, {@code RESTAURAR} e {@code SAIR}. O processo sobe só
 * na primeira vez que for preciso e o Jarvis nunca espera por ele (executor próprio).
 *
 * <p>Salvaguarda: se o Jarvis esquecer de restaurar (erro, travamento), um temporizador restaura
 * sozinho após {@code limiteSegundos}. Se o Jarvis fechar, o script percebe o fim da entrada e
 * restaura antes de sair.
 */
public class AtenuadorDeVolumeWindows implements AtenuadorDeVolume, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(AtenuadorDeVolumeWindows.class);

    private final List<String> comando;
    private final double fator;
    private final long limiteSegundos;
    private final long meuPid;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "jarvis-atenuador");
        t.setDaemon(true);
        return t;
    });
    private final ScheduledExecutorService relogio = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "jarvis-atenuador-limite");
        t.setDaemon(true);
        return t;
    });

    // só mexidos dentro do executor (uma thread)
    private Process processo;
    private BufferedWriter entrada;
    private boolean abaixado;
    private ScheduledFuture<?> trava;

    public AtenuadorDeVolumeWindows(List<String> comando, double fator, long limiteSegundos) {
        if (comando == null || comando.isEmpty()) {
            throw new IllegalArgumentException("Comando do atenuador vazio.");
        }
        if (fator < 0 || fator > 1) {
            throw new IllegalArgumentException("O nível de atenuação deve estar entre 0 e 1.");
        }
        this.comando = List.copyOf(comando);
        this.fator = fator;
        this.limiteSegundos = Math.max(5, limiteSegundos);
        this.meuPid = ProcessHandle.current().pid();
    }

    /** Comando padrão: PowerShell sem perfil executando o script indicado. */
    public static List<String> comandoPadrao(String script) {
        return List.of("powershell", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File", script);
    }

    @Override
    public void abaixar() {
        executar(() -> {
            if (abaixado) {
                return;
            }
            enviar(String.format(Locale.ROOT, "ABAIXAR %.2f %d", fator, meuPid));
            abaixado = true;
            trava = relogio.schedule(this::restaurar, limiteSegundos, TimeUnit.SECONDS);
        });
    }

    @Override
    public void restaurar() {
        executar(() -> {
            if (trava != null) {
                trava.cancel(false);
                trava = null;
            }
            if (!abaixado) {
                return;
            }
            abaixado = false;
            enviar("RESTAURAR");
        });
    }

    @Override
    public void close() {
        try {
            executor.submit(() -> {
                if (abaixado) {
                    enviar("RESTAURAR");
                    abaixado = false;
                }
                enviar("SAIR");
                if (processo != null) {
                    try {
                        entrada.close(); // fim da entrada: o script restaura e sai sozinho
                        if (!processo.waitFor(2, TimeUnit.SECONDS)) {
                            processo.destroy();
                        }
                    } catch (IOException | InterruptedException e) {
                        processo.destroy();
                    }
                }
                return null;
            }).get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.debug("Encerrando o atenuador: {}", e.getMessage());
        } finally {
            executor.shutdown();
            relogio.shutdownNow();
        }
    }

    private void executar(Runnable tarefa) {
        try {
            executor.execute(() -> {
                try {
                    tarefa.run();
                } catch (RuntimeException e) {
                    log.warn("Atenuação de volume falhou: {}", e.getMessage());
                }
            });
        } catch (RejectedExecutionException e) {
            log.debug("Atenuador já encerrado.");
        }
    }

    private void enviar(String linha) {
        try {
            garantirProcesso();
            entrada.write(linha);
            entrada.newLine();
            entrada.flush();
        } catch (IOException e) {
            log.warn("Não consegui falar com o atenuador de volume ({}). Tento de novo na próxima vez.", e.getMessage());
            descartarProcesso();
        }
    }

    private void garantirProcesso() throws IOException {
        if (processo != null && processo.isAlive()) {
            return;
        }
        ProcessBuilder pb = new ProcessBuilder(comando);
        pb.redirectErrorStream(true);
        pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        processo = pb.start();
        entrada = new BufferedWriter(new OutputStreamWriter(processo.getOutputStream(), StandardCharsets.UTF_8));
        log.info("Atenuador de volume iniciado.");
    }

    private void descartarProcesso() {
        if (processo != null) {
            processo.destroy();
        }
        processo = null;
        entrada = null;
        abaixado = false;
    }
}
