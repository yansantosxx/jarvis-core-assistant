package com.jarvis.infrastructure.tool;

import com.jarvis.application.service.PainelDeAprendizado;
import com.jarvis.domain.aprendizado.AnaliseDeAprendizado;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.util.Locale;

import static com.jarvis.infrastructure.tool.ToolSupport.executar;

/** Tenente Análise: mede quanto o Jarvis está aprendendo e diz se vale a pena continuar o treinamento. */
@Component
public class TenenteAnaliseTools {

    private final PainelDeAprendizado painel;

    public TenenteAnaliseTools(PainelDeAprendizado painel) {
        this.painel = painel;
    }

    @Tool("Relatório de quanto o Jarvis aprendeu, em pontos, comparado com os períodos anteriores.")
    public String relatorioDeAprendizado(@P("'10 minutos', 'hora' ou 'dia'; vazio = visão geral das três") String janela) {
        return executar("relatorioDeAprendizado", () -> {
            String j = janela == null ? "" : janela.toLowerCase(Locale.ROOT);
            if (j.contains("min")) {
                return painel.relatorio(AnaliseDeAprendizado.Janela.DEZ_MINUTOS);
            }
            if (j.contains("hora")) {
                return painel.relatorio(AnaliseDeAprendizado.Janela.HORA);
            }
            if (j.contains("dia") || j.contains("hoje") || j.contains("semana")) {
                return painel.relatorio(AnaliseDeAprendizado.Janela.DIA);
            }
            return painel.visaoGeral();
        });
    }

    @Tool("Diz, com uma nota de 0 a 100 e o motivo, se vale a pena continuar o treinamento do Jarvis e qual o alcance prático esperado.")
    public String valeAPenaContinuarTreinando() {
        return executar("valeAPenaContinuarTreinando", painel::valeAPenaContinuar);
    }
}
