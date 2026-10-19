package com.jarvis.infrastructure.tool;

import com.jarvis.domain.conta.Calculadora;
import com.jarvis.domain.conta.DatasExatas;
import com.jarvis.domain.conta.MatematicaFinanceira;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;

import static com.jarvis.infrastructure.tool.ToolSupport.executar;

/** Tenente Contas: contas, porcentagens, juros e datas com resultado exato (o modelo adivinha dígitos; o código não). */
@Component
public class TenenteContasTools {

    private final Clock relogio;

    public TenenteContasTools(Clock relogio) {
        this.relogio = relogio;
    }

    @Tool("Calcula uma conta com resultado exato. Aceita + - * / ^ ( ) e % depois do número, números como 1.234,56, e raiz(x), abs(x), ln(x), log(x), "
            + "arredondar(x; casas), min(a; b), max(a; b). Separe argumentos de função com ponto e vírgula. Use para QUALQUER conta.")
    public String calcular(@P("A conta, por exemplo: (1.250 + 380,90) * 12 / 7") String expressao) {
        return executar("calcular", () -> expressao.strip() + " = " + Calculadora.formatar(Calculadora.calcular(expressao)));
    }

    @Tool("Porcentagens. tipo 'de' (15% de 230), 'variacao' (de 80 para 100 subiu quanto %), 'quanto' (30 é quantos % de 120), "
            + "'aumento' (200 com +10%) ou 'desconto' (200 com -10%).")
    public String porcentagem(@P("de, variacao, quanto, aumento ou desconto") String tipo,
                              @P("Primeiro valor (o valor, o 'de' ou a parte)") String valor,
                              @P("Segundo valor (a porcentagem, o 'para' ou o total)") String outro) {
        return executar("porcentagem", () -> {
            BigDecimal a = Calculadora.numero(valor);
            BigDecimal b = Calculadora.numero(outro);
            return switch (tipo.strip().toLowerCase(Locale.ROOT)) {
                case "de" -> f(b) + "% de " + f(a) + " = " + f(MatematicaFinanceira.porcentagemDe(a, b));
                case "variacao", "variação" -> "De " + f(a) + " para " + f(b) + ": " + sinal(MatematicaFinanceira.variacao(a, b)) + "%";
                case "quanto" -> f(a) + " é " + f2(MatematicaFinanceira.quantoPorCento(a, b)) + "% de " + f(b);
                case "aumento" -> f(a) + " com aumento de " + f(b.abs()) + "% = " + f2(MatematicaFinanceira.aplicar(a, b.abs()));
                case "desconto" -> f(a) + " com desconto de " + f(b.abs()) + "% = " + f2(MatematicaFinanceira.aplicar(a, b.abs().negate()));
                default -> throw new IllegalArgumentException("Tipo de porcentagem desconhecido: use de, variacao, quanto, aumento ou desconto.");
            };
        });
    }

    @Tool("Juros sobre um valor: compostos (o padrão, com aporte opcional a cada mês) ou simples. A taxa é em % por período (por mês, se o usuário falou ao mês).")
    public String juros(@P("compostos ou simples") String tipo,
                        @P("Valor inicial, por exemplo 10.000") String capital,
                        @P("Taxa em % por período, por exemplo 1,2") String taxa,
                        @P("Quantos períodos (meses)") int periodos,
                        @P("Aporte a cada período; 0 se não houver") String aporte) {
        return executar("juros", () -> {
            BigDecimal c = Calculadora.numero(capital);
            BigDecimal i = Calculadora.numero(taxa);
            boolean simples = tipo != null && tipo.strip().toLowerCase(Locale.ROOT).startsWith("simples");
            MatematicaFinanceira.Montante m = simples
                    ? MatematicaFinanceira.jurosSimples(c, i, periodos)
                    : MatematicaFinanceira.jurosCompostos(c, i, periodos, aporte == null || aporte.isBlank() ? BigDecimal.ZERO : Calculadora.numero(aporte));
            return (simples ? "Juros simples" : "Juros compostos") + " de " + f(i) + "% por " + periodos + " período(s): montante R$ " + f2(m.montante())
                    + ", total investido R$ " + f2(m.investido()) + ", juros R$ " + f2(m.juros()) + ".";
        });
    }

    @Tool("Parcela fixa de um financiamento ou compra parcelada com juros (tabela Price): valor da parcela, total pago e juros.")
    public String parcelaDeFinanciamento(@P("Valor financiado") String valor,
                                         @P("Taxa em % ao mês") String taxaMensal,
                                         @P("Número de parcelas") int parcelas) {
        return executar("parcelaDeFinanciamento", () -> {
            MatematicaFinanceira.Financiamento r = MatematicaFinanceira.parcela(Calculadora.numero(valor), Calculadora.numero(taxaMensal), parcelas);
            return parcelas + " parcelas de R$ " + f2(r.parcela()) + " (total pago R$ " + f2(r.totalPago()) + ", juros R$ " + f2(r.juros()) + ").";
        });
    }

    @Tool("Converte taxa de juros: de ao ano para ao mês ou de ao mês para ao ano (taxa equivalente, juros compostos).")
    public String converterTaxa(@P("A taxa em %") String taxa, @P("'ano para mes' ou 'mes para ano'") String direcao) {
        return executar("converterTaxa", () -> {
            BigDecimal t = Calculadora.numero(taxa);
            boolean paraMes = direcao != null && direcao.toLowerCase(Locale.ROOT).replace("ê", "e").startsWith("ano");
            BigDecimal r = MatematicaFinanceira.taxaEquivalente(t, paraMes ? -12 : 12);
            return f(t) + (paraMes ? "% ao ano = " : "% ao mês = ") + Calculadora.formatar(r, 4) + (paraMes ? "% ao mês" : "% ao ano");
        });
    }

    @Tool("Quantos dias (e dias úteis, semanas, meses e anos) há entre duas datas. Também serve para idade e tempo de casa.")
    public String diasEntreDatas(@P("Data inicial: 10/03/2026, 10 de março de 2026, hoje...") String de,
                                 @P("Data final") String ate) {
        return executar("diasEntreDatas", () -> {
            LocalDate hoje = LocalDate.now(relogio);
            DatasExatas.Intervalo i = DatasExatas.entre(DatasExatas.ler(de, hoje), DatasExatas.ler(ate, hoje));
            return "De " + DatasExatas.descrever(i.de()) + " a " + DatasExatas.descrever(i.ate()) + ": " + i.dias() + " dias ("
                    + DatasExatas.descrever(i.periodo()) + "; " + i.diasUteis() + " dias úteis, sem contar feriados).";
        });
    }

    @Tool("Quantos dias faltam até uma data (ou quantos se passaram, se já foi). Sem ano, vale a próxima vez que a data acontece.")
    public String diasAte(@P("A data: 25/12, natal, 15 de agosto...") String data) {
        return executar("diasAte", () -> {
            LocalDate hoje = LocalDate.now(relogio);
            LocalDate alvo = DatasExatas.ler(data, hoje);
            DatasExatas.Intervalo i = DatasExatas.entre(hoje, alvo);
            if (alvo.isEqual(hoje)) {
                return "É hoje: " + DatasExatas.descrever(alvo) + ".";
            }
            return alvo.isAfter(hoje)
                    ? "Faltam " + i.dias() + " dias para " + DatasExatas.descrever(alvo) + " (" + i.diasUteis() + " dias úteis)."
                    : DatasExatas.descrever(alvo) + " foi há " + i.dias() + " dias.";
        });
    }

    @Tool("Que data cai daqui a N dias (ou N dias antes, com número negativo) a partir de uma data, com o dia da semana.")
    public String somarDias(@P("Data de partida; 'hoje' se não disserem") String data, @P("Quantos dias somar (negativo para voltar)") int dias) {
        return executar("somarDias", () -> {
            LocalDate base = DatasExatas.ler(data, LocalDate.now(relogio));
            return DatasExatas.descrever(base) + (dias >= 0 ? " + " : " - ") + Math.abs(dias) + " dias = " + DatasExatas.descrever(base.plusDays(dias));
        });
    }

    @Tool("Em que dia da semana cai uma data.")
    public String diaDaSemana(@P("A data") String data) {
        return executar("diaDaSemana", () -> DatasExatas.descrever(DatasExatas.ler(data, LocalDate.now(relogio))));
    }

    private static String f(BigDecimal v) {
        return Calculadora.formatar(v, 6);
    }

    private static String f2(BigDecimal v) {
        return Calculadora.formatarFixo(v, 2);
    }

    private static String sinal(BigDecimal v) {
        return (v.signum() > 0 ? "+" : "") + Calculadora.formatarFixo(v, 2);
    }
}
