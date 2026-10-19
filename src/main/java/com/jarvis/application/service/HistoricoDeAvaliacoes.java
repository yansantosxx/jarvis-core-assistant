package com.jarvis.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jarvis.domain.avaliacao.Resultado;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

/** Guarda, só no seu computador, a nota de cada rodada (uma linha JSON por rodada), para comparar com as anteriores. */
public class HistoricoDeAvaliacoes {

    /** O que se guarda de cada rodada. */
    public record Linha(String quando, String modelo, int versao, double nota, int acertos, int total) {
    }

    private final Path arquivo;
    private final ObjectMapper json = new ObjectMapper();

    public HistoricoDeAvaliacoes(Path arquivo) {
        this.arquivo = arquivo;
    }

    public synchronized void guardar(Resultado r) {
        ObjectNode n = json.createObjectNode();
        n.put("quando", r.quando().toString());
        n.put("modelo", r.modelo());
        n.put("versao", r.versao());
        n.put("nota", Math.round(r.nota() * 10) / 10.0);
        n.put("acertos", r.acertos());
        n.put("total", r.total());
        ObjectNode cat = n.putObject("categorias");
        r.porCategoria().forEach((c, v) -> cat.put(c.name(), v));
        n.put("rotas", r.rotasAcertadas() + "/" + r.rotasTotal());
        try {
            Path pasta = arquivo.toAbsolutePath().getParent();
            if (pasta != null) {
                Files.createDirectories(pasta);
            }
            Files.writeString(arquivo, n.toString() + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new IllegalStateException("Não consegui guardar o resultado do teste em " + arquivo + ": " + e.getMessage(), e);
        }
    }

    /** Todas as rodadas, da mais antiga para a mais nova; linhas estragadas são ignoradas. */
    public synchronized List<Linha> todas() {
        List<Linha> r = new ArrayList<>();
        if (!Files.isRegularFile(arquivo)) {
            return r;
        }
        try {
            for (String linha : Files.readAllLines(arquivo, StandardCharsets.UTF_8)) {
                if (linha.isBlank()) {
                    continue;
                }
                try {
                    JsonNode n = json.readTree(linha);
                    r.add(new Linha(n.path("quando").asText(), n.path("modelo").asText(), n.path("versao").asInt(),
                            n.path("nota").asDouble(), n.path("acertos").asInt(), n.path("total").asInt()));
                } catch (IOException ignorada) {
                    // linha estragada: segue
                }
            }
        } catch (IOException e) {
            return r;
        }
        return r;
    }
}
