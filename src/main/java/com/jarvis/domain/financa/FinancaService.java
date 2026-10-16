package com.jarvis.domain.financa;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.memoria.FiltroDeSegredos;
import com.jarvis.domain.texto.Textos;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Gastos, receitas e limites do usuário, e o resumo do mês. Só organiza e soma: não dá conselho de
 * investimento. Valores em centavos.
 */
public class FinancaService {

    public static final int QUANTIDADE_MAXIMA = 20_000;
    public static final String CATEGORIA_PADRAO = "Outros";
    private static final int TAMANHO_MAXIMO_DA_CATEGORIA = 30;
    private static final int TAMANHO_MAXIMO_DA_DESCRICAO = 100;
    private static final int MAXIMO_DE_CATEGORIAS_NO_RESUMO = 8;

    /** O que foi registrado e, se passou de um limite, o aviso. */
    public record Registro(Lancamento lancamento, String aviso) {
    }

    private final FinancaRepository repository;
    private final Clock clock;

    public FinancaService(FinancaRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public LocalDate hoje() {
        return LocalDate.now(clock);
    }

    public synchronized Registro registrar(Lancamento.Tipo tipo, String valor, String categoria, String descricao, LocalDate data) {
        long centavos;
        try {
            centavos = Dinheiro.centavos(valor);
        } catch (IllegalArgumentException e) {
            throw new RegraDeNegocioException(e.getMessage());
        }
        String desc = descricao == null ? "" : descricao.strip();
        if (desc.length() > TAMANHO_MAXIMO_DA_DESCRICAO) {
            desc = desc.substring(0, TAMANHO_MAXIMO_DA_DESCRICAO);
        }
        if (FiltroDeSegredos.contemSegredo(desc)) {
            throw new RegraDeNegocioException("Não anoto senhas, chaves, CPF ou cartões. Descreva só o gasto.");
        }
        LocalDate dia = data == null ? hoje() : data;
        if (dia.isAfter(hoje().plusDays(1))) {
            throw new RegraDeNegocioException("A data " + dia + " ainda não chegou. Para algo que vai acontecer, use um lembrete.");
        }
        EstadoDasFinancas estado = repository.carregar();
        if (estado.lancamentos().size() >= QUANTIDADE_MAXIMA) {
            throw new RegraDeNegocioException("Há lançamentos demais (" + QUANTIDADE_MAXIMA + "). Faça um backup e remova os antigos.");
        }
        String cat = tipo == Lancamento.Tipo.GASTO ? categoria(categoria) : "Receita";
        List<Lancamento> todos = new ArrayList<>(estado.lancamentos());
        Lancamento novo = new Lancamento(proximoId(todos), tipo, centavos, cat, desc, dia);
        todos.add(novo);
        repository.salvar(new EstadoDasFinancas(todos, estado.limites()));
        return new Registro(novo, tipo == Lancamento.Tipo.GASTO ? avisoDeLimite(todos, estado.limites(), cat, YearMonth.from(dia)) : "");
    }

    public synchronized Lancamento remover(String id) {
        EstadoDasFinancas estado = repository.carregar();
        List<Lancamento> todos = new ArrayList<>(estado.lancamentos());
        Lancamento achado = todos.stream().filter(l -> l.id().equalsIgnoreCase(id == null ? "" : id.strip())).findFirst()
                .orElseThrow(() -> new RegraDeNegocioException("Não encontrei o lançamento '" + id + "'. Use listarLancamentos para ver os ids."));
        todos.remove(achado);
        repository.salvar(new EstadoDasFinancas(todos, estado.limites()));
        return achado;
    }

    public synchronized void definirLimite(String categoria, String valor) {
        long centavos;
        try {
            centavos = Dinheiro.centavos(valor);
        } catch (IllegalArgumentException e) {
            throw new RegraDeNegocioException(e.getMessage());
        }
        EstadoDasFinancas estado = repository.carregar();
        Map<String, Long> limites = new HashMap<>(estado.limites());
        limites.put(categoria(categoria), centavos);
        repository.salvar(new EstadoDasFinancas(estado.lancamentos(), limites));
    }

    public synchronized List<Lancamento> lancamentosDo(YearMonth mes) {
        return repository.carregar().lancamentos().stream()
                .filter(l -> YearMonth.from(l.data()).equals(mes))
                .sorted(Comparator.comparing(Lancamento::data).thenComparing(Lancamento::id))
                .toList();
    }

    /** Totais do mês, gastos por categoria (maiores primeiro), limites e comparação com o mês anterior. */
    public synchronized String resumo(YearMonth mes) {
        EstadoDasFinancas estado = repository.carregar();
        List<Lancamento> doMes = lancamentosDo(mes);
        if (doMes.isEmpty()) {
            return "Não há lançamentos em " + nomeDoMes(mes) + ".";
        }
        long gastos = soma(doMes, Lancamento.Tipo.GASTO);
        long receitas = soma(doMes, Lancamento.Tipo.RECEITA);
        StringBuilder sb = new StringBuilder("Resumo de " + nomeDoMes(mes) + ": gastos " + Dinheiro.formatar(gastos)
                + ", receitas " + Dinheiro.formatar(receitas) + ", saldo " + Dinheiro.formatar(receitas - gastos) + ".");
        Map<String, Long> porCategoria = doMes.stream().filter(l -> l.tipo() == Lancamento.Tipo.GASTO)
                .collect(Collectors.groupingBy(Lancamento::categoria, Collectors.summingLong(Lancamento::centavos)));
        if (!porCategoria.isEmpty()) {
            sb.append("\nGastos por categoria: ").append(porCategoria.entrySet().stream()
                    .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                    .limit(MAXIMO_DE_CATEGORIAS_NO_RESUMO)
                    .map(e -> e.getKey() + " " + Dinheiro.formatar(e.getValue())
                            + limiteDe(estado.limites(), e.getKey(), e.getValue()))
                    .collect(Collectors.joining(", "))).append('.');
        }
        long anterior = soma(lancamentosDo(mes.minusMonths(1)), Lancamento.Tipo.GASTO);
        if (anterior > 0) {
            long diferenca = gastos - anterior;
            sb.append("\nEm ").append(nomeDoMes(mes.minusMonths(1))).append(" os gastos foram ").append(Dinheiro.formatar(anterior))
                    .append(diferenca == 0 ? ": igual." : ": agora são " + Dinheiro.formatar(Math.abs(diferenca))
                            + (diferenca > 0 ? " a mais." : " a menos."));
        }
        return sb.toString();
    }

    public static String linha(Lancamento l) {
        return "%s | %s | %s%s | %s%s".formatted(l.id(), l.data(), l.tipo() == Lancamento.Tipo.GASTO ? "-" : "+",
                Dinheiro.formatar(l.centavos()), l.categoria(), l.descricao().isEmpty() ? "" : " | " + l.descricao());
    }

    public static String nomeDoMes(YearMonth mes) {
        String[] nomes = {"janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro",
                "novembro", "dezembro"};
        return nomes[mes.getMonthValue() - 1] + " de " + mes.getYear();
    }

    // --- Apoio ----------------------------------------------------------------------------

    private String avisoDeLimite(List<Lancamento> todos, Map<String, Long> limites, String categoria, YearMonth mes) {
        Long limite = limites.get(categoria);
        if (limite == null) {
            return "";
        }
        long total = todos.stream().filter(l -> l.tipo() == Lancamento.Tipo.GASTO && l.categoria().equals(categoria)
                && YearMonth.from(l.data()).equals(mes)).mapToLong(Lancamento::centavos).sum();
        if (total > limite) {
            return "Atenção: em " + categoria + " você já gastou " + Dinheiro.formatar(total) + " neste mês, " + Dinheiro.formatar(total - limite)
                    + " acima do limite de " + Dinheiro.formatar(limite) + ".";
        }
        if (total * 10 >= limite * 8) {
            return "Em " + categoria + " você está em " + Dinheiro.formatar(total) + " de " + Dinheiro.formatar(limite) + " (mais de 80% do limite).";
        }
        return "";
    }

    private static String limiteDe(Map<String, Long> limites, String categoria, long gasto) {
        Long limite = limites.get(categoria);
        return limite == null ? "" : " (limite " + Dinheiro.formatar(limite) + (gasto > limite ? ", ultrapassado" : "") + ")";
    }

    private static long soma(List<Lancamento> lista, Lancamento.Tipo tipo) {
        return lista.stream().filter(l -> l.tipo() == tipo).mapToLong(Lancamento::centavos).sum();
    }

    /** "mercado" e "Mercado " viram a mesma categoria: "Mercado". */
    static String categoria(String texto) {
        String limpo = texto == null ? "" : texto.strip().replaceAll("\\s+", " ");
        if (limpo.isEmpty() || Textos.normalizar(limpo).equals("sem categoria")) {
            return CATEGORIA_PADRAO;
        }
        if (limpo.length() > TAMANHO_MAXIMO_DA_CATEGORIA) {
            limpo = limpo.substring(0, TAMANHO_MAXIMO_DA_CATEGORIA);
        }
        return limpo.substring(0, 1).toUpperCase(Locale.ROOT) + limpo.substring(1).toLowerCase(Locale.ROOT);
    }

    private static String proximoId(List<Lancamento> existentes) {
        int maior = existentes.stream().map(Lancamento::id).filter(i -> i.startsWith("FIN-"))
                .mapToInt(i -> Integer.parseInt(i.substring(4))).max().orElse(0);
        return "FIN-%04d".formatted(maior + 1);
    }
}
