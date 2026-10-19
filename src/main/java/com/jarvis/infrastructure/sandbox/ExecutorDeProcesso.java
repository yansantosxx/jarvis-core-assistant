package com.jarvis.infrastructure.sandbox;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Roda um comando do sistema (sem shell no meio) e devolve o que ele escreveu. Separado para os testes não precisarem de Docker. */
public interface ExecutorDeProcesso {

    /**
     * @param saida    stdout e stderr juntos, já cortados no limite
     * @param estouroDeTempo true se o processo foi morto por passar do prazo
     */
    record Resultado(int codigo, String saida, boolean estouroDeTempo) {
    }

    Resultado executar(List<String> comando, String entrada, Duration prazo) throws IOException;

    /** Implementação real: {@link ProcessBuilder} direto, sem passar por cmd/sh, então nada do que o modelo escrever vira comando do computador. */
    static ExecutorDeProcesso padrao(int maximoDeCaracteres) {
        return (comando, entrada, prazo) -> {
            ProcessBuilder pb = new ProcessBuilder(comando).redirectErrorStream(true);
            Process p = pb.start();
            Thread escritor = new Thread(() -> {
                try (var out = p.getOutputStream()) {
                    if (entrada != null) {
                        out.write(entrada.getBytes(StandardCharsets.UTF_8));
                    }
                } catch (IOException ignorado) {
                    // o processo pode fechar a entrada antes de ler tudo
                }
            }, "jarvis-sandbox-entrada");
            escritor.setDaemon(true);
            escritor.start();

            StringBuilder saida = new StringBuilder();
            Thread leitor = new Thread(() -> {
                try (InputStream in = p.getInputStream()) {
                    byte[] buffer = new byte[4096];
                    int n;
                    while ((n = in.read(buffer)) > 0) {
                        if (saida.length() < maximoDeCaracteres) {
                            saida.append(new String(buffer, 0, n, StandardCharsets.UTF_8));
                        }
                    }
                } catch (IOException ignorado) {
                    // o processo terminou ou foi morto
                }
            }, "jarvis-sandbox-saida");
            leitor.setDaemon(true);
            leitor.start();

            try {
                boolean terminou = p.waitFor(prazo.toMillis(), TimeUnit.MILLISECONDS);
                if (!terminou) {
                    p.destroyForcibly();
                    p.waitFor(2, TimeUnit.SECONDS);
                }
                leitor.join(1000);
                synchronized (saida) {
                    String texto = saida.length() > maximoDeCaracteres ? saida.substring(0, maximoDeCaracteres) : saida.toString();
                    return new Resultado(terminou ? p.exitValue() : -1, texto, !terminou);
                }
            } catch (InterruptedException e) {
                p.destroyForcibly();
                Thread.currentThread().interrupt();
                throw new IOException("Execução interrompida.", e);
            }
        };
    }
}
