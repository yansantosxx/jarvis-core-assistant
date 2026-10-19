package com.jarvis.domain.documento;

import com.jarvis.domain.financa.Dinheiro;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Um orçamento ou uma proposta comercial, com tudo o que vai para o PDF. Os valores ficam em centavos, como nas finanças,
 * para a conta do total nunca errar por vírgula flutuante.
 */
public record Proposta(Tipo tipo, String numero, LocalDate emissao, int validadeEmDias, Parte emissor, Parte cliente, String titulo,
                       String apresentacao, List<String> escopo, List<Item> itens, long descontoEmCentavos, List<Etapa> etapas,
                       String prazo, String pagamento, List<String> observacoes) {

    public enum Tipo {
        ORCAMENTO("Orçamento", "ORC", "Este"), PROPOSTA("Proposta comercial", "PROP", "Esta");

        private final String rotulo;
        private final String prefixo;
        private final String demonstrativo;

        Tipo(String rotulo, String prefixo, String demonstrativo) {
            this.rotulo = rotulo;
            this.prefixo = prefixo;
            this.demonstrativo = demonstrativo;
        }

        /** "Este" ou "Esta", para frases como "Esta proposta vale por 15 dias". */
        public String demonstrativo() {
            return demonstrativo;
        }

        public String rotulo() {
            return rotulo;
        }

        public String prefixo() {
            return prefixo;
        }
    }

    /** Quem emite ou quem recebe. Só o nome é obrigatório. */
    public record Parte(String nome, String documento, String contato, String endereco) {
        public Parte {
            nome = limpo(nome);
            documento = limpo(documento);
            contato = limpo(contato);
            endereco = limpo(endereco);
        }

        public static Parte vazia() {
            return new Parte("", "", "", "");
        }
    }

    public record Item(String descricao, BigDecimal quantidade, String unidade, long unitarioEmCentavos) {
        public Item {
            descricao = limpo(descricao);
            unidade = limpo(unidade);
            if (descricao.isEmpty()) {
                throw new IllegalArgumentException("Todo item precisa de uma descrição.");
            }
            if (quantidade == null || quantidade.signum() <= 0) {
                throw new IllegalArgumentException("A quantidade de \"" + descricao + "\" precisa ser maior que zero.");
            }
            if (unitarioEmCentavos < 0) {
                throw new IllegalArgumentException("O valor de \"" + descricao + "\" não pode ser negativo.");
            }
        }

        public long totalEmCentavos() {
            return quantidade.multiply(BigDecimal.valueOf(unitarioEmCentavos)).setScale(0, RoundingMode.HALF_UP).longValueExact();
        }
    }

    public record Etapa(String nome, String descricao, String prazo) {
        public Etapa {
            nome = limpo(nome);
            descricao = limpo(descricao);
            prazo = limpo(prazo);
            if (nome.isEmpty()) {
                throw new IllegalArgumentException("Toda etapa precisa de um nome.");
            }
        }
    }

    public Proposta {
        if (tipo == null || emissao == null) {
            throw new IllegalArgumentException("Faltou o tipo ou a data do documento.");
        }
        numero = limpo(numero);
        titulo = limpo(titulo);
        apresentacao = limpo(apresentacao);
        prazo = limpo(prazo);
        pagamento = limpo(pagamento);
        emissor = emissor == null ? Parte.vazia() : emissor;
        if (cliente == null || cliente.nome().isEmpty()) {
            throw new IllegalArgumentException("Faltou o nome do cliente.");
        }
        if (titulo.isEmpty()) {
            throw new IllegalArgumentException("Faltou o título (o que está sendo orçado ou proposto).");
        }
        if (itens == null || itens.isEmpty()) {
            throw new IllegalArgumentException("Informe pelo menos um item com descrição, quantidade e valor.");
        }
        if (validadeEmDias < 1 || validadeEmDias > 365) {
            throw new IllegalArgumentException("A validade precisa ficar entre 1 e 365 dias.");
        }
        escopo = escopo == null ? List.of() : List.copyOf(escopo);
        itens = List.copyOf(itens);
        etapas = etapas == null ? List.of() : List.copyOf(etapas);
        observacoes = observacoes == null ? List.of() : List.copyOf(observacoes);
        long subtotal = itens.stream().mapToLong(Item::totalEmCentavos).sum();
        if (descontoEmCentavos < 0 || descontoEmCentavos > subtotal) {
            throw new IllegalArgumentException("O desconto (" + Dinheiro.formatar(descontoEmCentavos) + ") não pode passar do subtotal ("
                    + Dinheiro.formatar(subtotal) + ").");
        }
    }

    public long subtotalEmCentavos() {
        return itens.stream().mapToLong(Item::totalEmCentavos).sum();
    }

    public long totalEmCentavos() {
        return subtotalEmCentavos() - descontoEmCentavos;
    }

    public LocalDate validoAte() {
        return emissao.plusDays(validadeEmDias);
    }

    private static String limpo(String s) {
        return s == null ? "" : s.strip().replaceAll("[ \\t]+", " ");
    }
}
