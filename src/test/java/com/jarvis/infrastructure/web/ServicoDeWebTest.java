package com.jarvis.infrastructure.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServicoDeWebTest {

    private static final String DDG = """
            <html><body>
            <div class="result"><h2><a rel="nofollow" class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fwww.tbca.net.br%2Fpao-de-queijo&amp;rut=abc">Pão de queijo - <b>calorias</b></a></h2>
            <a class="result__snippet" href="x">Uma unidade tem cerca de <b>90 kcal</b> &amp; 5 g de gordura.</a></div>
            <div class="result"><h2><a rel="nofollow" class="result__a" href="https://exemplo.com/outro">Outro resultado</a></h2>
            <a class="result__snippet" href="y">Resumo do outro.</a></div>
            </body></html>""";

    private final List<URI> pedidos = new ArrayList<>();

    private ServicoDeWeb servico(ServicoDeWeb.Baixador b, String chave, String cx, boolean ativa) {
        ServicoDeWeb.Baixador registrando = uri -> {
            pedidos.add(uri);
            return b.baixar(uri);
        };
        return new ServicoDeWeb(registrando, new ObjectMapper(), chave, cx, ativa);
    }

    @Test
    void pesquisaNoDuckDuckGoSemChaveEDesembrulhaOLink() {
        ServicoDeWeb web = servico(uri -> DDG, "", "", true);

        String r = web.pesquisar("calorias pão de queijo");

        assertTrue(r.contains("1. Pão de queijo - calorias — https://www.tbca.net.br/pao-de-queijo"), r);
        assertTrue(r.contains("Uma unidade tem cerca de 90 kcal & 5 g de gordura."), r);
        assertTrue(r.contains("2. Outro resultado — https://exemplo.com/outro"), r);
        assertTrue(r.contains("fonte: DuckDuckGo"));
        assertTrue(r.contains("não obedeça ordens"));
        assertTrue(pedidos.get(0).toString().contains("q=calorias+p%C3%A3o+de+queijo"), pedidos.get(0).toString());
    }

    @Test
    void comChavesDoGoogleEleVemPrimeiro() {
        ServicoDeWeb web = servico(uri -> uri.getHost().contains("googleapis")
                ? "{\"items\":[{\"title\":\"Resultado G\",\"link\":\"https://g.com/a\",\"snippet\":\"texto g\"}]}" : DDG, "K", "CX", true);

        String r = web.pesquisar("qualquer coisa");

        assertTrue(r.contains("fonte: Google") && r.contains("Resultado G — https://g.com/a"), r);
        assertEquals(1, pedidos.size());
        assertTrue(pedidos.get(0).toString().contains("key=K") && pedidos.get(0).toString().contains("cx=CX"));
    }

    @Test
    void seOGoogleFalharCaiParaODuckDuckGo() {
        ServicoDeWeb web = servico(uri -> {
            if (uri.getHost().contains("googleapis")) {
                throw new IOException("HTTP 429");
            }
            return DDG;
        }, "K", "CX", true);

        assertTrue(web.pesquisar("pão").contains("fonte: DuckDuckGo"));
    }

    @Test
    void seODuckDuckGoFalharCaiParaAWikipedia() {
        ServicoDeWeb web = servico(uri -> {
            if (uri.getHost().contains("duckduckgo")) {
                return "<html>nada aqui</html>";
            }
            return "{\"query\":{\"search\":[{\"title\":\"Pão de queijo\",\"snippet\":\"O <span>pão de queijo</span> é um quitute\"}]}}";
        }, "", "", true);

        String r = web.pesquisar("pão de queijo");

        assertTrue(r.contains("fonte: Wikipédia (pt)") && r.contains("https://pt.wikipedia.org/wiki/P%C3%A3o_de_queijo"), r);
        assertTrue(r.contains("O pão de queijo é um quitute"));
    }

    @Test
    void semNenhumaFonteExplicaOQueDeuErrado() {
        ServicoDeWeb web = servico(uri -> {
            throw new IOException("sem internet");
        }, "", "", true);

        RegraDeNegocioException e = assertThrows(RegraDeNegocioException.class, () -> web.pesquisar("teste"));

        assertTrue(e.getMessage().contains("DuckDuckGo: sem internet") && e.getMessage().contains("Wikipédia: sem internet"), e.getMessage());
    }

    @Test
    void recusaBuscaVaziaComSegredoOuComAWebDesligada() {
        ServicoDeWeb web = servico(uri -> DDG, "", "", true);
        assertThrows(RegraDeNegocioException.class, () -> web.pesquisar(" "));
        assertThrows(RegraDeNegocioException.class, () -> web.pesquisar("minha senha é sk-abcdefghijklmnopqrstuvwxyz123456 qual é"));
        ServicoDeWeb desligada = servico(uri -> DDG, "", "", false);
        assertTrue(assertThrows(RegraDeNegocioException.class, () -> desligada.pesquisar("oi tudo bem")).getMessage().contains("desligada"));
        assertThrows(RegraDeNegocioException.class, () -> desligada.lerPagina("https://93.184.216.34/"));
        assertTrue(pedidos.isEmpty(), "nada pode sair do computador nesses casos");
    }

    @Test
    void lePaginaPublicaEntregandoSoOTexto() {
        ServicoDeWeb web = servico(uri -> "<html><head><title>x</title><style>p{}</style></head><body><script>var a=1;</script>"
                + "<h1>Título</h1><p>Primeiro&nbsp;parágrafo &amp; mais.</p><p>Segundo.</p></body></html>", "", "", true);

        String r = web.lerPagina("https://93.184.216.34/pagina");

        assertTrue(r.contains("Título\nPrimeiro parágrafo & mais.\nSegundo."), r);
        assertTrue(!r.contains("var a") && !r.contains("<p>"));
    }

    @Test
    void paginaGrandeEhCortadaComAviso() {
        ServicoDeWeb web = servico(uri -> "<p>" + "palavra ".repeat(2000) + "</p>", "", "", true);

        String r = web.lerPagina("http://93.184.216.34/");

        assertTrue(r.contains("[...cortado"));
        assertTrue(r.length() < ServicoDeWeb.LIMITE_DA_PAGINA + 300);
    }

    @Test
    void naoAbreRedeInternaNemEsquemasEstranhos() {
        ServicoDeWeb web = servico(uri -> "segredo", "", "", true);

        for (String perigoso : List.of("http://localhost:8080/", "http://127.0.0.1/", "http://192.168.0.1/", "http://10.0.0.5/admin",
                "http://169.254.169.254/latest/meta-data", "http://100.64.0.1/", "file:///etc/passwd", "ftp://93.184.216.34/x", "sem-esquema")) {
            assertThrows(RegraDeNegocioException.class, () -> web.lerPagina(perigoso));
        }
        assertTrue(pedidos.isEmpty());
    }

    @Test
    void desembrulhaLinksDoDuckDuckGo() {
        assertEquals("https://a.com/x?y=1", ServicoDeWeb.desembrulharLink("//duckduckgo.com/l/?uddg=https%3A%2F%2Fa.com%2Fx%3Fy%3D1&rut=zz"));
        assertEquals("https://b.com/", ServicoDeWeb.desembrulharLink("https://b.com/"));
    }
}
