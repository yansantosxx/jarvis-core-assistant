package com.jarvis.infrastructure.tool;

import com.jarvis.domain.memoria.CategoriaMemoria;
import com.jarvis.domain.memoria.Memoria;
import com.jarvis.domain.memoria.MemoriaService;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

import static com.jarvis.infrastructure.tool.ToolSupport.executar;

/**
 * Tenente Memória: guarda, busca e esquece o que o Jarvis sabe sobre o usuário.
 */
@Component
public class TenenteMemoriaTools {

    private final MemoriaService memoria;

    public TenenteMemoriaTools(MemoriaService memoria) {
        this.memoria = memoria;
    }

    @Tool("Guarda na memória de longo prazo algo estável sobre o usuário: preferência, fato, rotina, pessoa ou meta. "
            + "Use quando o usuário contar algo que continuará valendo, ou pedir para lembrar. "
            + "Nunca use para senhas, chaves, CPF ou cartões: o pedido é recusado.")
    public String lembrarSobreUsuario(
            @P("Uma frase curta e objetiva, escrita em terceira pessoa. Ex.: 'Prefere reuniões à tarde'") String texto,
            @P("PREFERENCIA, FATO, ROTINA, PESSOA ou META") String categoria) {
        return executar("lembrarSobreUsuario", () -> {
            MemoriaService.Resultado resultado = memoria.lembrar(texto, CategoriaMemoria.de(categoria));
            return resultado.nova()
                    ? "Guardado: " + linha(resultado.memoria())
                    : "Já sabia disso: " + linha(resultado.memoria());
        });
    }

    @Tool("Esquece uma memória do usuário pelo ID, por exemplo MEM-003.")
    public String esquecerMemoria(@P("ID da memória") String id) {
        return executar("esquecerMemoria", () -> "Esquecido: " + linha(memoria.esquecer(id)));
    }

    @Tool("Lista tudo o que o Jarvis sabe sobre o usuário, da memória mais recente para a mais antiga.")
    public String listarMemorias() {
        return executar("listarMemorias", () -> formatar(memoria.listar(), "Ainda não guardei nada sobre o usuário."));
    }

    @Tool("Busca na memória do usuário por palavras-chave, quando o resumo do prompt não trouxer o que precisa.")
    public String buscarNasMemorias(@P("Palavras-chave da busca") String consulta) {
        return executar("buscarNasMemorias", () ->
                formatar(memoria.buscar(consulta, 8), "Nenhuma memória combina com essa busca."));
    }

    private static String formatar(List<Memoria> lista, String mensagemVazia) {
        if (lista.isEmpty()) {
            return mensagemVazia;
        }
        return lista.stream().map(TenenteMemoriaTools::linha).collect(Collectors.joining("\n"));
    }

    private static String linha(Memoria m) {
        return "%s | %s | %s".formatted(m.id(), m.categoria().titulo(), m.texto());
    }
}
