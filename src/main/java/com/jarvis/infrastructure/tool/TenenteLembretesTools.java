package com.jarvis.infrastructure.tool;

import com.jarvis.domain.habito.HabitosDeUso;
import com.jarvis.domain.lembrete.Lembrete;
import com.jarvis.domain.lembrete.LembreteService;
import com.jarvis.domain.lembrete.Recorrencia;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static com.jarvis.infrastructure.tool.ToolSupport.executar;

/** Tenente Lembretes e Hábitos: avisos na hora certa e os padrões do que o usuário costuma pedir. */
@Component
public class TenenteLembretesTools {

    private static final DateTimeFormatter QUANDO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final LembreteService lembretes;
    private final HabitosDeUso habitos;

    public TenenteLembretesTools(LembreteService lembretes, HabitosDeUso habitos) {
        this.lembretes = lembretes;
        this.habitos = habitos;
    }

    @Tool("Cria um lembrete para uma data e hora. O Jarvis avisa na hora, enquanto estiver aberto.")
    public String criarLembrete(
            @P("Do que lembrar, em poucas palavras") String texto,
            @P("Data no formato AAAA-MM-DD, ou 'hoje' / 'amanha'") String data,
            @P("Hora no formato HH:mm") String hora,
            @P("nenhuma, diaria, dias_uteis, semanal ou mensal") String recorrencia) {
        return executar("criarLembrete", () -> {
            Lembrete l = lembretes.criar(texto, interpretarData(data), interpretarHora(hora), Recorrencia.de(recorrencia));
            return "Lembrete criado: " + linha(l);
        });
    }

    @Tool("Cria um lembrete para daqui a alguns minutos (ex.: 'me avisa em 20 minutos').")
    public String criarLembreteEm(
            @P("Do que lembrar, em poucas palavras") String texto,
            @P("Daqui a quantos minutos, de 1 a 1440") int minutos) {
        return executar("criarLembreteEm", () -> {
            if (minutos < 1 || minutos > 1440) {
                throw new IllegalArgumentException("Use de 1 a 1440 minutos. Para mais tempo, use criarLembrete com data e hora.");
            }
            return "Lembrete criado: " + linha(lembretes.criar(texto, lembretes.agora().plusMinutes(minutos), Recorrencia.NENHUMA));
        });
    }

    @Tool("Lista os lembretes ainda pendentes, em ordem de horário.")
    public String listarLembretes() {
        return executar("listarLembretes", () -> {
            List<Lembrete> lista = lembretes.listar();
            return lista.isEmpty() ? "Não há lembretes pendentes."
                    : lista.stream().map(TenenteLembretesTools::linha).collect(Collectors.joining("\n"));
        });
    }

    @Tool("Adia um lembrete por alguns minutos a partir de agora.")
    public String adiarLembrete(@P("ID do lembrete, por exemplo LEM-001") String id,
                                @P("Quantos minutos") int minutos) {
        return executar("adiarLembrete", () -> "Lembrete adiado: " + linha(lembretes.adiar(id, minutos)));
    }

    @Tool("Cancela um lembrete pelo ID.")
    public String cancelarLembrete(@P("ID do lembrete, por exemplo LEM-001") String id) {
        return executar("cancelarLembrete", () -> "Lembrete cancelado: " + linha(lembretes.cancelar(id)));
    }

    @Tool("Mostra os hábitos do usuário: sobre o que e em que horários ele costuma falar com o Jarvis (contagem simples, sem IA).")
    public String consultarHabitos() {
        return executar("consultarHabitos", () -> {
            String resumo = habitos.resumo();
            if (resumo.isEmpty()) {
                return "Ainda não tenho certeza de nenhum hábito seu (" + habitos.totalDePedidos() + " pedidos anotados até agora). "
                        + "Só chamo de hábito o que se repete: no mínimo " + HabitosDeUso.AMOSTRAS_MINIMAS + " pedidos do mesmo assunto, em "
                        + HabitosDeUso.DIAS_DISTINTOS_MINIMOS + " dias diferentes, ao longo de " + HabitosDeUso.HISTORICO_MINIMO_EM_DIAS
                        + " dias ou mais. Continuo anotando e aviso quando houver. Não invente hábito.";
            }
            return "Hábitos confirmados (sobre " + habitos.totalDePedidos() + " pedidos anotados):\n" + resumo;
        });
    }

    private LocalDate interpretarData(String texto) {
        String valor = texto == null ? "" : texto.trim().toLowerCase(Locale.ROOT);
        return switch (valor) {
            case "", "hoje" -> lembretes.hoje();
            case "amanha", "amanhã" -> lembretes.hoje().plusDays(1);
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

    private static String linha(Lembrete l) {
        LocalDateTime q = l.quando();
        return "%s | %s | %s%s".formatted(l.id(), QUANDO.format(q), l.texto(),
                l.recorrencia() == Recorrencia.NENHUMA ? "" : " (" + l.recorrencia().descricao() + ")");
    }
}
