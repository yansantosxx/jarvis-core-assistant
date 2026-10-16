package com.jarvis.infrastructure.tool;

import com.jarvis.domain.conhecimento.ConhecimentoService;
import com.jarvis.domain.conhecimento.Fonte;
import com.jarvis.domain.conhecimento.TrechoEncontrado;
import com.jarvis.infrastructure.conhecimento.PastaDeConhecimento;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static com.jarvis.infrastructure.tool.ToolSupport.executar;

/**
 * Tenente Conhecimento: busca nos documentos e notas do usuário (RAG) e guarda notas novas.
 */
@Component
public class TenenteConhecimentoTools {

    private static final int TAMANHO_MAXIMO_DO_TRECHO = 700;

    private final ConhecimentoService conhecimento;
    private final Path pasta;

    public TenenteConhecimentoTools(ConhecimentoService conhecimento, PastaDeConhecimento pastaDeConhecimento) {
        this.conhecimento = conhecimento;
        this.pasta = pastaDeConhecimento.caminho();
    }

    @Tool("Busca nos documentos e notas do usuário os trechos mais relevantes para uma pergunta. "
            + "Use quando o usuário perguntar sobre o que anotou, escreveu ou guardou.")
    public String buscarNosMeusDocumentos(@P("A pergunta ou os termos da busca") String consulta) {
        return executar("buscarNosMeusDocumentos", () -> {
            List<TrechoEncontrado> achados = conhecimento.buscar(consulta, 4);
            if (achados.isEmpty()) {
                return "Nenhum trecho relevante nos documentos do usuário.";
            }
            return achados.stream()
                    .map(a -> "[" + a.fonte() + "] " + cortar(a.texto()))
                    .collect(Collectors.joining("\n---\n"));
        });
    }

    @Tool("Guarda uma nota de texto nos documentos do usuário, com um título. Serve para anotações mais longas "
            + "que uma frase (atas, ideias, listas). Para um fato curto sobre o usuário, use a memória.")
    public String anotar(@P("Título curto da nota") String titulo, @P("Texto da nota") String texto) {
        return executar("anotar", () -> {
            Fonte fonte = conhecimento.anotar(titulo, texto);
            return "Nota guardada: " + fonte.nome() + " (" + fonte.trechos() + " trecho(s)).";
        });
    }

    @Tool("Lê de novo a pasta de documentos do usuário e atualiza a busca com arquivos novos, alterados ou apagados.")
    public String atualizarIndiceDaPasta() {
        return executar("atualizarIndiceDaPasta", () -> {
            ConhecimentoService.Resumo r = conhecimento.sincronizarPasta(pasta);
            return "Pasta lida: %d arquivo(s), %d atualizado(s), %d removido(s), %d trecho(s) no total%s."
                    .formatted(r.arquivos(), r.atualizados(), r.removidos(), r.trechos(),
                            r.comSemantico() ? "" : " (busca só por palavras: embeddings indisponíveis)");
        });
    }

    @Tool("Lista os documentos e notas que o Jarvis conhece.")
    public String listarFontes() {
        return executar("listarFontes", () -> {
            List<Fonte> fontes = conhecimento.listarFontes();
            if (fontes.isEmpty()) {
                return "Nenhum documento indexado ainda.";
            }
            return fontes.stream().map(f -> f.nome() + " (" + f.trechos() + " trechos)")
                    .collect(Collectors.joining("\n"));
        });
    }

    @Tool("Esquece um documento ou nota (só do índice do Jarvis; arquivos da pasta não são apagados, "
            + "mas voltam a ser lidos na próxima atualização).")
    public String esquecerFonte(@P("Nome exatamente como aparece na lista de fontes") String nome) {
        return executar("esquecerFonte", () -> "Esquecida: " + nome + " (" + conhecimento.esquecerFonte(nome) + " trechos).");
    }

    private static String cortar(String texto) {
        return texto.length() <= TAMANHO_MAXIMO_DO_TRECHO ? texto : texto.substring(0, TAMANHO_MAXIMO_DO_TRECHO) + "…";
    }
}
