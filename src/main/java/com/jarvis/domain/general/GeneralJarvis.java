package com.jarvis.domain.general;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.spring.AiService;

/**
 * O General Jarvis: orquestrador da hierarquia de agentes. O LangChain4j gera a implementação
 * em tempo de execução, injeta o modelo Claude, a memória de conversa e as ferramentas dos
 * Tenentes (GitHub, Agenda e Demandas), que ficam em {@code infrastructure.tool}.
 */
@AiService
public interface GeneralJarvis {

    @SystemMessage(fromResource = "prompts/general-jarvis.txt")
    String conversar(@UserMessage String mensagem);
}
