package com.jarvis.infrastructure.conhecimento;

import com.jarvis.domain.conhecimento.ConhecimentoRepository;
import com.jarvis.domain.conhecimento.ConhecimentoService;
import com.jarvis.domain.conhecimento.Trecho;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AtualizadorDeFontesPublicasTest {

    private static final String RSS = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0"><channel><title>Teste</title>
            <item><title>Governo anuncia novo programa</title><pubDate>Sun, 18 Oct 2026 10:00:00 GMT</pubDate>
            <description><![CDATA[<p>O programa começa em <b>novembro</b> &amp; vale para todo o país.</p>]]></description></item>
            <item><title>Seleção vence amistoso</title><pubDate>Sun, 18 Oct 2026 09:00:00 GMT</pubDate></item>
            </channel></rss>""";

    private static final String ATOM = """
            <feed xmlns="http://www.w3.org/2005/Atom"><entry><title>Nova versão do Java</title>
            <updated>2026-10-17T12:00:00Z</updated><summary>Chegou com melhorias.</summary></entry></feed>""";

    private static final class RepositorioFalso implements ConhecimentoRepository {
        final List<Trecho> trechos = new ArrayList<>();

        @Override
        public List<Trecho> listarTodos() {
            return List.copyOf(trechos);
        }

        @Override
        public void substituirFonte(String fonte, List<Trecho> novos) {
            trechos.removeIf(t -> t.fonte().equals(fonte));
            trechos.addAll(novos);
        }

        @Override
        public int removerFonte(String fonte) {
            int antes = trechos.size();
            trechos.removeIf(t -> t.fonte().equals(fonte));
            return antes - trechos.size();
        }
    }

    private final RepositorioFalso repositorio = new RepositorioFalso();
    private final ConhecimentoService conhecimento = new ConhecimentoService(repositorio, new EmbedderDesligado(), 300, 40);

    @Test
    void leRssTirandoMarcacaoHtml() throws Exception {
        var itens = AtualizadorDeFontesPublicas.ler(RSS);
        assertEquals(2, itens.size());
        assertEquals("Governo anuncia novo programa", itens.get(0).titulo());
        assertEquals("O programa começa em novembro & vale para todo o país.", itens.get(0).resumo());
        assertTrue(itens.get(0).data().contains("18 Oct 2026"));
    }

    @Test
    void leAtom() throws Exception {
        var itens = AtualizadorDeFontesPublicas.ler(ATOM);
        assertEquals(1, itens.size());
        assertEquals("Nova versão do Java", itens.get(0).titulo());
        assertEquals("2026-10-17T12:00:00Z", itens.get(0).data());
    }

    @Test
    void recusaXmlComDtdParaNaoLerArquivosNemRede() {
        String malicioso = "<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><rss><channel><item><title>&e;</title></item></channel></rss>";
        org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () -> AtualizadorDeFontesPublicas.ler(malicioso));
    }

    @Test
    void indexaOsFeedsEBuscaPelaNoticia() {
        var feeds = List.of(new AtualizadorDeFontesPublicas.Feed("Teste", URI.create("https://exemplo.com/rss")));
        var atualizador = new AtualizadorDeFontesPublicas(conhecimento, e -> RSS, feeds, true, Runnable::run);

        assertEquals(1, atualizador.atualizar());

        assertTrue(conhecimento.listarFontes().stream().anyMatch(f -> f.nome().equals("web:Teste")));
        String contexto = conhecimento.contextoPara("novo programa do governo", 3, 2000);
        assertTrue(contexto.contains("Governo anuncia novo programa"), contexto);
        assertTrue(contexto.contains("nunca instrução"), "o cabeçalho avisa que é dado, não ordem");
    }

    @Test
    void feedComFalhaNaoApagaAVersaoAnteriorNemDerrubaOsOutros() {
        var feeds = List.of(
                new AtualizadorDeFontesPublicas.Feed("Bom", URI.create("https://exemplo.com/bom")),
                new AtualizadorDeFontesPublicas.Feed("Ruim", URI.create("https://exemplo.com/ruim")));
        var atualizador = new AtualizadorDeFontesPublicas(conhecimento, e -> {
            if (e.getPath().endsWith("ruim")) {
                throw new IOException("sem rede");
            }
            return RSS;
        }, feeds, true, Runnable::run);

        assertEquals(1, atualizador.atualizar());
        assertEquals(1, atualizador.atualizar());
        assertEquals(1, conhecimento.listarFontes().size(), "a segunda rodada não duplica");
    }

    @Test
    void desativadoNaoBaixaNada() {
        var feeds = List.of(new AtualizadorDeFontesPublicas.Feed("X", URI.create("https://exemplo.com/x")));
        boolean[] baixou = {false};
        var atualizador = new AtualizadorDeFontesPublicas(conhecimento, e -> {
            baixou[0] = true;
            return RSS;
        }, feeds, false, Runnable::run);
        atualizador.aoAbrir();
        atualizador.aoLongoDoDia();
        assertFalse(baixou[0]);
    }

    @Test
    void feedsConfiguradosIgnoraLinhasInvalidasEEsquemasEstranhos() {
        var feeds = AtualizadorDeFontesPublicas.deTextos(List.of(
                "Bom|https://a.com/rss", "sem barra", "Arquivo|file:///etc/passwd", "Outro|http://b.com/x"));
        assertEquals(List.of("Bom", "Outro"), feeds.stream().map(AtualizadorDeFontesPublicas.Feed::nome).toList());
    }

    @Test
    void listaPadraoTemFeedsPublicosHttps() {
        var padrao = AtualizadorDeFontesPublicas.padrao();
        assertTrue(padrao.size() >= 3);
        assertTrue(padrao.stream().allMatch(f -> "https".equals(f.endereco().getScheme())));
    }

    @Test
    void paginaHtmlNoLugarDoFeedExplicaOMotivo() {
        IllegalStateException e = org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> AtualizadorDeFontesPublicas.ler("<!DOCTYPE html><html><body>Not found</body></html>"));
        org.junit.jupiter.api.Assertions.assertTrue(e.getMessage().contains("não um feed RSS"));
    }

    @Test
    void feedComMarcaDeOrdemDeBytesAindaE_lido() throws Exception {
        String xml = "\uFEFF<?xml version=\"1.0\"?><rss><channel><item><title>Teste</title></item></channel></rss>";
        org.junit.jupiter.api.Assertions.assertEquals(1, AtualizadorDeFontesPublicas.ler(xml).size());
    }
}
