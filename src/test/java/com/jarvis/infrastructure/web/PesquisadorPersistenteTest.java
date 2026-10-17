package com.jarvis.infrastructure.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PesquisadorPersistenteTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-10-16T12:00:00Z"), ZoneOffset.UTC);

    private static String ddg(String... titulosELinks) {
        StringBuilder sb = new StringBuilder("<html><body>");
        for (int i = 0; i < titulosELinks.length; i += 3) {
            sb.append("<a class=\"result__a\" href=\"").append(titulosELinks[i + 1]).append("\">").append(titulosELinks[i])
                    .append("</a><a class=\"result__snippet\" href=\"x\">").append(titulosELinks[i + 2]).append("</a>");
        }
        return sb.append("</body></html>").toString();
    }

    private final List<URI> pedidos = new ArrayList<>();

    private PesquisadorPersistente pesquisador(ServicoDeWeb.Baixador b) {
        ServicoDeWeb.Baixador registrando = uri -> {
            pedidos.add(uri);
            return b.baixar(uri);
        };
        return new PesquisadorPersistente(new ServicoDeWeb(registrando, new ObjectMapper(), "", "", true), RELOGIO);
    }

    @Test
    void abreAsPaginasEEntregaOTrechoComADataEnaoSoOPrimeiroLink() {
        PesquisadorPersistente p = pesquisador(uri -> {
            String u = uri.toString();
            if (u.contains("duckduckgo")) {
                return ddg("Agenda de jogos", "https://93.184.216.34/santos", "Veja tudo sobre o Santos",
                        "Calendário do Santos", "https://93.184.216.35/jogos", "Datas e horários");
            }
            if (u.contains("93.184.216.34")) {
                return "<html><body><p>Menu Notícias Vídeos</p><p>Santos x Palmeiras</p><p>Domingo, 19/10 às 16h00</p><p>Campeonato Brasileiro</p></body></html>";
            }
            return "<html><body><p>Próximo jogo do Santos no Campeonato Brasileiro: Santos x Fluminense</p><p>Quarta-feira, 22/10, 21h30</p></body></html>";
        });

        PesquisadorPersistente.Achado achado = p.investigar("quando é o próximo jogo do Santos no Campeonato Brasileiro");

        assertTrue(achado.respondeAPergunta(), achado.dossie());
        assertTrue(achado.dossie().contains("19/10") && achado.dossie().contains("22/10"), achado.dossie());
        assertTrue(achado.sites().contains("93.184.216.34") && achado.sites().contains("93.184.216.35"), achado.sites().toString());
        assertTrue(pedidos.stream().anyMatch(u -> u.getHost().equals("93.184.216.34")));
        assertTrue(pedidos.stream().anyMatch(u -> u.getHost().equals("93.184.216.35")));
    }

    @Test
    void seAPrimeiraBuscaNaoBastaReformulaECompletaComOutra() {
        List<String> buscas = new ArrayList<>();
        PesquisadorPersistente p = pesquisador(uri -> {
            String u = uri.toString();
            if (u.contains("duckduckgo")) {
                buscas.add(u);
                return buscas.size() == 1
                        ? ddg("Portal genérico", "https://93.184.216.37/x", "Bem-vindo ao portal")
                        : ddg("Tabela", "https://93.184.216.38/santos", "Santos próximo jogo", "Tabela 2", "https://93.184.216.39/santos", "Santos próximo jogo");
            }
            if (u.contains("93.184.216.37")) {
                return "<html><body><p>Entre ou cadastre-se</p></body></html>";
            }
            return "<html><body><p>Santos próximo jogo: sábado 25/10 às 18h30 contra o Bahia</p></body></html>";
        });

        PesquisadorPersistente.Achado achado = p.investigar("quando é o próximo jogo do Santos");

        assertTrue(buscas.size() >= 2, "devia reformular a busca: " + buscas);
        assertTrue(buscas.get(1).contains("2026"), buscas.get(1));
        assertTrue(achado.respondeAPergunta() && achado.dossie().contains("25/10"), achado.dossie());
    }

    @Test
    void paginaQueNaoAbreNaoDerrubaAsOutras() {
        PesquisadorPersistente p = pesquisador(uri -> {
            String u = uri.toString();
            if (u.contains("duckduckgo")) {
                return ddg("Quebrada", "https://93.184.216.40/a", "resumo", "Boa", "https://93.184.216.41/b", "dólar hoje");
            }
            if (u.contains("93.184.216.40")) {
                throw new IOException("o site respondeu HTTP 500");
            }
            return "<html><body><p>Cotação do dólar hoje: R$ 5,42 na abertura</p></body></html>";
        });

        PesquisadorPersistente.Achado achado = p.investigar("qual a cotação do dólar hoje");

        assertTrue(achado.dossie().contains("5,42"), achado.dossie());
    }

    @Test
    void semInternetExplicaOMotivo() {
        PesquisadorPersistente p = pesquisador(uri -> {
            throw new IOException("sem rede");
        });
        RegraDeNegocioException e = assertThrows(RegraDeNegocioException.class, () -> p.investigar("cotação do dólar"));
        assertTrue(e.getMessage().contains("Não consegui pesquisar"), e.getMessage());
    }

    @Test
    void redesSociaisEArquivosNaoSaoAbertos() {
        assertFalse(PesquisadorPersistente.podeAbrir("https://www.youtube.com/watch?v=1"));
        assertFalse(PesquisadorPersistente.podeAbrir("https://site.com/tabela.pdf"));
        assertTrue(PesquisadorPersistente.podeAbrir("https://ge.globo.com/futebol/"));
        assertEquals("ge.globo.com", PesquisadorPersistente.siteDe("https://ge.globo.com/futebol/"));
    }

    @Test
    void termosIgnoramPalavrasDePedido() {
        assertEquals(List.of("proximo", "jogo", "santos"), PesquisadorPersistente.termosDa("me fala quando é o próximo jogo do Santos"));
    }
}
