package com.jarvis.domain.general;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import dev.langchain4j.service.spring.AiService;

/**
 * O General Jarvis: orquestrador da hierarquia de agentes. O LangChain4j gera a implementação
 * em tempo de execução, injeta o modelo Claude, a memória de conversa e as ferramentas dos
 * Tenentes (GitHub, Agenda e Demandas), que ficam em {@code infrastructure.tool}.
 */
@AiService
public interface GeneralJarvis {

    @SystemMessage(fromResource = "prompts/general-jarvis.txt")
    /**
     * @param perfil   o que o Jarvis sabe sobre o usuário (memória de longo prazo)
     * @param contexto trechos dos documentos do usuário relevantes para a mensagem (RAG), ou "(nenhum)"
     * @param pessoas  as pessoas ao redor do usuário e o arquétipo dele (ou aviso de que estão ocultas)
     * @param rotinas  ciclos do dia a dia captados pela escuta ambiente
     * @param perguntas perguntas que o Jarvis pode fazer agora para conhecer melhor o usuário e quem o cerca
     */
    String conversar(@UserMessage String mensagem, @V("perfil") String perfil, @V("contexto") String contexto,
                     @V("pessoas") String pessoas, @V("rotinas") String rotinas, @V("perguntas") String perguntas);
}
