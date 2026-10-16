package com.jarvis.infrastructure.github;

import com.jarvis.domain.github.FalhaGitHubException;
import com.jarvis.domain.github.GitHubGateway;
import com.jarvis.domain.github.NovoRepositorio;
import com.jarvis.domain.github.RepositorioCriado;
import org.kohsuke.github.GHRepository;
import org.kohsuke.github.GitHub;
import org.kohsuke.github.GitHubBuilder;

import java.io.IOException;

/**
 * Implementação do Tenente GitHub com a biblioteca {@code org.kohsuke:github-api}.
 * O cliente é criado só na primeira chamada, então o Jarvis abre normalmente mesmo sem
 * {@code GITHUB_TOKEN}; nesse caso a ferramenta responde com uma mensagem clara.
 */
public class KohsukeGitHubGateway implements GitHubGateway {

    private final String token;
    private volatile GitHub cliente;

    public KohsukeGitHubGateway(String token) {
        this.token = token == null ? "" : token.trim();
    }

    @Override
    public RepositorioCriado criarRepositorio(NovoRepositorio pedido) {
        try {
            GHRepository repositorio = cliente()
                    .createRepository(pedido.nome())
                    .description(pedido.descricao())
                    .private_(pedido.privado())
                    .create();
            return new RepositorioCriado(
                    repositorio.getFullName(),
                    repositorio.getHtmlUrl().toString(),
                    repositorio.isPrivate());
        } catch (IOException e) {
            throw new FalhaGitHubException(
                    "O GitHub recusou a criação de '" + pedido.nome() + "': " + e.getMessage(), e);
        }
    }

    private GitHub cliente() throws IOException {
        GitHub atual = cliente;
        if (atual == null) {
            synchronized (this) {
                atual = cliente;
                if (atual == null) {
                    if (token.isEmpty()) {
                        throw new FalhaGitHubException(
                                "GITHUB_TOKEN não configurado. Defina a variável de ambiente e reinicie o Jarvis.");
                    }
                    atual = new GitHubBuilder().withOAuthToken(token).build();
                    cliente = atual;
                }
            }
        }
        return atual;
    }
}
