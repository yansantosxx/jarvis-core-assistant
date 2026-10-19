package com.jarvis.infrastructure.tool;

import com.jarvis.domain.documento.Proposta;
import com.jarvis.domain.documento.RascunhoDoDocumento;
import com.jarvis.domain.financa.Dinheiro;
import com.jarvis.infrastructure.documento.ServicoDeDocumentos;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.Locale;

import static com.jarvis.infrastructure.tool.ToolSupport.executar;

/**
 * Tenente Documentos: conduz uma entrevista curta e monta orçamentos e propostas comerciais em PDF (Downloads), com layout A, B ou C
 * e cores à escolha. O estado da entrevista fica no {@link RascunhoDoDocumento}: cada resposta já traz a próxima pergunta.
 */
@Component
public class TenenteDocumentosTools {

    private final ServicoDeDocumentos documentos;
    private final RascunhoDoDocumento rascunho;
    private final Proposta.Parte emissor;

    public TenenteDocumentosTools(ServicoDeDocumentos documentos, RascunhoDoDocumento rascunho, Proposta.Parte emissor) {
        this.documentos = documentos;
        this.rascunho = rascunho;
        this.emissor = emissor;
    }

    @Tool("Começa um orçamento ou uma proposta comercial novos (apaga o rascunho anterior). Devolve a primeira pergunta que você deve fazer ao usuário. Chame assim que ele pedir o documento, ANTES de gerar qualquer coisa.")
    public String iniciarDocumento(@P("'orcamento' ou 'proposta' (proposta comercial)") String tipo) {
        return executar("iniciarDocumento", () -> {
            Proposta.Tipo t = tipo != null && tipo.toLowerCase(Locale.ROOT).contains("prop") ? Proposta.Tipo.PROPOSTA : Proposta.Tipo.ORCAMENTO;
            rascunho.iniciar(t);
            return "Rascunho de " + t.rotulo().toLowerCase(Locale.ROOT) + " criado. " + rascunho.proximaPergunta();
        });
    }

    @Tool("Anota as respostas do usuário no rascunho. Escreva uma linha 'campo: valor' para cada resposta. Campos: cliente, contato, titulo, apresentacao, escopo, itens, desconto, etapas, prazo, pagamento, validade, observacoes, layout (A, B ou C), cor, corDosCampos. Itens: uma linha por item, 'descrição | quantidade | valor unitário'. Para pular um campo opcional use o valor 'pular'. Devolve a próxima pergunta.")
    public String preencherDocumento(@P("Linhas 'campo: valor'. Exemplo: cliente: Padaria Pão e Prosa\\nitens:\\nLogotipo | 1 | 850,00") String campos) {
        return executar("preencherDocumento", () -> rascunho.preencher(campos));
    }

    @Tool("Mostra o que já foi respondido, o que falta e a próxima pergunta do rascunho em andamento.")
    public String situacaoDoDocumento() {
        return executar("situacaoDoDocumento", rascunho::situacao);
    }

    @Tool("Gera o PDF do rascunho e salva em Downloads. Só chame depois que o usuário confirmar o resumo. Depois de gerar, dá para mudar layout ou cor com preencherDocumento e chamar de novo para refazer.")
    public String gerarDocumento() {
        return executar("gerarDocumento", () -> {
            RascunhoDoDocumento.Montagem m = rascunho.montar(numero(), documentos.hoje(), emissor);
            Path arquivo = documentos.salvar(m.proposta(), m.estilo());
            rascunho.marcarComoGerado();
            Proposta p = m.proposta();
            String aviso = emissor.nome().isEmpty()
                    ? " O cabeçalho saiu sem o nome da sua empresa: configure jarvis.documentos.emissor.nome (ou JARVIS_EMISSOR_NOME) para ele aparecer."
                    : "";
            return p.tipo().rotulo() + " " + p.numero() + " salvo em " + arquivo + ". Cliente: " + p.cliente().nome() + ". Total: "
                    + Dinheiro.formatar(p.totalEmCentavos()) + " em " + p.itens().size() + " item(ns)"
                    + (p.descontoEmCentavos() > 0 ? ", com desconto de " + Dinheiro.formatar(p.descontoEmCentavos()) : "")
                    + ". Layout " + m.estilo().layout() + ", cor " + m.estilo().corPrincipal() + ". Válido até " + p.validoAte().getDayOfMonth() + "/"
                    + p.validoAte().getMonthValue() + "/" + p.validoAte().getYear() + ". Diga ao usuário que pode pedir outro layout (A, B ou C) ou outra cor para refazer." + aviso;
        });
    }

    @Tool("Descarta o rascunho em andamento, se o usuário desistir do documento.")
    public String cancelarDocumento() {
        return executar("cancelarDocumento", () -> {
            rascunho.cancelar();
            return "Rascunho descartado.";
        });
    }

    private String numero() {
        return documentos.proximoNumero(rascunho.tipo());
    }
}
