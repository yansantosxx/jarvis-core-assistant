package com.jarvis.infrastructure.tool;

import com.jarvis.domain.agenda.AgendaService;
import com.jarvis.domain.agenda.Compromisso;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static com.jarvis.infrastructure.tool.ToolSupport.executar;

/**
 * Tenente Agenda: compromissos do dia, próximos compromissos, agendamento e cancelamento.
 */
@Component
public class TenenteAgendaTools {

    private final AgendaService agenda;

    public TenenteAgendaTools(AgendaService agenda) {
        this.agenda = agenda;
    }

    @Tool("Lista os compromissos de um dia da agenda do usuário, ordenados por horário.")
    public String listarCompromissosDoDia(
            @P("Data no formato AAAA-MM-DD, ou 'hoje' / 'amanha'. Se vazio, usa hoje.") String data) {
        return executar("listarCompromissosDoDia", () -> {
            LocalDate dia = interpretarData(data);
            return formatar(agenda.listarDoDia(dia), "Não há compromissos em " + dia + ".");
        });
    }

    @Tool("Lista os próximos compromissos que ainda não terminaram, a partir de agora.")
    public String listarProximosCompromissos(
            @P("Quantos dias à frente consultar, de 1 a 30 (1 = só hoje)") int dias) {
        return executar("listarProximosCompromissos", () ->
                formatar(agenda.listarProximos(dias), "Não há compromissos futuros nesse período."));
    }

    @Tool("Agenda um novo compromisso. É recusado se o horário conflitar com outro compromisso.")
    public String agendarCompromisso(
            @P("Título do compromisso") String titulo,
            @P("Data no formato AAAA-MM-DD, ou 'hoje' / 'amanha'") String data,
            @P("Hora de início no formato HH:mm") String horaInicio,
            @P("Hora de término no formato HH:mm") String horaFim,
            @P("Local do compromisso; pode ficar vazio") String local) {
        return executar("agendarCompromisso", () -> {
            Compromisso criado = agenda.agendar(titulo, interpretarData(data),
                    interpretarHora(horaInicio), interpretarHora(horaFim), local);
            return "Compromisso agendado: " + linha(criado);
        });
    }

    @Tool("Cancela um compromisso da agenda pelo ID.")
    public String cancelarCompromisso(@P("ID do compromisso, por exemplo AGD-001") String id) {
        return executar("cancelarCompromisso", () -> "Compromisso cancelado: " + linha(agenda.cancelar(id)));
    }

    private LocalDate interpretarData(String texto) {
        String valor = texto == null ? "" : texto.trim().toLowerCase(Locale.ROOT);
        return switch (valor) {
            case "", "hoje" -> agenda.hoje();
            case "amanha", "amanhã" -> agenda.hoje().plusDays(1);
            default -> {
                try {
                    yield LocalDate.parse(valor);
                } catch (DateTimeParseException e) {
                    throw new IllegalArgumentException("Data inválida '" + texto + "'. Use o formato AAAA-MM-DD.");
                }
            }
        };
    }

    private static LocalTime interpretarHora(String texto) {
        try {
            return LocalTime.parse(texto == null ? "" : texto.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Horário inválido '" + texto + "'. Use o formato HH:mm.");
        }
    }

    private static String formatar(List<Compromisso> lista, String mensagemVazia) {
        if (lista.isEmpty()) {
            return mensagemVazia;
        }
        return lista.stream().map(TenenteAgendaTools::linha).collect(Collectors.joining("\n"));
    }

    private static String linha(Compromisso c) {
        String local = c.local().isEmpty() ? "" : " | " + c.local();
        return "%s | %s %s-%s | %s%s".formatted(c.id(), c.data(), c.inicio(), c.fim(), c.titulo(), local);
    }
}
