package com.jarvis.infrastructure.tool;

import com.jarvis.domain.github.GitHubGateway;
import com.jarvis.domain.github.NovoRepositorio;
import com.jarvis.domain.github.RepositorioCriado;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import static com.jarvis.infrastructure.tool.ToolSupport.executar;

/**
 * Tenente GitHub: cria repositórios no perfil do dono do token configurado.
 */
@Component
public class TenenteGitHubTools {

    private final GitHubGateway gitHub;

    public TenenteGitHubTools(GitHubGateway gitHub) {
        this.gitHub = gitHub;
    }

    @Tool("Cria um repositório novo no GitHub do usuário. Só chame depois de o usuário confirmar o nome e a visibilidade.")
    public String criarRepositorioGitHub(
            @P("Nome do repositório: letras, números, '.', '-' e '_', sem espaços") String nome,
            @P("Descrição curta do repositório; pode ficar vazia") String descricao,
            @P("true para repositório privado, false para público") boolean privado) {
        return executar("criarRepositorioGitHub", () -> {
            RepositorioCriado criado = gitHub.criarRepositorio(new NovoRepositorio(nome, descricao, privado));
            return "Repositório criado: " + criado.nomeCompleto()
                    + (criado.privado() ? " (privado)" : " (público)") + " - " + criado.url();
        });
    }
}
