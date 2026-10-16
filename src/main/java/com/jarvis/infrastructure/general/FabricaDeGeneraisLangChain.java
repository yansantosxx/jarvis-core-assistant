package com.jarvis.infrastructure.general;

import com.jarvis.domain.general.FabricaDeGenerais;
import com.jarvis.domain.general.GeneralJarvis;
import com.jarvis.domain.general.Grupo;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Cria (e guarda) um General para cada combinação de grupos de ferramentas. O modelo e a memória
 * da conversa são os mesmos em todos, então a conversa continua de onde parou mesmo quando a
 * próxima mensagem usa outros Tenentes.
 */
public class FabricaDeGeneraisLangChain implements FabricaDeGenerais {

    private final ChatModel modelo;
    private final ChatMemory memoria;
    private final Map<Grupo, Object> ferramentas;
    private final Map<Set<Grupo>, GeneralJarvis> guardados = new java.util.HashMap<>();

    public FabricaDeGeneraisLangChain(ChatModel modelo, ChatMemory memoria, Map<Grupo, Object> ferramentas) {
        this.modelo = modelo;
        this.memoria = memoria;
        this.ferramentas = new EnumMap<>(ferramentas);
    }

    @Override
    public synchronized GeneralJarvis para(Set<Grupo> grupos) {
        Set<Grupo> chave = grupos.isEmpty() ? EnumSet.noneOf(Grupo.class) : EnumSet.copyOf(grupos);
        return guardados.computeIfAbsent(chave, this::criar);
    }

    private GeneralJarvis criar(Set<Grupo> grupos) {
        AiServices<GeneralJarvis> construtor = AiServices.builder(GeneralJarvis.class)
                .chatModel(modelo)
                .chatMemory(memoria);
        List<Object> beans = new ArrayList<>();
        for (Grupo g : grupos) {
            Object bean = ferramentas.get(g);
            if (bean == null) {
                throw new IllegalStateException("Não há Tenente configurado para o grupo " + g + ".");
            }
            beans.add(bean);
        }
        if (!beans.isEmpty()) {
            construtor.tools(beans.toArray());
        }
        return construtor.build();
    }
}
