package com.jarvis.infrastructure.tool;

import com.jarvis.application.service.TemasDePesquisa;
import com.jarvis.infrastructure.web.ServicoDeWeb;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.function.Consumer;

import static com.jarvis.infrastructure.tool.ToolSupport.executar;

/** Tenente Web: pesquisa na internet (Google, se configurado; DuckDuckGo e Wikipédia sem chave) e lê páginas. */
@Component
public class TenenteWebTools {

    private final ServicoDeWeb web;

    private Consumer<String> aoPesquisar = consulta -> { };

    public TenenteWebTools(ServicoDeWeb web) {
        this.web = web;
    }

    /** Quem quer saber o que o usuário pesquisa (o resumo da manhã usa o assunto mais pesquisado). */
    @Autowired(required = false)
    void lembrarPesquisasEm(TemasDePesquisa temas) {
        this.aoPesquisar = temas::anotar;
    }

    @Tool("Pesquisa na internet e devolve até 5 resultados (título, endereço e resumo). Use para fatos atuais, notícias, "
            + "preços, clima, receitas, calorias e qualquer coisa que você não saiba com certeza.")
    public String pesquisarNaWeb(@P("Frase de busca curta, como se digitasse no Google") String consulta) {
        return executar("pesquisarNaWeb", () -> {
            aoPesquisar.accept(consulta);
            return web.pesquisar(consulta);
        });
    }

    @Tool("Abre uma página da internet (endereço http ou https, de preferência um que veio da pesquisa) e devolve o texto dela. "
            + "Use quando o resumo da pesquisa não bastar.")
    public String lerPaginaDaWeb(@P("Endereço completo da página") String endereco) {
        return executar("lerPaginaDaWeb", () -> web.lerPagina(endereco));
    }
}
