package com.jarvis.domain.aprendizado;

import com.jarvis.domain.aprendizado.RegistroDeAprendizado.Registro;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntSupplier;

/**
 * A métrica do aprendizado. Cada coisa que o Jarvis aprende vale pontos (ver {@link Evento}); os pontos são somados por período
 * (10 minutos, hora ou dia) e comparados com os períodos anteriores. Sobre isso, uma nota de 0 a 100 diz se vale a pena continuar o
 * treinamento, em quatro pilares de 25 pontos: volume de exemplos, taxa de acerto, estabilidade (falhas por conversa) e ritmo.
 *
 * <p>É uma régua de acompanhamento, não uma medida de inteligência: ela só enxerga o que foi aprovado, corrigido ou falhou.
 */
public final class AnaliseDeAprendizado {

    public enum Janela {
        DEZ_MINUTOS(Duration.ofMinutes(10), 18, "nas últimas 3 horas, a cada 10 minutos"),
        HORA(Duration.ofHours(1), 24, "nas últimas 24 horas, hora a hora"),
        DIA(Duration.ofDays(1), 14, "nos últimos 14 dias, dia a dia");

        private final Duration tamanho;
        private final int quantidade;
        private final String descricao;

        Janela(Duration tamanho, int quantidade, String descricao) {
            this.tamanho = tamanho;
            this.quantidade = quantidade;
            this.descricao = descricao;
        }
    }

    public static final int EXEMPLOS_PARA_UM_BOM_COMECO = 300;
    private static final String BARRAS = "▁▂▃▄▅▆▇█";
    private static final DateTimeFormatter HORA_MINUTO = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);

    private final List<Registro> registros;
    private final Instant agora;
    private final ZoneId zona;

    public AnaliseDeAprendizado(List<Registro> registros, Instant agora, ZoneId zona) {
        this.registros = registros;
        this.agora = agora;
        this.zona = zona;
    }

    // --- Pontos por período ---------------------------------------------------------------

    /** O início do período que contém {@code instante}, alinhado ao relógio (10 em 10 minutos, na hora cheia, à meia-noite). */
    private Instant inicioDe(Instant instante, Janela j) {
        ZonedDateTime z = instante.atZone(zona);
        return switch (j) {
            case DEZ_MINUTOS -> z.withMinute(z.getMinute() / 10 * 10).withSecond(0).withNano(0).toInstant();
            case HORA -> z.withMinute(0).withSecond(0).withNano(0).toInstant();
            case DIA -> z.toLocalDate().atStartOfDay(zona).toInstant();
        };
    }

    private Instant somar(Instant inicio, Janela j, int periodos) {
        return j == Janela.DIA ? inicio.atZone(zona).plusDays(periodos).toInstant() : inicio.plus(j.tamanho.multipliedBy(periodos));
    }

    /** Pontos de cada período, do mais antigo ao atual (o último é parcial). */
    int[] pontos(Janela j) {
        int[] r = new int[j.quantidade];
        Instant atual = inicioDe(agora, j);
        Instant primeiro = somar(atual, j, -(j.quantidade - 1));
        for (Registro x : registros) {
            if (x.evento().peso() == 0 || x.quando().isBefore(primeiro) || x.quando().isAfter(agora)) {
                continue;
            }
            for (int i = j.quantidade - 1; i >= 0; i--) {
                if (!x.quando().isBefore(somar(primeiro, j, i))) {
                    r[i] += x.evento().peso();
                    break;
                }
            }
        }
        return r;
    }

    private int contar(Evento e, Instant de, Instant ate) {
        int n = 0;
        for (Registro r : registros) {
            if (r.evento() == e && !r.quando().isBefore(de) && r.quando().isBefore(ate)) {
                n++;
            }
        }
        return n;
    }

    // --- Relatório por janela ---------------------------------------------------------------

    public String relatorio(Janela j) {
        int[] p = pontos(j);
        int n = p.length;
        int total = 0;
        for (int v : p) {
            total += v;
        }
        StringBuilder r = new StringBuilder("Aprendizado ").append(j.descricao).append(" (pontos):\n");
        if (total == 0) {
            r.append("Nenhum ponto de aprendizado nesse período. O Jarvis só soma quando você ensina algo (fatos, pessoas, vozes, notas) ou aprova e corrige respostas.\n");
            return r.toString();
        }
        r.append("Gráfico: ").append(barras(p)).append('\n');
        int parcial = p[n - 1];
        int ultimoCompleto = p[n - 2];
        double mediaAnterior = media(p, 0, n - 2);
        Instant inicioAtual = inicioDe(agora, j);
        r.append("Agora, em andamento (").append(rotuloDoPeriodo(inicioAtual, j)).append("): ").append(pontos(parcial)).append(".\n");
        r.append("Último período completo (").append(rotuloDoPeriodo(somar(inicioAtual, j, -1), j)).append("): ").append(pontos(ultimoCompleto))
                .append("; média dos ").append(n - 2).append(" anteriores: ").append(formatar(mediaAnterior)).append(".\n");
        r.append(compararCom(ultimoCompleto, mediaAnterior)).append('\n');
        r.append("Total na janela: ").append(pontos(total)).append(". ").append(oQueEntrou(j)).append('\n');
        r.append(hojeContraOntem());
        double[] h = hojeNumeros();
        r.append("\n| Período | Pontos | Comparação |\n|---|---|---|\n");
        r.append("| Agora (").append(rotuloDoPeriodo(inicioAtual, j)).append(") | ").append(parcial).append(" | em andamento |\n");
        r.append("| Último completo (").append(rotuloDoPeriodo(somar(inicioAtual, j, -1), j)).append(") | ").append(ultimoCompleto)
                .append(" | média dos ").append(n - 2).append(" anteriores: ").append(formatar(mediaAnterior)).append(" |\n");
        r.append("| Total na janela | ").append(total).append(" | ").append(oQueEntrou(j).replace("|", "/")).append(" |\n");
        r.append("| Hoje até agora | ").append((int) h[0]).append(" | ontem ").append((int) h[1]).append(" · média 7 dias ").append(formatar(h[2])).append(" |\n");
        return r.toString();
    }

    /** {hoje até agora, ontem até a mesma hora, média dos 7 dias anteriores até a mesma hora} */
    private double[] hojeNumeros() {
        Instant inicioDeHoje = inicioDe(agora, Janela.DIA);
        Instant inicioDeOntem = somar(inicioDeHoje, Janela.DIA, -1);
        Duration decorrido = Duration.between(inicioDeHoje, agora);
        double media7 = 0;
        for (int d = 1; d <= 7; d++) {
            Instant ini = somar(inicioDeHoje, Janela.DIA, -d);
            media7 += pontosEntre(ini, ini.plus(decorrido));
        }
        return new double[]{pontosEntre(inicioDeHoje, agora), pontosEntre(inicioDeOntem, inicioDeOntem.plus(decorrido)), media7 / 7};
    }

    private String rotuloDoPeriodo(Instant inicio, Janela j) {
        ZonedDateTime z = inicio.atZone(zona);
        return j == Janela.DIA ? z.getDayOfMonth() + "/" + z.getMonthValue() : HORA_MINUTO.format(z) + " a " + HORA_MINUTO.format(somar(inicio, j, 1).atZone(zona));
    }

    private String oQueEntrou(Janela j) {
        Instant fim = agora;
        Instant inicio = somar(inicioDe(agora, j), j, -(j.quantidade - 1));
        Map<Evento, Integer> contagem = new EnumMap<>(Evento.class);
        for (Registro x : registros) {
            if (x.evento().peso() > 0 && !x.quando().isBefore(inicio) && !x.quando().isAfter(fim)) {
                contagem.merge(x.evento(), 1, Integer::sum);
            }
        }
        List<String> partes = new ArrayList<>();
        contagem.forEach((e, q) -> partes.add(e.quantidade(q)));
        return partes.isEmpty() ? "" : "Entrou: " + String.join(", ", partes) + ".";
    }

    private String hojeContraOntem() {
        Instant inicioDeHoje = inicioDe(agora, Janela.DIA);
        Instant inicioDeOntem = somar(inicioDeHoje, Janela.DIA, -1);
        Duration decorrido = Duration.between(inicioDeHoje, agora);
        int hoje = pontosEntre(inicioDeHoje, agora);
        int ontemAteAgora = pontosEntre(inicioDeOntem, inicioDeOntem.plus(decorrido));
        double media7 = 0;
        for (int d = 1; d <= 7; d++) {
            Instant ini = somar(inicioDeHoje, Janela.DIA, -d);
            media7 += pontosEntre(ini, ini.plus(decorrido));
        }
        media7 /= 7;
        return "Hoje até agora: " + pontos(hoje) + "; ontem até a mesma hora: " + ontemAteAgora + "; média dos 7 dias anteriores até essa hora: "
                + formatar(media7) + ". " + compararCom(hoje, media7) + "\n";
    }

    private int pontosEntre(Instant de, Instant ate) {
        int soma = 0;
        for (Registro r : registros) {
            if (!r.quando().isBefore(de) && r.quando().isBefore(ate)) {
                soma += r.evento().peso();
            }
        }
        return soma;
    }

    private static String compararCom(double valor, double referencia) {
        if (referencia <= 0 && valor <= 0) {
            return "Sem aprendizado nos dois períodos para comparar.";
        }
        if (referencia <= 0) {
            return "Antes não havia nada: tudo o que entrou agora é novo.";
        }
        double razao = valor / referencia;
        if (razao >= 1.25) {
            return "Ritmo acima do normal: " + formatar(razao) + " vezes a média.";
        }
        if (razao <= 0.75) {
            return "Ritmo abaixo do normal: " + (int) Math.round(razao * 100) + "% da média.";
        }
        return "Ritmo dentro do normal (" + (int) Math.round(razao * 100) + "% da média).";
    }

    private static String barras(int[] p) {
        int max = 0;
        for (int v : p) {
            max = Math.max(max, v);
        }
        StringBuilder r = new StringBuilder();
        for (int v : p) {
            r.append(v == 0 ? '·' : BARRAS.charAt(Math.min(BARRAS.length() - 1, (int) Math.ceil(v * (double) (BARRAS.length() - 1) / max))));
        }
        return r.toString();
    }

    private static double media(int[] p, int de, int ate) {
        if (ate <= de) {
            return 0;
        }
        double s = 0;
        for (int i = de; i < ate; i++) {
            s += p[i];
        }
        return s / (ate - de);
    }

    private static String pontos(int n) {
        return n + (n == 1 ? " ponto" : " pontos");
    }

    private static String formatar(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.forLanguageTag("pt-BR"), "%.1f", v);
    }

    // --- Vale a pena continuar? -----------------------------------------------------------

    /** @param exemplosGuardados quantos exemplos existem no arquivo de treino (inclui os de antes deste registro existir) */
    public String valeAPenaContinuar(int exemplosGuardados) {
        Instant hoje = inicioDe(agora, Janela.DIA);
        Instant fim = agora.plusSeconds(1);
        Instant ha7 = somar(hoje, Janela.DIA, -6);
        Instant ha14 = somar(hoje, Janela.DIA, -13);
        Instant ha28 = somar(hoje, Janela.DIA, -27);

        int exemplos = Math.max(exemplosGuardados, contar(Evento.EXEMPLO_APROVADO, Instant.EPOCH, fim) + contar(Evento.EXEMPLO_CORRIGIDO, Instant.EPOCH, fim));
        double volume = Math.min(1.0, exemplos / (double) EXEMPLOS_PARA_UM_BOM_COMECO) * 25;

        int aprovadas = contar(Evento.EXEMPLO_APROVADO, ha14, fim);
        int corrigidas = contar(Evento.EXEMPLO_CORRIGIDO, ha14, fim);
        int amostra = aprovadas + corrigidas;
        boolean amostraBoa = amostra >= 10;
        double acerto = amostraBoa ? aprovadas / (double) amostra : -1;
        double qualidade = amostraBoa ? acerto * 25 : 12.5;
        int aprovadasAntes = contar(Evento.EXEMPLO_APROVADO, ha28, ha14);
        int corrigidasAntes = contar(Evento.EXEMPLO_CORRIGIDO, ha28, ha14);
        boolean temAntes = aprovadasAntes + corrigidasAntes >= 10;

        int conversas = contar(Evento.CONVERSA, ha7, fim);
        int falhas = contar(Evento.FALHA, ha7, fim);
        boolean conversasBastam = conversas >= 20;
        double falhasPor100 = conversasBastam ? falhas * 100.0 / conversas : -1;
        double estabilidade = !conversasBastam ? 12.5 : falhasPor100 <= 3 ? 25 : falhasPor100 <= 8 ? 18 : falhasPor100 <= 15 ? 10 : 4;
        int conversasAntes = contar(Evento.CONVERSA, somar(ha7, Janela.DIA, -7), ha7);
        int falhasAntes = contar(Evento.FALHA, somar(ha7, Janela.DIA, -7), ha7);

        int diasAtivos = 0;
        for (int d = 0; d < 7; d++) {
            Instant ini = somar(ha7, Janela.DIA, d);
            if (pontosEntre(ini, somar(ini, Janela.DIA, 1)) > 0) {
                diasAtivos++;
            }
        }
        double ritmo = diasAtivos / 7.0 * 25;

        double nota = volume + qualidade + estabilidade + ritmo;
        String[] nomes = {"volume de exemplos", "taxa de acerto", "estabilidade", "ritmo"};
        double[] valores = {volume, qualidade, estabilidade, ritmo};
        int pior = 0;
        for (int i = 1; i < 4; i++) {
            if (valores[i] < valores[pior]) {
                pior = i;
            }
        }

        StringBuilder r = new StringBuilder("Vale a pena continuar o treinamento? Nota ").append(Math.round(nota)).append(" de 100.\n");
        r.append("- Volume: ").append(exemplos).append(" exemplos aprovados ou corrigidos (").append(Math.round(volume)).append("/25). ")
                .append(faixaDeExemplos(exemplos)).append('\n');
        if (amostraBoa) {
            r.append("- Acerto: ").append(Math.round(acerto * 100)).append("% das respostas avaliadas nos últimos 14 dias foram aprovadas (").append(aprovadas)
                    .append(" boas, ").append(corrigidas).append(" corrigidas; ").append(Math.round(qualidade)).append("/25)")
                    .append(temAntes ? ", antes eram " + Math.round(100.0 * aprovadasAntes / (aprovadasAntes + corrigidasAntes)) + "%" : "").append(".\n");
        } else {
            r.append("- Acerto: amostra pequena (").append(amostra).append(" avaliações em 14 dias; preciso de 10). Diga \"essa resposta foi boa\" ou \"o certo era: ...\" ao longo do dia (12/25, neutro).\n");
        }
        if (conversasBastam) {
            r.append("- Estabilidade: ").append(formatar(falhasPor100)).append(" falhas a cada 100 conversas na última semana (").append(Math.round(estabilidade)).append("/25)")
                    .append(conversasAntes >= 20 ? ", na semana anterior eram " + formatar(falhasAntes * 100.0 / conversasAntes) : "").append(".\n");
        } else {
            r.append("- Estabilidade: só ").append(conversas).append(" conversas na última semana; preciso de 20 para medir as falhas (12/25, neutro).\n");
        }
        r.append("- Ritmo: aprendeu algo em ").append(diasAtivos).append(" dos últimos 7 dias (").append(Math.round(ritmo)).append("/25).\n");
        r.append(nota >= 70 && exemplos >= EXEMPLOS_PARA_UM_BOM_COMECO ? "Veredito: vale a pena seguir, e já dá para testar o ajuste fino (treino/LEIA-ME.md).\n"
                : nota >= 70 ? "Veredito: vale a pena seguir; o ritmo e a qualidade estão bons, mas continue juntando exemplos até uns " + EXEMPLOS_PARA_UM_BOM_COMECO + " antes do ajuste fino.\n"
                : nota >= 45 ? "Veredito: vale a pena continuar coletando; ainda é cedo para o ajuste fino. O que mais pesa contra: " + nomes[pior] + ".\n"
                : "Veredito: ainda há pouco sinal para decidir. Continue se for usar o Jarvis no dia a dia; o que mais pesa contra: " + nomes[pior] + ".\n");
        r.append("\n| Pilar | Nota | Situação |\n|---|---|---|\n");
        r.append("| Volume | ").append(Math.round(volume)).append("/25 | ").append(exemplos).append(" exemplos |\n");
        r.append("| Acerto | ").append(Math.round(qualidade)).append("/25 | ").append(amostraBoa ? Math.round(acerto * 100) + "% aprovadas em 14 dias" : "amostra pequena (" + amostra + " de 10)").append(" |\n");
        r.append("| Estabilidade | ").append(Math.round(estabilidade)).append("/25 | ").append(conversasBastam ? formatar(falhasPor100) + " falhas por 100 conversas" : conversas + " de 20 conversas na semana").append(" |\n");
        r.append("| Ritmo | ").append(Math.round(ritmo)).append("/25 | ").append(diasAtivos).append(" de 7 dias ativos |\n");
        r.append("| NOTA | ").append(Math.round(nota)).append("/100 | ").append(nota >= 70 ? "vale seguir" : nota >= 45 ? "coletar mais" : "pouco sinal; pesa: " + nomes[pior]).append(" |\n\n");
        r.append("Alcance prático: o ajuste fino de um modelo pequeno com dados seus melhora o jeito de responder, o vocabulário, o uso das ferramentas e o que ele sabe sobre você; ")
                .append("não aumenta o raciocínio nem o conhecimento geral. Esta nota é uma régua de acompanhamento e não mede inteligência: ")
                .append("para saber se o treino funcionou, guarde 20 perguntas fixas e compare as respostas antes e depois.\n");
        return r.toString();
    }

    private static String faixaDeExemplos(int n) {
        if (n < 50) {
            return "Abaixo de 50, um ajuste fino quase não muda nada.";
        }
        if (n < EXEMPLOS_PARA_UM_BOM_COMECO) {
            return "Entre 50 e " + EXEMPLOS_PARA_UM_BOM_COMECO + " já dá para testar o efeito no tom e no formato.";
        }
        if (n < 1000) {
            return "Já é um bom começo; perto de 1000 o efeito fica consistente.";
        }
        return "Volume bom para um ajuste fino consistente.";
    }

    /** Visão geral: as três janelas e o veredito. */
    public String visaoGeral(IntSupplier exemplosGuardados) {
        int totalDosDias = 0;
        for (int v : pontos(Janela.DIA)) {
            totalDosDias += v;
        }
        if (totalDosDias == 0) {
            return relatorio(Janela.DIA) + "\n" + valeAPenaContinuar(exemplosGuardados.getAsInt());
        }
        return relatorio(Janela.DEZ_MINUTOS) + "\n" + relatorio(Janela.HORA) + "\n" + relatorio(Janela.DIA) + "\n" + valeAPenaContinuar(exemplosGuardados.getAsInt());
    }
}
