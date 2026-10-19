package com.jarvis.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.agenda.Compromisso;
import com.jarvis.domain.financa.Dinheiro;
import com.jarvis.domain.financa.Lancamento;
import com.jarvis.domain.lembrete.Lembrete;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * O resumo do dia, curto para ser falado: o dia, a agenda, os lembretes de hoje, os gastos dos últimos 7 dias e uma
 * notícia do assunto que o usuário mais pesquisa. Sai sozinho uma vez por manhã (no horário configurado, ou na
 * primeira vez que o Jarvis abre antes do meio-dia) e também quando o usuário pede ("resumo do dia").
 */
public class ResumoDoDia {

    private static final Logger log = LoggerFactory.getLogger(ResumoDoDia.class);
    private static final Locale PT = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("H'h'mm");
    private static final int MAXIMO_DE_ITENS = 4;
    private static final LocalTime MEIO_DIA = LocalTime.NOON;

    private final Function<LocalDate, List<Compromisso>> agenda;
    private final Supplier<List<Lembrete>> lembretes;
    private final Function<YearMonth, List<Lancamento>> lancamentos;
    private final Supplier<Optional<String>> tema;
    private final Function<String, Optional<String>> noticia;
    private final Clock relogio;
    private final LocalTime horario;
    private final boolean ativo;
    private final Path arquivo;
    private final ObjectMapper json = new ObjectMapper();

    /**
     * @param noticia busca uma manchete para o tema ("título (site)"); vazio se não achou ou se a web está desligada
     */
    public ResumoDoDia(Function<LocalDate, List<Compromisso>> agenda, Supplier<List<Lembrete>> lembretes,
                       Function<YearMonth, List<Lancamento>> lancamentos, Supplier<Optional<String>> tema,
                       Function<String, Optional<String>> noticia, Clock relogio, LocalTime horario, boolean ativo, Path arquivo) {
        this.agenda = agenda;
        this.lembretes = lembretes;
        this.lancamentos = lancamentos;
        this.tema = tema;
        this.noticia = noticia;
        this.relogio = relogio;
        this.horario = horario;
        this.ativo = ativo;
        this.arquivo = arquivo;
    }

    /** Já está na hora do resumo automático de hoje e ele ainda não saiu? */
    public synchronized boolean deveFalarAgora() {
        if (!ativo) {
            return false;
        }
        LocalDateTime agora = LocalDateTime.now(relogio);
        LocalTime hora = agora.toLocalTime();
        return !hora.isBefore(horario) && hora.isBefore(MEIO_DIA) && !agora.toLocalDate().equals(ultimoDia());
    }

    /** Marca o resumo de hoje como entregue (antes de montar, para nunca sair duas vezes). */
    public synchronized void marcarEntregue() {
        try {
            Path pasta = arquivo.toAbsolutePath().getParent();
            if (pasta != null) {
                Files.createDirectories(pasta);
            }
            Files.writeString(arquivo, json.writeValueAsString(Map.of("ultimo", LocalDate.now(relogio).toString())), StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.warn("Não guardei a data do resumo do dia: {}", e.getMessage());
        }
    }

    private LocalDate ultimoDia() {
        try {
            if (Files.isRegularFile(arquivo)) {
                JsonNode n = json.readTree(Files.readString(arquivo, StandardCharsets.UTF_8));
                return LocalDate.parse(n.path("ultimo").asText());
            }
        } catch (IOException | RuntimeException e) {
            // sem data: o resumo de hoje ainda não saiu
        }
        return null;
    }

    /** O resumo pronto para falar. Cada parte que falhar fica de fora, sem derrubar as outras. */
    public String montar() {
        LocalDateTime agora = LocalDateTime.now(relogio);
        LocalDate hoje = agora.toLocalDate();
        List<String> partes = new ArrayList<>();
        String saudacao = agora.getHour() < 12 ? "Bom dia" : agora.getHour() < 18 ? "Boa tarde" : "Boa noite";
        partes.add(saudacao + "! Hoje é " + hoje.getDayOfWeek().getDisplayName(TextStyle.FULL, PT) + ", " + hoje.getDayOfMonth() + " de "
                + hoje.getMonth().getDisplayName(TextStyle.FULL, PT) + ".");
        partes.add(parte("agenda", () -> textoDaAgenda(hoje)));
        partes.add(parte("lembretes", () -> textoDosLembretes(agora)));
        partes.add(parte("gastos", () -> textoDosGastos(hoje)));
        partes.add(parte("notícia", this::textoDaNoticia));
        return partes.stream().filter(p -> p != null && !p.isBlank()).collect(Collectors.joining(" "));
    }

    private static String parte(String nome, Supplier<String> montar) {
        try {
            return montar.get();
        } catch (RuntimeException e) {
            log.warn("O resumo do dia ficou sem a parte '{}': {}", nome, e.getMessage());
            return "";
        }
    }

    private String textoDaAgenda(LocalDate hoje) {
        List<Compromisso> doDia = agenda.apply(hoje).stream().sorted(Comparator.comparing(Compromisso::inicio)).toList();
        if (doDia.isEmpty()) {
            return "Agenda livre hoje.";
        }
        String itens = doDia.stream().limit(MAXIMO_DE_ITENS).map(c -> c.titulo() + " às " + HORA.format(c.inicio())).collect(Collectors.joining(", "));
        return (doDia.size() == 1 ? "Na agenda: " : "Na agenda, " + doDia.size() + " compromissos: ") + itens
                + (doDia.size() > MAXIMO_DE_ITENS ? " e mais " + (doDia.size() - MAXIMO_DE_ITENS) : "") + ".";
    }

    private String textoDosLembretes(LocalDateTime agora) {
        List<Lembrete> deHoje = lembretes.get().stream()
                .filter(l -> l.quando().toLocalDate().equals(agora.toLocalDate()) && !l.quando().isBefore(agora.minusMinutes(1)))
                .sorted(Comparator.comparing(Lembrete::quando)).toList();
        if (deHoje.isEmpty()) {
            return "";
        }
        return "Lembretes: " + deHoje.stream().limit(MAXIMO_DE_ITENS).map(l -> l.texto() + " às " + HORA.format(l.quando()))
                .collect(Collectors.joining(", ")) + (deHoje.size() > MAXIMO_DE_ITENS ? " e mais " + (deHoje.size() - MAXIMO_DE_ITENS) : "") + ".";
    }

    private String textoDosGastos(LocalDate hoje) {
        LocalDate desde = hoje.minusDays(6);
        List<Lancamento> semana = new ArrayList<>(lancamentos.apply(YearMonth.from(hoje)));
        if (!YearMonth.from(desde).equals(YearMonth.from(hoje))) {
            semana.addAll(lancamentos.apply(YearMonth.from(desde)));
        }
        List<Lancamento> gastos = semana.stream()
                .filter(l -> l.tipo() == Lancamento.Tipo.GASTO && !l.data().isBefore(desde) && !l.data().isAfter(hoje)).toList();
        if (gastos.isEmpty()) {
            return "";
        }
        long total = gastos.stream().mapToLong(Lancamento::centavos).sum();
        Map.Entry<String, Long> maior = gastos.stream()
                .collect(Collectors.groupingBy(Lancamento::categoria, Collectors.summingLong(Lancamento::centavos)))
                .entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow();
        return "Nos últimos 7 dias você registrou " + Dinheiro.formatar(total) + " em gastos"
                + (gastos.size() > 1 ? ", mais em " + maior.getKey() + " (" + Dinheiro.formatar(maior.getValue()) + ")" : "") + ".";
    }

    private String textoDaNoticia() {
        Optional<String> assunto = tema.get();
        if (assunto.isEmpty()) {
            return "";
        }
        return noticia.apply(assunto.get()).map(m -> "Sobre " + assunto.get() + ": " + m + ".").orElse("");
    }
}
