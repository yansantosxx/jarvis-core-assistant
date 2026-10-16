package com.jarvis.infrastructure.provedor;

import com.jarvis.domain.provedor.SeletorDeProvedor;
import dev.langchain4j.model.chat.Capability;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.request.ChatRequestParameters;
import dev.langchain4j.model.chat.response.ChatResponse;

import java.util.Set;

/**
 * O "cérebro" do Jarvis. É o único {@link ChatModel} do contexto Spring, então o
 * {@code @AiService} do General o recebe automaticamente; a cada chamada ele repassa o pedido
 * ao modelo da lâmpada que estiver acesa (Ollama, Claude, Groq...).
 */
public class ChatModelSelecionavel implements ChatModel {

    private final SeletorDeProvedor<ChatModel> seletor;

    public ChatModelSelecionavel(SeletorDeProvedor<ChatModel> seletor) {
        this.seletor = seletor;
    }

    @Override
    public ChatResponse chat(ChatRequest requisicao) {
        return seletor.instanciaAtiva().chat(requisicao);
    }

    @Override
    public ChatRequestParameters defaultRequestParameters() {
        return seletor.instanciaAtiva().defaultRequestParameters();
    }

    @Override
    public Set<Capability> supportedCapabilities() {
        return seletor.instanciaAtiva().supportedCapabilities();
    }
}
