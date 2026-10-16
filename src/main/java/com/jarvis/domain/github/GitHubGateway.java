package com.jarvis.domain.github;

/**
 * Porta para o GitHub. A implementação (org.kohsuke:github-api) fica na infraestrutura.
 */
public interface GitHubGateway {

    /**
     * Cria o repositório no perfil do dono do token.
     *
     * @throws FalhaGitHubException se o token não estiver configurado ou a API recusar o pedido
     */
    RepositorioCriado criarRepositorio(NovoRepositorio pedido);
}
