package com.jarvis.domain.impedimento;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Transforma uma exceção técnica numa explicação honesta em português: o que aconteceu e o que o
 * usuário pode fazer. É assim que o Jarvis responde quando não consegue, em vez de mostrar um
 * erro cru ou fingir que deu certo.
 */
public final class ExplicadorDeFalhas {

    public record Explicacao(String texto, String motivo, String proximoPasso) {
    }

    private static final Pattern MODELO_NAO_ENCONTRADO = Pattern.compile("model\\s+['\"]?([\\w.:/-]+)['\"]?[^\\n]{0,40}not found");

    private ExplicadorDeFalhas() {
    }

    public static Explicacao explicar(Throwable erro) {
        String tudo = descricaoCompleta(erro).toLowerCase(Locale.ROOT);
        String cru = descricaoCompleta(erro);

        if (tudo.contains("tool calling round trips") || tudo.contains("maxtoolcallingroundtrips")) {
            return montar("O modelo entrou em um laço: ficou chamando ferramentas sem chegar a uma resposta.",
                    "Tente pedir de outro jeito, em uma frase só e com os dados completos. Se repetir, o modelo local é pequeno demais para esse pedido; mande a frase exata que usou para eu ajustar as instruções.");
        }
        if (tudo.contains("does not support tools") || tudo.contains("doesn't support tools")) {
            return montar("O modelo que está aceso não aceita ferramentas (tools), então não consigo agir por ele.",
                    "Troque o modelo do Ollama por um que aceite ferramentas, como llama3.1:8b ou qwen2.5:7b (variável JARVIS_OLLAMA_MODEL).");
        }
        Matcher modelo = MODELO_NAO_ENCONTRADO.matcher(cru);
        if (modelo.find() || (tudo.contains("not found") && tudo.contains("model"))) {
            String nome = modelo.reset().find() ? modelo.group(1) : "configurado";
            return montar("O modelo " + nome + " não está baixado no Ollama.",
                    "Abra um terminal e rode: ollama pull " + ("configurado".equals(nome) ? "<nome do modelo>" : nome));
        }
        if (tudo.contains("connection refused") || tudo.contains("connectexception") || tudo.contains("failed to connect")
                || tudo.contains("no route to host") || tudo.contains("unresolved address") || tudo.contains("unknownhostexception")) {
            if (tudo.contains("11434") || tudo.contains("ollama")) {
                return montar("Não consegui falar com o Ollama: ele não está rodando.",
                        "Abra o aplicativo Ollama (fica na bandeja do Windows) e peça de novo.");
            }
            return montar("Um serviço de que eu preciso não respondeu (conexão recusada ou sem rede).",
                    "Confira se o serviço está aberto e se há internet; o endereço aparece no log.");
        }
        if (tudo.contains("timeout") || tudo.contains("timed out")) {
            return montar("O modelo demorou mais do que o tempo limite para responder.",
                    "No primeiro uso o Ollama carrega o modelo na placa de vídeo e demora; tente de novo. Se repetir, aumente jarvis.cerebro.ollama.timeout-segundos ou use um modelo menor.");
        }
        if (tudo.contains("401") || tudo.contains("403") || tudo.contains("unauthorized") || tudo.contains("invalid x-api-key")
                || tudo.contains("invalid api key") || tudo.contains("authentication")) {
            return montar("O provedor recusou a minha chave de API.",
                    "Confira a variável de ambiente da chave do provedor que está aceso (ANTHROPIC_API_KEY ou GROQ_API_KEY) ou volte para o Ollama, que é grátis.");
        }
        if (tudo.contains("429") || tudo.contains("rate limit") || tudo.contains("quota") || tudo.contains("credit balance")
                || tudo.contains("insufficient")) {
            return montar("O provedor recusou por limite de uso ou falta de saldo.",
                    "Volte para o Ollama (lâmpada local, grátis) ou espere o limite renovar.");
        }
        if (tudo.contains("context length") || tudo.contains("context_length") || tudo.contains("too many tokens")
                || tudo.contains("maximum context") || tudo.contains("prompt is too long")) {
            return montar("A conversa ficou grande demais para a janela do modelo.",
                    "Reinicie o Jarvis para limpar o histórico da conversa ou aumente jarvis.cerebro.ollama.contexto.");
        }
        return montar("Deu um erro inesperado que eu não sei explicar melhor: " + resumo(erro) + ".",
                "O detalhe técnico está no log do Jarvis (logs/ ou o console). Se repetir, me mande essa mensagem para eu tratar esse caso.");
    }

    private static Explicacao montar(String motivo, String proximoPasso) {
        return new Explicacao("Não consegui responder. " + motivo + " " + proximoPasso, motivo, proximoPasso);
    }

    private static String resumo(Throwable erro) {
        Throwable causa = erro;
        while (causa.getCause() != null && causa.getCause() != causa) {
            causa = causa.getCause();
        }
        String msg = causa.getMessage() == null ? "" : ": " + causa.getMessage();
        String texto = causa.getClass().getSimpleName() + msg;
        return texto.length() > 160 ? texto.substring(0, 159) + "…" : texto;
    }

    private static String descricaoCompleta(Throwable erro) {
        StringBuilder sb = new StringBuilder();
        Throwable atual = erro;
        int guarda = 0;
        while (atual != null && guarda++ < 10) {
            sb.append(atual.getClass().getName()).append(' ').append(atual.getMessage() == null ? "" : atual.getMessage()).append('\n');
            atual = atual.getCause() == atual ? null : atual.getCause();
        }
        return sb.toString();
    }
}
