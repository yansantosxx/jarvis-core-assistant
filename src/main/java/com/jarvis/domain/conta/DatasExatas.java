package com.jarvis.domain.conta;

import com.jarvis.domain.texto.Textos;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Datas sem erro de conta: quantos dias entre duas datas (e quantos dias úteis), quantos faltam para uma data,
 * que dia cai daqui a N dias, dia da semana e idade. Entende "25/12", "25/12/2026", "2026-12-25",
 * "25 de dezembro de 2026", "hoje", "amanhã", "ontem" e "natal"/"ano novo". Sem ano, vale a próxima vez que a
 * data acontece (hoje conta como próxima).
 */
public final class DatasExatas {

    private static final Locale PT = Locale.forLanguageTag("pt-BR");
    private static final Pattern DIA_MES_ANO = Pattern.compile("^(\\d{1,2})[/.-](\\d{1,2})(?:[/.-](\\d{2,4}))?$");
    private static final Pattern ISO = Pattern.compile("^(\\d{4})-(\\d{1,2})-(\\d{1,2})$");
    private static final Pattern POR_EXTENSO = Pattern.compile("^(\\d{1,2})(?: de)? ([a-z]+)(?:(?: de)? (\\d{4}))?$");
    private static final Map<String, Integer> MESES = Map.ofEntries(
            Map.entry("janeiro", 1), Map.entry("jan", 1), Map.entry("fevereiro", 2), Map.entry("fev", 2), Map.entry("marco", 3),
            Map.entry("mar", 3), Map.entry("abril", 4), Map.entry("abr", 4), Map.entry("maio", 5), Map.entry("mai", 5),
            Map.entry("junho", 6), Map.entry("jun", 6), Map.entry("julho", 7), Map.entry("jul", 7), Map.entry("agosto", 8),
            Map.entry("ago", 8), Map.entry("setembro", 9), Map.entry("set", 9), Map.entry("outubro", 10), Map.entry("out", 10),
            Map.entry("novembro", 11), Map.entry("nov", 11), Map.entry("dezembro", 12), Map.entry("dez", 12));

    /** A distância entre duas datas. */
    public record Intervalo(LocalDate de, LocalDate ate, long dias, long diasUteis, Period periodo) {
    }

    private DatasExatas() {
    }

    /** Lê uma data escrita pelo usuário, tomando {@code hoje} como referência para "amanhã" e datas sem ano. */
    public static LocalDate ler(String escrita, LocalDate hoje) {
        if (escrita == null || escrita.isBlank()) {
            throw new IllegalArgumentException("Faltou a data.");
        }
        String t = escrita.strip().toLowerCase(PT);
        String semAcento = Textos.semAcento(t).replaceAll("\\s+", " ").strip();
        switch (semAcento) {
            case "hoje":
                return hoje;
            case "amanha":
                return hoje.plusDays(1);
            case "depois de amanha":
                return hoje.plusDays(2);
            case "ontem":
                return hoje.minusDays(1);
            case "natal":
                return proxima(hoje, 12, 25);
            case "ano novo", "reveillon":
                return proxima(hoje, 1, 1);
            default:
                break;
        }
        try {
            Matcher m = DIA_MES_ANO.matcher(semAcento);
            if (m.matches()) {
                int dia = Integer.parseInt(m.group(1));
                int mes = Integer.parseInt(m.group(2));
                if (m.group(3) == null) {
                    return proxima(hoje, mes, dia);
                }
                int ano = Integer.parseInt(m.group(3));
                return LocalDate.of(ano < 100 ? 2000 + ano : ano, mes, dia);
            }
            m = ISO.matcher(semAcento);
            if (m.matches()) {
                return LocalDate.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
            }
            m = POR_EXTENSO.matcher(semAcento);
            if (m.matches() && MESES.containsKey(m.group(2))) {
                int dia = Integer.parseInt(m.group(1));
                int mes = MESES.get(m.group(2));
                return m.group(3) == null ? proxima(hoje, mes, dia) : LocalDate.of(Integer.parseInt(m.group(3)), mes, dia);
            }
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("A data \"" + escrita + "\" não existe no calendário.");
        }
        throw new IllegalArgumentException("Não entendi a data \"" + escrita + "\". Use 25/12/2026, 25 de dezembro ou hoje/amanhã.");
    }

    /** A próxima vez (a partir de hoje, inclusive) que o dia e o mês acontecem; 29/02 pula para o próximo ano bissexto. */
    static LocalDate proxima(LocalDate hoje, int mes, int dia) {
        for (int ano = hoje.getYear(); ano <= hoje.getYear() + 8; ano++) {
            try {
                LocalDate d = LocalDate.of(ano, mes, dia);
                if (!d.isBefore(hoje)) {
                    return d;
                }
            } catch (DateTimeException e) {
                if (!(mes == 2 && dia == 29)) {
                    throw new IllegalArgumentException("O dia " + dia + "/" + mes + " não existe no calendário.");
                }
            }
        }
        throw new IllegalArgumentException("O dia " + dia + "/" + mes + " não existe no calendário.");
    }

    public static Intervalo entre(LocalDate de, LocalDate ate) {
        LocalDate a = de.isAfter(ate) ? ate : de;
        LocalDate b = de.isAfter(ate) ? de : ate;
        long dias = ChronoUnit.DAYS.between(a, b);
        return new Intervalo(a, b, dias, diasUteis(a, b), Period.between(a, b));
    }

    /** Dias de segunda a sexta entre as duas datas, sem contar a primeira e contando a última (feriados não entram). */
    static long diasUteis(LocalDate de, LocalDate ate) {
        long total = ChronoUnit.DAYS.between(de, ate);
        long semanas = total / 7;
        long uteis = semanas * 5;
        LocalDate d = de.plusDays(semanas * 7);
        while (d.isBefore(ate)) {
            d = d.plusDays(1);
            if (d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY) {
                uteis++;
            }
        }
        return uteis;
    }

    public static String diaDaSemana(LocalDate data) {
        return data.getDayOfWeek().getDisplayName(TextStyle.FULL, PT);
    }

    /** "25/12/2026 (sexta-feira)". */
    public static String descrever(LocalDate data) {
        return String.format("%02d/%02d/%d (%s)", data.getDayOfMonth(), data.getMonthValue(), data.getYear(), diaDaSemana(data));
    }

    /** "1 ano, 2 meses e 3 dias". */
    public static String descrever(Period p) {
        StringBuilder sb = new StringBuilder();
        juntar(sb, p.getYears(), "ano", "anos");
        juntar(sb, p.getMonths(), "mês", "meses");
        juntar(sb, p.getDays(), "dia", "dias");
        String s = sb.toString();
        int ultima = s.lastIndexOf(", ");
        return s.isEmpty() ? "0 dias" : ultima < 0 ? s : s.substring(0, ultima) + " e " + s.substring(ultima + 2);
    }

    private static void juntar(StringBuilder sb, int n, String um, String varios) {
        if (n == 0) {
            return;
        }
        if (sb.length() > 0) {
            sb.append(", ");
        }
        sb.append(n).append(' ').append(n == 1 ? um : varios);
    }
}
