package com.jarvis.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Guarda, só no seu computador, as conversas que VOCÊ aprovou ("essa resposta foi boa") ou corrigiu ("o certo era: ...")
 * para um ajuste fino futuro do modelo. Nada é guardado sem você mandar, porque treinar com as respostas erradas do
 * próprio modelo só as reforçaria. Uma linha JSON por exemplo, no formato de conversa ({@code messages}).
 */
@Component
public class ExemplosDeTreino {

    /** Quantos exemplos bons fazem o primeiro ajuste fino valer a pena (o mesmo número que treino/preparar.py recomenda). */
    public static final int MINIMO_PARA_TREINAR = 200;
    private static final int MINIMO_NA_PERGUNTA = 4;
    private static final int MAXIMO_DE_CARACTERES = 4000;

    private final Path arquivo;
    private final ObjectMapper json = new ObjectMapper();

    public ExemplosDeTreino(@Value("${jarvis.treino.arquivo:data/privado/treino.jsonl}") String arquivo) {
        this.arquivo = Path.of(arquivo);
    }

    /** @param origem "boa" (você aprovou a resposta do modelo) ou "corrigida" (você ditou a resposta certa) */
    public synchronized int guardar(String pergunta, String resposta, List<String> grupos, String origem) {
        String p = limpo(pergunta);
        String r = limpo(resposta);
        if (p.length() < MINIMO_NA_PERGUNTA || r.isEmpty()) {   // a resposta certa pode ser curta: "391"
            throw new IllegalArgumentException("A pergunta ou a resposta está curta demais para servir de exemplo.");
        }
        Path destino = arquivo;
        Map<String, Object> linha = new LinkedHashMap<>();
        linha.put("messages", List.of(Map.of("role", "user", "content", p), Map.of("role", "assistant", "content", r)));
        linha.put("grupos", grupos == null ? List.of() : grupos);
        linha.put("origem", origem);
        linha.put("quando", Instant.now().toString());
        try {
            Path pasta = destino.toAbsolutePath().getParent();
            if (pasta != null) {
                Files.createDirectories(pasta);
            }
            Files.writeString(destino, json.writeValueAsString(linha) + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new IllegalStateException("Não consegui gravar o exemplo em " + arquivo + ": " + e.getMessage(), e);
        }
        return contar(destino);
    }

    public synchronized int quantos() {
        return contar(arquivo);
    }

    private int contar(Path arquivo) {
        try {
            if (!Files.isRegularFile(arquivo)) {
                return 0;
            }
            try (var linhas = Files.lines(arquivo, StandardCharsets.UTF_8)) {
                return (int) linhas.filter(l -> !l.isBlank()).count();
            }
        } catch (IOException e) {
            return 0;
        }
    }

    /** Tira a linha "Fontes: ..." que o chat acrescenta e limita o tamanho. */
    static String limpo(String texto) {
        if (texto == null) {
            return "";
        }
        String t = texto.replaceAll("(?im)^\\s*Fontes?:.*$", "").strip();
        return t.length() > MAXIMO_DE_CARACTERES ? t.substring(0, MAXIMO_DE_CARACTERES) : t;
    }
}
