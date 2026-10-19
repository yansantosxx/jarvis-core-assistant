package com.jarvis.infrastructure.general;

import com.jarvis.domain.general.FabricaDeGenerais;
import com.jarvis.domain.general.GeneralJarvis;
import com.jarvis.domain.general.Grupo;
import com.jarvis.infrastructure.mcp.PorteiroMcp;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.tool.ToolArgumentsErrorHandler;
import dev.langchain4j.service.tool.ToolExecutionErrorHandler;
import dev.langchain4j.service.tool.ToolProvider;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Cria (e guarda) um General para cada combinação de grupos de ferramentas. O modelo e a memória
 * da conversa são os mesmos em todos, então a conversa continua de onde parou mesmo quando a
 * próxima mensagem usa outros Tenentes.
 */
public class FabricaDeGeneraisLangChain implements FabricaDeGenerais {

    private final ChatModel modelo;
    private final ChatMemory memoria;
    private final Map<Grupo, Object> ferramentas;
    private final Supplier<ToolProvider> externas;
    private final Map<Set<Grupo>, GeneralJarvis> guardados = new HashMap<>();

    public FabricaDeGeneraisLangChain(ChatModel modelo, ChatMemory memoria, Map<Grupo, Object> ferramentas) {
        this(modelo, memoria, ferramentas, null);
    }

    /** {@code externas} entrega as ferramentas das pontes MCP; só é consultado quando o grupo EXTERNO é pedido. */
    public FabricaDeGeneraisLangChain(ChatModel modelo, ChatMemory memoria, Map<Grupo, Object> ferramentas,
                                      Supplier<ToolProvider> externas) {
        this.modelo = modelo;
        this.memoria = memoria;
        this.ferramentas = new EnumMap<>(Grupo.class);
        this.ferramentas.putAll(ferramentas);
        this.externas = externas;
    }

    @Override
    public synchronized GeneralJarvis para(Set<Grupo> grupos) {
        Set<Grupo> chave = grupos.isEmpty() ? EnumSet.noneOf(Grupo.class) : EnumSet.copyOf(grupos);
        return guardados.computeIfAbsent(chave, this::criar);
    }

    private GeneralJarvis criar(Set<Grupo> grupos) {
        AiServices<GeneralJarvis> construtor = AiServices.builder(GeneralJarvis.class)
                .chatModel(modelo)
                .chatMemory(memoria)
                // 100 (o padrão) deixava o modelo local girando por minutos; 12 sobra para qualquer pedido real
                .maxSequentialToolsInvocations(12)
                // argumento errado de uma ferramenta volta ao modelo para ele corrigir e tentar de novo (antes derrubava a resposta inteira)
                .toolArgumentsErrorHandler(ToolArgumentsErrorHandler.sendExceptionMessageToLlm())
                // erro de execução continua indo ao modelo, que o explica com honestidade (comportamento de antes, agora explícito)
                .toolExecutionErrorHandler(ToolExecutionErrorHandler.sendExceptionMessageToLlm());
        List<Object> beans = ferramentasDe(grupos);
        if (grupos.contains(Grupo.EXTERNO)) {
            // cada ferramenta externa passa pelo porteiro: leitura contamina a mensagem, ação numa mensagem contaminada é barrada
            construtor.toolProvider(PorteiroMcp.embrulhar(externas.get()));
        }
        if (!beans.isEmpty()) {
            construtor.tools(beans.toArray());
        }
        return construtor.build();
    }

    /** Os objetos de ferramentas (@Tool) dos grupos pedidos, na ordem dos grupos; EXTERNO vem do provedor MCP, não daqui. */
    List<Object> ferramentasDe(Set<Grupo> grupos) {
        List<Object> beans = new ArrayList<>();
        for (Grupo g : grupos) {
            if (g == Grupo.EXTERNO) {
                if (externas == null) {
                    throw new IllegalStateException("Não há pontes MCP configuradas para o grupo EXTERNO.");
                }
                continue;
            }
            Object bean = ferramentas.get(g);
            if (bean == null) {
                throw new IllegalStateException("Não há Tenente configurado para o grupo " + g + ".");
            }
            beans.add(bean);
        }
        return beans;
    }
}
