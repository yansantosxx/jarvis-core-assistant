package com.jarvis.domain.lembrete;

import com.jarvis.domain.texto.Textos;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.Locale;

/** Com que frequência um lembrete se repete. */
public enum Recorrencia {
    NENHUMA("não se repete"),
    DIARIA("todo dia"),
    DIAS_UTEIS("de segunda a sexta"),
    SEMANAL("toda semana"),
    MENSAL("todo mês");

    private final String descricao;

    Recorrencia(String descricao) {
        this.descricao = descricao;
    }

    public String descricao() {
        return descricao;
    }

    /** Aceita "diaria", "todo dia", "dias úteis", "semanal"...; vazio vira {@link #NENHUMA}. */
    public static Recorrencia de(String texto) {
        String n = Textos.normalizar(texto == null ? "" : texto);
        if (n.isEmpty() || n.equals("nenhuma") || n.equals("nao") || n.equals("uma vez") || n.equals("unica")) {
            return NENHUMA;
        }
        if (n.contains("util") || n.contains("utei") || n.contains("segunda a sexta")) {
            return DIAS_UTEIS;
        }
        if (n.contains("diari") || n.equals("todo dia") || n.equals("todos os dias")) {
            return DIARIA;
        }
        if (n.contains("seman")) {
            return SEMANAL;
        }
        if (n.contains("mensal") || n.contains("mes")) {
            return MENSAL;
        }
        throw new IllegalArgumentException("Recorrência inválida '" + texto + "'. Use: nenhuma, diaria, dias_uteis, semanal ou mensal.");
    }

    /** A próxima ocorrência estritamente depois de {@code depoisDe}, mantendo a hora. */
    public LocalDateTime proxima(LocalDateTime atual, LocalDateTime depoisDe) {
        LocalDateTime candidata = atual;
        int guarda = 0;
        while (!candidata.isAfter(depoisDe) && guarda++ < 5000) {
            candidata = switch (this) {
                case NENHUMA -> candidata;
                case DIARIA -> candidata.plusDays(1);
                case SEMANAL -> candidata.plusWeeks(1);
                case MENSAL -> candidata.plusMonths(1);
                case DIAS_UTEIS -> proximoDiaUtil(candidata);
            };
            if (this == NENHUMA) {
                break;
            }
        }
        return candidata;
    }

    private static LocalDateTime proximoDiaUtil(LocalDateTime d) {
        LocalDateTime n = d.plusDays(1);
        while (n.getDayOfWeek() == DayOfWeek.SATURDAY || n.getDayOfWeek() == DayOfWeek.SUNDAY) {
            n = n.plusDays(1);
        }
        return n;
    }

    @Override
    public String toString() {
        return name().toLowerCase(Locale.ROOT);
    }
}
