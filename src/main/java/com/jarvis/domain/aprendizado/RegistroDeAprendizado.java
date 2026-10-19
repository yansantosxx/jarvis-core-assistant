package com.jarvis.domain.aprendizado;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Anota, só no seu computador, cada vez que o Jarvis aprende algo ou falha: uma linha "momento TAB evento" por ocorrência.
 * Não guarda o conteúdo (nem o que você disse), só que aconteceu; é daqui que sai a análise do aprendizado.
 */
public class RegistroDeAprendizado implements Aprendizado {

    private static final Logger log = LoggerFactory.getLogger(RegistroDeAprendizado.class);
    private static final int MAXIMO_NA_MEMORIA = 200_000;

    public record Registro(Instant quando, Evento evento) {
    }

    private final Path arquivo;
    private final Clock relogio;
    private final List<Registro> registros = new ArrayList<>();

    public RegistroDeAprendizado(Path arquivo, Clock relogio) {
        this.arquivo = arquivo;
        this.relogio = relogio;
        carregar();
    }

    @Override
    public synchronized void ocorreu(Evento evento) {
        Registro r = new Registro(Instant.now(relogio), evento);
        registros.add(r);
        if (registros.size() > MAXIMO_NA_MEMORIA) {
            registros.subList(0, registros.size() - MAXIMO_NA_MEMORIA).clear();
        }
        try {
            Path pasta = arquivo.toAbsolutePath().getParent();
            if (pasta != null) {
                Files.createDirectories(pasta);
            }
            Files.writeString(arquivo, r.quando() + "\t" + evento.name() + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException | RuntimeException e) {
            log.warn("Não consegui anotar o evento de aprendizado: {}", e.getMessage());
        }
    }

    public synchronized List<Registro> todos() {
        return List.copyOf(registros);
    }

    private void carregar() {
        try {
            if (!Files.isRegularFile(arquivo)) {
                return;
            }
            for (String linha : Files.readAllLines(arquivo, StandardCharsets.UTF_8)) {
                String[] p = linha.split("\t");
                if (p.length == 2) {
                    try {
                        registros.add(new Registro(Instant.parse(p[0]), Evento.valueOf(p[1])));
                    } catch (RuntimeException ignorada) {
                        // linha estragada: segue
                    }
                }
            }
        } catch (IOException e) {
            log.warn("Não consegui ler {}: {}", arquivo, e.getMessage());
        }
    }
}
