package com.jarvis.domain.habito;

import com.jarvis.domain.general.Grupo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Conta, sem usar IA, quando e sobre o quê o usuário costuma falar com o Jarvis: para cada assunto
 * (agenda, finanças, conversa...), 168 contadores (dia da semana × hora). Só números, nenhuma
 * frase. O resumo aponta a faixa de 3 horas e o tipo de dia (úteis ou fim de semana) mais comuns.
 */
public class HabitosDeUso {

    private static final Logger log = LoggerFactory.getLogger(HabitosDeUso.class);

    static final String CONVERSA = "conversa";
    public static final int AMOSTRAS_MINIMAS = 5;
    private static final int HORAS_NA_FAIXA = 3;
    private static final double PARTICIPACAO_MINIMA_DA_FAIXA = 0.5;
    private static final double PARTICIPACAO_MINIMA_DO_TIPO_DE_DIA = 0.75;

    private final HabitosRepository repository;
    private final Clock clock;
    private Map<String, int[]> contadores;

    public HabitosDeUso(HabitosRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** Conta um pedido do usuário nos assuntos que o roteador escolheu (sem grupos = conversa livre). */
    public synchronized void registrar(Set<Grupo> grupos) {
        try {
            Map<String, int[]> todos = carregados();
            LocalDateTime agora = LocalDateTime.now(clock);
            int indice = (agora.getDayOfWeek().getValue() - 1) * 24 + agora.getHour();
            List<String> assuntos = new ArrayList<>();
            if (grupos.isEmpty()) {
                assuntos.add(CONVERSA);
            } else {
                grupos.forEach(g -> assuntos.add(g.name().toLowerCase(java.util.Locale.ROOT)));
            }
            for (String assunto : assuntos) {
                todos.computeIfAbsent(assunto, k -> new int[168])[indice]++;
            }
            repository.salvar(todos);
        } catch (RuntimeException e) {
            log.warn("Não consegui anotar o hábito: {}", e.getMessage());
        }
    }

    /** Texto com os padrões já claros (pelo menos {@value #AMOSTRAS_MINIMAS} pedidos do assunto); vazio se ainda não há nenhum. */
    public synchronized String resumo() {
        List<String> linhas = new ArrayList<>();
        carregados().entrySet().stream()
                .sorted((a, b) -> Integer.compare(total(b.getValue()), total(a.getValue())))
                .forEach(e -> {
                    String linha = descrever(e.getKey(), e.getValue());
                    if (linha != null) {
                        linhas.add(linha);
                    }
                });
        return String.join("\n", linhas);
    }

    public synchronized int totalDePedidos() {
        return carregados().values().stream().mapToInt(HabitosDeUso::total).sum();
    }

    // --- Apoio ----------------------------------------------------------------------------

    private static String descrever(String assunto, int[] c) {
        int total = total(c);
        if (total < AMOSTRAS_MINIMAS) {
            return null;
        }
        int[] porHora = new int[24];
        for (int i = 0; i < 168; i++) {
            porHora[i % 24] += c[i];
        }
        int[] somas = new int[24];
        int melhorSoma = -1;
        for (int inicio = 0; inicio < 24; inicio++) {
            for (int k = 0; k < HORAS_NA_FAIXA; k++) {
                somas[inicio] += porHora[(inicio + k) % 24];
            }
            melhorSoma = Math.max(melhorSoma, somas[inicio]);
        }
        // em empate, a faixa do meio (os pedidos ficam no centro da janela, não na ponta)
        List<Integer> empatadas = new ArrayList<>();
        for (int inicio = 0; inicio < 24; inicio++) {
            if (somas[inicio] == melhorSoma) {
                empatadas.add(inicio);
            }
        }
        int melhorInicio = empatadas.get(empatadas.size() / 2);
        StringBuilder sb = new StringBuilder("- ").append(nome(assunto)).append(": ").append(total).append(" pedidos");
        if (melhorSoma >= total * PARTICIPACAO_MINIMA_DA_FAIXA) {
            sb.append(", costuma ser entre ").append(melhorInicio).append("h e ").append((melhorInicio + HORAS_NA_FAIXA) % 24).append("h");
        }
        int uteis = 0;
        for (int dia = 0; dia < 7; dia++) {
            boolean fimDeSemana = dia == DayOfWeek.SATURDAY.getValue() - 1 || dia == DayOfWeek.SUNDAY.getValue() - 1;
            for (int h = 0; h < 24; h++) {
                if (!fimDeSemana) {
                    uteis += c[dia * 24 + h];
                }
            }
        }
        if (uteis >= total * PARTICIPACAO_MINIMA_DO_TIPO_DE_DIA) {
            sb.append(", mais em dias úteis");
        } else if (total - uteis >= total * PARTICIPACAO_MINIMA_DO_TIPO_DE_DIA) {
            sb.append(", mais no fim de semana");
        }
        return sb.append('.').toString();
    }

    private static String nome(String assunto) {
        return switch (assunto) {
            case "agenda" -> "Agenda";
            case "demandas" -> "Demandas";
            case "github" -> "GitHub";
            case "memoria" -> "Memória";
            case "conhecimento" -> "Documentos";
            case "pessoas" -> "Pessoas";
            case "ambiente" -> "Escuta ambiente";
            case "lembretes" -> "Lembretes";
            case "arquivos" -> "Arquivos";
            case "financas" -> "Finanças";
            case "web" -> "Pesquisa na web";
            case "externo" -> "Serviços externos";
            default -> "Conversa livre";
        };
    }

    private static int total(int[] c) {
        int soma = 0;
        for (int v : c) {
            soma += v;
        }
        return soma;
    }

    private Map<String, int[]> carregados() {
        if (contadores == null) {
            contadores = new HashMap<>();
            repository.carregar().forEach((k, v) -> contadores.put(k, v != null && v.length == 168 ? v : new int[168]));
        }
        return contadores;
    }
}
