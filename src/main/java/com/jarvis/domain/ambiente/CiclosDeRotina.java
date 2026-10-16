package com.jarvis.domain.ambiente;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Ciclos do dia a dia: quantos segundos de fala (sua e de outras pessoas) o microfone captou em
 * cada dia da semana e hora. São só contadores: nenhum texto nem áudio. Daí sai, por conta
 * simples, em que horários costuma haver gente por perto.
 */
public class CiclosDeRotina {

    /** Contadores persistíveis: 7 dias x 24 horas (segunda = 0). */
    public record Estado(long[] usuario, long[] outros) {
    }

    private static final int CELULAS = 7 * 24;
    private static final long MINIMO_PARA_RESUMIR = 600;
    private static final long MINIMO_POR_FAIXA = 60;
    private static final Locale PT_BR = Locale.of("pt", "BR");

    private final Clock clock;
    private final long[] usuario = new long[CELULAS];
    private final long[] outros = new long[CELULAS];

    public CiclosDeRotina(Clock clock) {
        this.clock = clock;
    }

    public CiclosDeRotina(Clock clock, Estado estado) {
        this(clock);
        if (estado.usuario().length == CELULAS && estado.outros().length == CELULAS) {
            System.arraycopy(estado.usuario(), 0, usuario, 0, CELULAS);
            System.arraycopy(estado.outros(), 0, outros, 0, CELULAS);
        }
    }

    public synchronized void registrar(Instant quando, Falante falante, double segundos) {
        if (falante == Falante.INDETERMINADO || segundos <= 0) {
            return;
        }
        ZonedDateTime t = quando.atZone(clock.getZone());
        int indice = (t.getDayOfWeek().getValue() - 1) * 24 + t.getHour();
        long s = Math.max(1, Math.round(segundos));
        if (falante == Falante.USUARIO) {
            usuario[indice] += s;
        } else {
            outros[indice] += s;
        }
    }

    public synchronized Estado exportar() {
        return new Estado(usuario.clone(), outros.clone());
    }

    public synchronized boolean temDados() {
        return soma(usuario) + soma(outros) >= MINIMO_PARA_RESUMIR;
    }

    /** Texto curto para o prompt: quando você fala, quando há gente por perto e como é o horário de agora. */
    public synchronized String resumo(Instant agora) {
        if (!temDados()) {
            return "Ainda estou coletando dados sobre os ciclos do dia a dia do usuário.";
        }
        List<String> linhas = new ArrayList<>();
        String uteis = faixas(porHora(outros, 0, 5));
        String fim = faixas(porHora(outros, 5, 7));
        if (!uteis.isEmpty()) {
            linhas.add("Em dias úteis, outras vozes costumam aparecer perto do usuário entre " + uteis + ".");
        }
        if (!fim.isEmpty()) {
            linhas.add("Nos fins de semana, entre " + fim + ".");
        }
        String dele = faixas(porHora(usuario, 0, 7));
        if (!dele.isEmpty()) {
            linhas.add("O usuário costuma falar mais perto do microfone entre " + dele + ".");
        }
        ZonedDateTime t = agora.atZone(clock.getZone());
        boolean fimDeSemana = t.getDayOfWeek() == DayOfWeek.SATURDAY || t.getDayOfWeek() == DayOfWeek.SUNDAY;
        long[] horas = fimDeSemana ? porHora(outros, 5, 7) : porHora(outros, 0, 5);
        long pico = Arrays.stream(horas).max().orElse(0);
        if (pico >= MINIMO_POR_FAIXA) {
            boolean movimentado = horas[t.getHour()] >= 0.4 * pico && horas[t.getHour()] >= MINIMO_POR_FAIXA;
            linhas.add("Agora (" + t.getDayOfWeek().getDisplayName(TextStyle.FULL, PT_BR) + ", " + t.getHour() + "h) "
                    + (movimentado ? "costuma haver outras pessoas por perto." : "costuma ser um horário tranquilo."));
        }
        return linhas.isEmpty() ? "Ainda estou coletando dados sobre os ciclos do dia a dia do usuário." : String.join("\n", linhas);
    }

    private static long soma(long[] v) {
        return Arrays.stream(v).sum();
    }

    /** Soma, para cada hora do dia, os dias de {@code deDia} (inclusive) até {@code ateDia} (exclusive). */
    private static long[] porHora(long[] matriz, int deDia, int ateDia) {
        long[] horas = new long[24];
        for (int dia = deDia; dia < ateDia; dia++) {
            for (int h = 0; h < 24; h++) {
                horas[h] += matriz[dia * 24 + h];
            }
        }
        return horas;
    }

    /** "12h–14h e 18h–21h": horas seguidas com pelo menos 40% do pico. */
    private static String faixas(long[] horas) {
        long pico = Arrays.stream(horas).max().orElse(0);
        if (pico < MINIMO_POR_FAIXA) {
            return "";
        }
        List<String> faixas = new ArrayList<>();
        int inicio = -1;
        for (int h = 0; h <= 24; h++) {
            boolean ativa = h < 24 && horas[h] >= 0.4 * pico && horas[h] >= MINIMO_POR_FAIXA;
            if (ativa && inicio < 0) {
                inicio = h;
            } else if (!ativa && inicio >= 0) {
                faixas.add(inicio + "h–" + h + "h");
                inicio = -1;
            }
        }
        return String.join(" e ", faixas);
    }
}
