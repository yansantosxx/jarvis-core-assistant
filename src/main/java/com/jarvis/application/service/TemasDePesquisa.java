package com.jarvis.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.jarvis.domain.texto.Textos;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Lembra, só no seu computador, as palavras das suas pesquisas na web (sem a frase inteira), para o resumo da manhã
 * trazer uma notícia do assunto que você mais pesquisa. Guarda as últimas {@value #MAXIMO} pesquisas.
 */
public class TemasDePesquisa {

    static final int MAXIMO = 300;
    private static final int DIAS = 30;
    /** Palavras que aparecem em toda pesquisa e não dizem o assunto. */
    private static final Set<String> GENERICAS = Set.of("hoje", "ontem", "amanha", "agora", "preco", "precos", "quanto", "custa", "melhor",
            "melhores", "noticia", "noticias", "ultima", "ultimas", "dia", "dias", "ano", "anos", "mes", "valor", "onde", "porque", "qual",
            "quais", "quando", "como", "fazer", "faz", "tem", "pesquisa", "google", "internet", "site", "resultado", "jogo", "proximo");

    private final Path arquivo;
    private final Clock relogio;
    private final ObjectMapper json = new ObjectMapper();

    public TemasDePesquisa(Path arquivo, Clock relogio) {
        this.arquivo = arquivo;
        this.relogio = relogio;
    }

    /** Anota as palavras de uma pesquisa (nunca lança exceção: é só uma lembrança). */
    public synchronized void anotar(String consulta) {
        List<String> palavras = significativas(consulta);
        if (palavras.isEmpty()) {
            return;
        }
        try {
            ArrayNode todas = carregar();
            var item = json.createObjectNode();
            item.put("quando", Instant.now(relogio).toString());
            item.set("palavras", json.valueToTree(palavras));
            todas.add(item);
            while (todas.size() > MAXIMO) {
                todas.remove(0);
            }
            Path pasta = arquivo.toAbsolutePath().getParent();
            if (pasta != null) {
                Files.createDirectories(pasta);
            }
            Files.writeString(arquivo, json.writeValueAsString(todas), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            // sem a lembrança, o resumo só fica sem notícia
        }
    }

    /** A palavra que mais apareceu nas pesquisas dos últimos 30 dias (pelo menos 2 vezes). */
    public synchronized Optional<String> maisPesquisado() {
        Instant desde = Instant.now(relogio).minus(DIAS, ChronoUnit.DAYS);
        Map<String, Integer> contagem = new HashMap<>();
        Map<String, Instant> ultima = new HashMap<>();
        for (JsonNode item : carregar()) {
            Instant quando;
            try {
                quando = Instant.parse(item.path("quando").asText());
            } catch (RuntimeException e) {
                continue;
            }
            if (quando.isBefore(desde)) {
                continue;
            }
            for (JsonNode p : item.path("palavras")) {
                contagem.merge(p.asText(), 1, Integer::sum);
                ultima.merge(p.asText(), quando, (a, b) -> a.isAfter(b) ? a : b);
            }
        }
        return contagem.entrySet().stream()
                .filter(e -> e.getValue() >= 2)
                .max(Map.Entry.<String, Integer>comparingByValue().thenComparing(e -> ultima.get(e.getKey())))
                .map(Map.Entry::getKey);
    }

    static List<String> significativas(String consulta) {
        Set<String> unicas = new LinkedHashSet<>();
        for (String p : Textos.normalizar(consulta).split(" ")) {
            if (p.length() >= 4 && !GENERICAS.contains(p) && !p.chars().allMatch(Character::isDigit)) {
                unicas.add(p);
            }
        }
        return new ArrayList<>(unicas);
    }

    private ArrayNode carregar() {
        try {
            if (Files.isRegularFile(arquivo)) {
                JsonNode n = json.readTree(Files.readString(arquivo, StandardCharsets.UTF_8));
                if (n instanceof ArrayNode a) {
                    return a;
                }
            }
        } catch (IOException | RuntimeException e) {
            // arquivo estragado: começa de novo
        }
        return json.createArrayNode();
    }
}
