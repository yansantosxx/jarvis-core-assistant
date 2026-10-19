package com.jarvis.infrastructure.tool;

import com.jarvis.infrastructure.sandbox.ServicoDeSandbox;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import static com.jarvis.infrastructure.tool.ToolSupport.executar;

/** Tenente Sandbox: roda código de verdade numa caixa isolada (Docker), sem rede e sem enxergar o resto do computador. */
@Component
public class TenenteSandboxTools {

    private final ServicoDeSandbox sandbox;

    public TenenteSandboxTools(ServicoDeSandbox sandbox) {
        this.sandbox = sandbox;
    }

    @Tool("Diz se a sandbox está pronta para rodar código (Docker aberto, imagem baixada) e quais são os limites. Chame quando o usuário perguntar se você consegue rodar código.")
    public String estadoDaSandbox() {
        return executar("estadoDaSandbox", sandbox::estado);
    }

    @Tool("Executa código Python de verdade na sandbox isolada e devolve a saída real (print) ou o erro. Sem internet. Use print() para mostrar resultados.")
    public String executarPython(@P("Código Python completo") String codigo) {
        return executar("executarPython", () -> sandbox.executarPython(codigo));
    }

    @Tool("Executa um comando de terminal Linux (sh) dentro da sandbox isolada, na pasta da sandbox. Sem internet.")
    public String executarComando(@P("Comando, por exemplo: ls -la ou python teste.py") String comando) {
        return executar("executarComando", () -> sandbox.executarComando(comando));
    }

    @Tool("Roda um arquivo .py ou .sh que já está na pasta da sandbox.")
    public String executarArquivoDaSandbox(@P("Caminho do arquivo dentro da sandbox") String caminho) {
        return executar("executarArquivoDaSandbox", () -> sandbox.executarArquivo(caminho));
    }

    @Tool("Grava um arquivo de texto (código, dados, anúncio) na pasta da sandbox; sobrescreve se já existir.")
    public String escreverNaSandbox(@P("Caminho relativo, por exemplo: anuncio.md") String caminho,
                                    @P("Conteúdo completo do arquivo") String conteudo) {
        return executar("escreverNaSandbox", () -> sandbox.escrever(caminho, conteudo));
    }

    @Tool("Lê um arquivo de texto da pasta da sandbox.")
    public String lerDaSandbox(@P("Caminho relativo dentro da sandbox") String caminho) {
        return executar("lerDaSandbox", () -> sandbox.ler(caminho));
    }

    @Tool("Lista os arquivos da pasta da sandbox.")
    public String listarSandbox() {
        return executar("listarSandbox", sandbox::listar);
    }
}
