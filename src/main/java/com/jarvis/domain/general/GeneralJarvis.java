package com.jarvis.domain.general;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * O General Jarvis: orquestrador da hierarquia de agentes. O LangChain4j gera a implementação em
 * tempo de execução (ver {@code FabricaDeGeneraisLangChain}), com o modelo da lâmpada acesa, a
 * memória de conversa e as ferramentas dos Tenentes escolhidos para a mensagem.
 */
public interface GeneralJarvis {

    /**
     * @param mensagem o que o usuário disse
     * @param sistema  as instruções completas, montadas em Java por {@link MontadorDePrompt} só com as regras
     *                 e o contexto que esta mensagem exige (ficam curtas para o modelo local não se perder)
     */
    @SystemMessage("{{sistema}}")
    String conversar(@UserMessage String mensagem, @V("sistema") String sistema);
}
