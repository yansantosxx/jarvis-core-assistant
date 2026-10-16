package com.jarvis.infrastructure.tool;

import com.jarvis.domain.demanda.Demanda;
import com.jarvis.domain.demanda.DemandaService;
import com.jarvis.domain.demanda.Prioridade;
import com.jarvis.domain.demanda.StatusDemanda;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

import static com.jarvis.infrastructure.tool.ToolSupport.executar;

/**
 * Tenente Demandas: base de conhecimento em {@code demandas.json}.
 */
@Component
public class TenenteDemandasTools {

    private final DemandaService demandas;

    public TenenteDemandasTools(DemandaService demandas) {
        this.demandas = demandas;
    }

    @Tool("Lista todas as demandas cadastradas na base de conhecimento do usuário, com ID, prioridade, status e descrição.")
    public String listarDemandas() {
        return executar("listarDemandas", () -> formatar(demandas.listarTodas(), "Nenhuma demanda cadastrada."));
    }

    @Tool("Busca as demandas de um nível de prioridade. Use para perguntas como 'o que é urgente' ou 'quais demandas são de prioridade alta'.")
    public String buscarDemandasPorPrioridade(
            @P("Prioridade desejada: ALTA, MEDIA ou BAIXA") String prioridade) {
        return executar("buscarDemandasPorPrioridade", () -> {
            Prioridade nivel = Prioridade.fromTexto(prioridade);
            return formatar(demandas.buscarPorPrioridade(nivel),
                    "Nenhuma demanda com prioridade " + nivel + ".");
        });
    }

    @Tool("Atualiza o status de uma demanda existente e grava a alteração no arquivo demandas.json.")
    public String atualizarStatusDemanda(
            @P("ID da demanda, por exemplo DEM-001") String id,
            @P("Novo status: PENDENTE, EM_ANDAMENTO, CONCLUIDA ou CANCELADA") String status) {
        return executar("atualizarStatusDemanda", () -> {
            StatusDemanda novo = StatusDemanda.fromTexto(status);
            Demanda atualizada = demandas.atualizarStatus(id, novo);
            return "Demanda " + atualizada.id() + " agora está com status " + atualizada.status()
                    + " (" + atualizada.titulo() + ").";
        });
    }

    private static String formatar(List<Demanda> lista, String mensagemVazia) {
        if (lista.isEmpty()) {
            return mensagemVazia;
        }
        return lista.stream()
                .map(d -> "%s | prioridade %s | status %s | %s: %s"
                        .formatted(d.id(), d.prioridade(), d.status(), d.titulo(), d.descricao()))
                .collect(Collectors.joining("\n"));
    }
}
