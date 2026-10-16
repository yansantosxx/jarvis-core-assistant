package com.jarvis.infrastructure.provedor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.provedor.Disponibilidade;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

/**
 * Verificações rápidas de "a lâmpada pode ser acesa?": chave presente, serviço local no ar,
 * arquivos instalados. Fazem rede/disco, então rodam fora da thread da interface.
 */
public final class Sondas {

    private static final Duration TEMPO_LIMITE = Duration.ofSeconds(2);

    private Sondas() {
    }

    /** Opção de nuvem: basta a chave estar definida (não gasta nenhuma chamada paga). */
    public static Disponibilidade chave(String chave, String variavel) {
        return chave == null || chave.isBlank()
                ? Disponibilidade.indisponivel("defina a variável de ambiente " + variavel + " e reinicie o Jarvis")
                : Disponibilidade.ok();
    }

    /** A voz da ElevenLabs precisa de chave e do id da voz. */
    public static Disponibilidade chaveEVoz(String chave, String voiceId) {
        Disponibilidade c = chave(chave, "ELEVENLABS_API_KEY");
        if (!c.disponivel()) {
            return c;
        }
        return voiceId == null || voiceId.isBlank()
                ? Disponibilidade.indisponivel("defina a variável de ambiente ELEVENLABS_VOICE_ID e reinicie o Jarvis")
                : Disponibilidade.ok();
    }

    /** Arquivos locais (executável e voz do Piper). */
    public static Disponibilidade arquivos(String nomeDoItem, Path... caminhos) {
        for (Path caminho : caminhos) {
            if (!Files.isRegularFile(caminho)) {
                return Disponibilidade.indisponivel(nomeDoItem + " não encontrado em " + caminho
                        + " (veja 'Como instalar' no README)");
            }
        }
        return Disponibilidade.ok();
    }

    /** Qualquer resposta HTTP do endereço (mesmo 404) prova que o servidor está no ar. */
    public static Disponibilidade servidorNoAr(HttpClient http, String nome, String url, String comoIniciar) {
        try {
            http.send(HttpRequest.newBuilder(URI.create(url)).timeout(TEMPO_LIMITE).GET().build(),
                    HttpResponse.BodyHandlers.discarding());
            return Disponibilidade.ok();
        } catch (IOException e) {
            return Disponibilidade.indisponivel(nome + " não está rodando em " + url + " (" + comoIniciar + ")");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Disponibilidade.indisponivel("verificação interrompida");
        } catch (IllegalArgumentException e) {
            return Disponibilidade.indisponivel("endereço inválido: " + url);
        }
    }

    /** Raiz ({@code esquema://host:porta/}) de uma URL base como {@code http://127.0.0.1:8081/v1}. */
    public static String raizDe(String urlBase) {
        URI uri = URI.create(urlBase);
        return uri.getScheme() + "://" + uri.getAuthority() + "/";
    }

    /** Ollama no ar e com o modelo configurado já baixado ({@code GET /api/tags}). */
    public static Disponibilidade ollama(HttpClient http, ObjectMapper mapper, String urlBase, String modelo) {
        String base = urlBase.endsWith("/") ? urlBase.substring(0, urlBase.length() - 1) : urlBase;
        HttpResponse<String> resposta;
        try {
            resposta = http.send(HttpRequest.newBuilder(URI.create(base + "/api/tags")).timeout(TEMPO_LIMITE).GET().build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            return Disponibilidade.indisponivel("o Ollama não está rodando em " + base + " (abra o aplicativo Ollama)");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Disponibilidade.indisponivel("verificação interrompida");
        } catch (IllegalArgumentException e) {
            return Disponibilidade.indisponivel("endereço inválido: " + base);
        }
        if (resposta.statusCode() / 100 != 2) {
            return Disponibilidade.indisponivel("o Ollama respondeu HTTP " + resposta.statusCode());
        }
        try {
            JsonNode modelos = mapper.readTree(resposta.body()).path("models");
            for (JsonNode item : modelos) {
                if (mesmoModelo(item.path("name").asText(""), modelo)) {
                    return Disponibilidade.ok();
                }
            }
        } catch (IOException e) {
            return Disponibilidade.indisponivel("resposta inesperada do Ollama");
        }
        return Disponibilidade.indisponivel("o modelo '" + modelo + "' ainda não foi baixado (rode: ollama pull " + modelo + ")");
    }

    /** {@code llama3.1} sem etiqueta equivale a {@code llama3.1:latest}. */
    static boolean mesmoModelo(String instalado, String configurado) {
        if (instalado.equalsIgnoreCase(configurado)) {
            return true;
        }
        return !configurado.contains(":") && instalado.equalsIgnoreCase(configurado + ":latest");
    }
}
