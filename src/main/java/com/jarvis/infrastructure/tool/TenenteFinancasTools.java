package com.jarvis.infrastructure.tool;

import com.jarvis.domain.financa.FinancaService;
import com.jarvis.domain.financa.Lancamento;
import com.jarvis.domain.privacidade.PoliticaDePrivacidade;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static com.jarvis.infrastructure.tool.ToolSupport.executar;

/**
 * Tenente Finanças: registra gastos e receitas, define limites por categoria e resume o mês.
 * Com o cérebro na nuvem, as consultas ficam bloqueadas (como os dados de pessoas).
 */
@Component
public class TenenteFinancasTools {

    private static final int MAXIMO_NA_LISTA = 40;

    private final FinancaService financas;
    private final PoliticaDePrivacidade privacidade;

    public TenenteFinancasTools(FinancaService financas, PoliticaDePrivacidade privacidade) {
        this.financas = financas;
        this.privacidade = privacidade;
    }

    @Tool("Registra um gasto do usuário em reais.")
    public String registrarGasto(
            @P("Valor como o usuário disse, por exemplo 35,90") String valor,
            @P("Categoria: mercado, transporte, contas, lazer, saúde...") String categoria,
            @P("Descrição curta do gasto") String descricao,
            @P("Data AAAA-MM-DD, 'hoje' ou 'ontem'; vazio = hoje") String data) {
        return executar("registrarGasto", () -> {
            FinancaService.Registro r = financas.registrar(Lancamento.Tipo.GASTO, valor, categoria, descricao, interpretarData(data));
            return "Gasto registrado: " + FinancaService.linha(r.lancamento()) + (r.aviso().isEmpty() ? "" : "\n" + r.aviso());
        });
    }

    @Tool("Registra uma receita (dinheiro que entrou) em reais.")
    public String registrarReceita(
            @P("Valor como o usuário disse, por exemplo 1500") String valor,
            @P("Descrição curta, por exemplo salário") String descricao,
            @P("Data AAAA-MM-DD, 'hoje' ou 'ontem'; vazio = hoje") String data) {
        return executar("registrarReceita", () -> {
            FinancaService.Registro r = financas.registrar(Lancamento.Tipo.RECEITA, valor, "Receita", descricao, interpretarData(data));
            return "Receita registrada: " + FinancaService.linha(r.lancamento());
        });
    }

    @Tool("Resume um mês: gastos, receitas, saldo, gastos por categoria, limites e comparação com o mês anterior.")
    public String resumoDoMes(@P("Mês no formato AAAA-MM; vazio = mês atual") String mes) {
        return executar("resumoDoMes", () -> {
            if (!privacidade.dadosDePessoasPodemIrParaOCerebro()) {
                return privacidade.motivoDaRecusa();
            }
            return financas.resumo(interpretarMes(mes));
        });
    }

    @Tool("Lista os lançamentos (gastos e receitas) de um mês, com os ids.")
    public String listarLancamentos(@P("Mês no formato AAAA-MM; vazio = mês atual") String mes) {
        return executar("listarLancamentos", () -> {
            if (!privacidade.dadosDePessoasPodemIrParaOCerebro()) {
                return privacidade.motivoDaRecusa();
            }
            YearMonth m = interpretarMes(mes);
            List<Lancamento> lista = financas.lancamentosDo(m);
            if (lista.isEmpty()) {
                return "Não há lançamentos em " + FinancaService.nomeDoMes(m) + ".";
            }
            String texto = lista.stream().skip(Math.max(0, lista.size() - MAXIMO_NA_LISTA)).map(FinancaService::linha)
                    .collect(Collectors.joining("\n"));
            return lista.size() > MAXIMO_NA_LISTA ? "(mostrando os últimos " + MAXIMO_NA_LISTA + " de " + lista.size() + ")\n" + texto : texto;
        });
    }

    @Tool("Remove um lançamento pelo ID (por exemplo FIN-0003), caso tenha sido registrado errado.")
    public String removerLancamento(@P("ID do lançamento") String id) {
        return executar("removerLancamento", () -> "Removido: " + FinancaService.linha(financas.remover(id)));
    }

    @Tool("Define quanto o usuário quer gastar no máximo por mês em uma categoria; o Jarvis avisa ao chegar perto ou passar.")
    public String definirLimiteDaCategoria(@P("Categoria, por exemplo mercado") String categoria,
                                           @P("Limite mensal em reais, por exemplo 600") String valor) {
        return executar("definirLimiteDaCategoria", () -> {
            financas.definirLimite(categoria, valor);
            return "Limite definido para " + categoria + ": " + valor + " por mês.";
        });
    }

    private LocalDate interpretarData(String texto) {
        String valor = texto == null ? "" : texto.trim().toLowerCase(Locale.ROOT);
        return switch (valor) {
            case "", "hoje" -> financas.hoje();
            case "ontem" -> financas.hoje().minusDays(1);
            default -> {
                try {
                    yield LocalDate.parse(valor);
                } catch (DateTimeParseException e) {
                    throw new IllegalArgumentException("Data inválida '" + texto + "'. Use AAAA-MM-DD, 'hoje' ou 'ontem'.");
                }
            }
        };
    }

    private YearMonth interpretarMes(String texto) {
        String valor = texto == null ? "" : texto.trim();
        if (valor.isEmpty()) {
            return YearMonth.from(financas.hoje());
        }
        try {
            return YearMonth.parse(valor);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Mês inválido '" + texto + "'. Use o formato AAAA-MM, por exemplo 2026-10.");
        }
    }
}
