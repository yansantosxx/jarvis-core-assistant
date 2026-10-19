package com.jarvis.infrastructure.tool;

import com.jarvis.domain.documento.LeitorDeCampos;
import com.jarvis.domain.documento.Proposta;
import com.jarvis.domain.financa.Dinheiro;
import com.jarvis.infrastructure.documento.ServicoDeDocumentos;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

import static com.jarvis.infrastructure.tool.ToolSupport.executar;

/** Tenente Documentos: monta orçamentos e propostas comerciais em PDF e os salva na pasta Downloads. */
@Component
public class TenenteDocumentosTools {

    private static final int VALIDADE_PADRAO = 15;

    private final ServicoDeDocumentos documentos;
    private final Proposta.Parte emissor;

    public TenenteDocumentosTools(ServicoDeDocumentos documentos, Proposta.Parte emissor) {
        this.documentos = documentos;
        this.emissor = emissor;
    }

    @Tool("Cria um ORÇAMENTO em PDF (cliente, itens com quantidade e valor, total) e salva na pasta Downloads. Use quando o usuário pedir só um orçamento ou uma cotação de preços.")
    public String gerarOrcamento(
            @P("Nome do cliente") String cliente,
            @P("Contato ou documento do cliente (e-mail, telefone, CNPJ/CPF); vazio se não informado") String contatoDoCliente,
            @P("Título curto do que está sendo orçado, por exemplo 'Identidade visual e cardápio digital'") String titulo,
            @P("Itens, um por linha, no formato: descrição | quantidade | valor unitário. Exemplo: Logotipo | 1 | 850,00") String itens,
            @P("Desconto total em reais; vazio ou 0 se não houver") String desconto,
            @P("Prazo de entrega, por exemplo '10 dias úteis'; vazio se não informado") String prazo,
            @P("Forma de pagamento, por exemplo '50% na aprovação e 50% na entrega'; vazio se não informado") String pagamento,
            @P("Validade do orçamento em dias; vazio = 15") String validadeEmDias,
            @P("Observações, uma por linha; vazio se não houver") String observacoes) {
        return executar("gerarOrcamento", () -> salvar(Proposta.Tipo.ORCAMENTO, cliente, contatoDoCliente, titulo, "", "", itens, desconto,
                "", prazo, pagamento, validadeEmDias, observacoes));
    }

    @Tool("Cria uma PROPOSTA COMERCIAL completa em PDF (apresentação, escopo, cronograma, investimento, condições e aceite) e salva na pasta Downloads. Use quando o usuário pedir proposta comercial.")
    public String gerarPropostaComercial(
            @P("Nome do cliente") String cliente,
            @P("Contato ou documento do cliente (e-mail, telefone, CNPJ/CPF); vazio se não informado") String contatoDoCliente,
            @P("Título da proposta, por exemplo 'Atendimento automatizado no WhatsApp'") String titulo,
            @P("Apresentação: 2 a 4 frases sobre o problema do cliente e a solução proposta") String apresentacao,
            @P("Escopo: o que está incluído, um ponto por linha; vazio se não informado") String escopo,
            @P("Itens, um por linha, no formato: descrição | quantidade | valor unitário. Exemplo: Desenvolvimento | 40 horas | 190,00") String itens,
            @P("Etapas do cronograma, uma por linha, no formato: nome | prazo | o que será feito; vazio se não informado") String etapas,
            @P("Desconto total em reais; vazio ou 0 se não houver") String desconto,
            @P("Prazo total de entrega, por exemplo '6 semanas'; vazio se não informado") String prazo,
            @P("Forma de pagamento; vazio se não informado") String pagamento,
            @P("Validade da proposta em dias; vazio = 15") String validadeEmDias,
            @P("Observações, uma por linha; vazio se não houver") String observacoes) {
        return executar("gerarPropostaComercial", () -> salvar(Proposta.Tipo.PROPOSTA, cliente, contatoDoCliente, titulo, apresentacao, escopo,
                itens, desconto, etapas, prazo, pagamento, validadeEmDias, observacoes));
    }

    private String salvar(Proposta.Tipo tipo, String cliente, String contato, String titulo, String apresentacao, String escopo, String itens,
                          String desconto, String etapas, String prazo, String pagamento, String validade, String observacoes) {
        Proposta proposta = new Proposta(tipo, documentos.proximoNumero(tipo), documentos.hoje(), validade(validade), emissor,
                new Proposta.Parte(cliente, "", contato, ""), titulo, apresentacao, LeitorDeCampos.lista(escopo), LeitorDeCampos.itens(itens),
                LeitorDeCampos.dinheiroOpcional(desconto), LeitorDeCampos.etapas(etapas), prazo, pagamento, LeitorDeCampos.lista(observacoes));
        Path arquivo = documentos.salvar(proposta);
        String aviso = emissor.nome().isEmpty()
                ? " O cabeçalho saiu sem o nome da sua empresa: configure jarvis.documentos.emissor.nome (ou JARVIS_EMISSOR_NOME) para ele aparecer."
                : "";
        return tipo.rotulo() + " " + proposta.numero() + " salvo em " + arquivo + ". Cliente: " + proposta.cliente().nome() + ". Total: "
                + Dinheiro.formatar(proposta.totalEmCentavos()) + " em " + proposta.itens().size() + " item(ns)"
                + (proposta.descontoEmCentavos() > 0 ? ", com desconto de " + Dinheiro.formatar(proposta.descontoEmCentavos()) : "")
                + ". Válido até " + proposta.validoAte().getDayOfMonth() + "/" + proposta.validoAte().getMonthValue() + "/" + proposta.validoAte().getYear() + "." + aviso;
    }

    private static int validade(String texto) {
        if (texto == null || texto.isBlank()) {
            return VALIDADE_PADRAO;
        }
        String numeros = texto.replaceAll("\\D", "");
        if (numeros.isEmpty()) {
            throw new IllegalArgumentException("Validade inválida \"" + texto + "\". Diga o número de dias, por exemplo 15.");
        }
        return Integer.parseInt(numeros.length() > 4 ? numeros.substring(0, 4) : numeros);
    }
}
