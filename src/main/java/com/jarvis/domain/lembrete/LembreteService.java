package com.jarvis.domain.lembrete;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.memoria.FiltroDeSegredos;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Lembretes: criar, listar, adiar, cancelar e descobrir quais venceram. Os que repetem andam
 * sozinhos para a próxima ocorrência; os de uma vez só somem depois de avisar. Se o computador
 * ficou desligado na hora, o aviso sai na próxima verificação marcado como atrasado.
 */
public class LembreteService {

    public static final int QUANTIDADE_MAXIMA = 200;
    public static final int TAMANHO_MAXIMO_DO_TEXTO = 200;
    private static final Duration TOLERANCIA_DE_ATRASO = Duration.ofMinutes(5);

    /** Um lembrete que venceu: {@code atrasado} se já passou da tolerância (Jarvis fechado, por exemplo). */
    public record Disparo(Lembrete lembrete, boolean atrasado) {
    }

    private final LembreteRepository repository;
    private final Clock clock;

    public LembreteService(LembreteRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public LocalDate hoje() {
        return LocalDate.now(clock);
    }

    public LocalDateTime agora() {
        return LocalDateTime.now(clock);
    }

    public synchronized Lembrete criar(String texto, LocalDate data, LocalTime hora, Recorrencia recorrencia) {
        return criar(texto, LocalDateTime.of(data, hora), recorrencia);
    }

    public synchronized Lembrete criar(String texto, LocalDateTime quando, Recorrencia recorrencia) {
        String limpo = texto == null ? "" : texto.strip();
        if (limpo.isEmpty()) {
            throw new RegraDeNegocioException("Diga do que devo lembrar.");
        }
        if (limpo.length() > TAMANHO_MAXIMO_DO_TEXTO) {
            throw new RegraDeNegocioException("O texto do lembrete é longo demais (máximo " + TAMANHO_MAXIMO_DO_TEXTO + " caracteres).");
        }
        if (FiltroDeSegredos.contemSegredo(limpo)) {
            throw new RegraDeNegocioException("Não guardo senhas, chaves, CPF ou cartões em lembretes.");
        }
        if (quando.isBefore(agora().minusMinutes(1))) {
            throw new RegraDeNegocioException("Esse horário (" + quando.toLocalDate() + " " + quando.toLocalTime() + ") já passou.");
        }
        List<Lembrete> todos = new ArrayList<>(repository.listar());
        if (todos.size() >= QUANTIDADE_MAXIMA) {
            throw new RegraDeNegocioException("Há lembretes demais (" + QUANTIDADE_MAXIMA + "). Cancele alguns.");
        }
        Lembrete novo = new Lembrete(proximoId(todos), limpo, quando.withSecond(0).withNano(0), recorrencia);
        todos.add(novo);
        repository.salvar(todos);
        return novo;
    }

    public synchronized List<Lembrete> listar() {
        return repository.listar().stream().sorted(Comparator.comparing(Lembrete::quando)).toList();
    }

    public synchronized Lembrete cancelar(String id) {
        List<Lembrete> todos = new ArrayList<>(repository.listar());
        Lembrete achado = buscar(todos, id);
        todos.remove(achado);
        repository.salvar(todos);
        return achado;
    }

    public synchronized Lembrete adiar(String id, int minutos) {
        if (minutos < 1 || minutos > 60 * 24 * 30) {
            throw new RegraDeNegocioException("Adie por entre 1 minuto e 30 dias.");
        }
        List<Lembrete> todos = new ArrayList<>(repository.listar());
        Lembrete achado = buscar(todos, id);
        Lembrete novo = achado.em(agora().plusMinutes(minutos).withSecond(0).withNano(0));
        todos.set(todos.indexOf(achado), novo);
        repository.salvar(todos);
        return novo;
    }

    /** Lembretes vencidos agora; já os reagenda (repetem) ou remove (uma vez só). */
    public synchronized List<Disparo> vencidos() {
        LocalDateTime agora = agora();
        List<Lembrete> todos = new ArrayList<>(repository.listar());
        List<Disparo> disparos = new ArrayList<>();
        List<Lembrete> resultado = new ArrayList<>();
        for (Lembrete l : todos) {
            if (l.quando().isAfter(agora)) {
                resultado.add(l);
                continue;
            }
            boolean atrasado = Duration.between(l.quando(), agora).compareTo(TOLERANCIA_DE_ATRASO) > 0;
            disparos.add(new Disparo(l, atrasado));
            if (l.recorrencia() != Recorrencia.NENHUMA) {
                resultado.add(l.em(l.recorrencia().proxima(l.quando(), agora)));
            }
        }
        if (!disparos.isEmpty()) {
            repository.salvar(resultado);
        }
        disparos.sort(Comparator.comparing(d -> d.lembrete().quando()));
        return disparos;
    }

    private static Lembrete buscar(List<Lembrete> todos, String id) {
        String procurado = id == null ? "" : id.strip();
        return todos.stream().filter(l -> l.id().equalsIgnoreCase(procurado)).findFirst()
                .orElseThrow(() -> new RegraDeNegocioException("Não encontrei o lembrete '" + id + "'. Use listarLembretes para ver os ids."));
    }

    private static String proximoId(List<Lembrete> existentes) {
        int maior = existentes.stream().map(Lembrete::id).filter(i -> i.startsWith("LEM-"))
                .mapToInt(i -> Integer.parseInt(i.substring(4))).max().orElse(0);
        return "LEM-%03d".formatted(maior + 1);
    }
}
