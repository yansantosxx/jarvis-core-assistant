package com.jarvis.infrastructure.arquivos;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.RegraDeNegocioException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LeitorDeDocumentosTest {

    private final ObjectMapper json = new ObjectMapper();
    private final List<JsonNode> pedidos = new ArrayList<>();
    private HttpServer servidor;

    @AfterEach
    void parar() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    /** Um Ollama de mentira que responde ao /api/chat com {@code resposta} (ou com o status dado). */
    private LeitorDeImagem ollamaFalso(int status, String resposta) throws IOException {
        servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        servidor.createContext("/api/chat", troca -> {
            pedidos.add(json.readTree(troca.getRequestBody().readAllBytes()));
            byte[] corpo = (status == 200
                    ? "{\"message\":{\"role\":\"assistant\",\"content\":" + json.writeValueAsString(resposta) + "}}"
                    : "{\"error\":\"model 'qwen2.5vl:7b' not found\"}").getBytes(StandardCharsets.UTF_8);
            troca.sendResponseHeaders(status, corpo.length);
            troca.getResponseBody().write(corpo);
            troca.close();
        });
        servidor.start();
        return new LeitorDeImagem(HttpClient.newHttpClient(), json, "http://127.0.0.1:" + servidor.getAddress().getPort(), "qwen2.5vl:7b",
                Duration.ofSeconds(5));
    }

    @Test
    void wordViraTextoComParagrafos() throws Exception {
        String t = LeitorDeDocumentos.lerDocx(Files.readAllBytes(Path.of("src/test/resources/contrato.docx")));

        assertEquals("Contrato: a empresa Ação & Cia paga R$ 1.234,56 todo dia 10.\nCláusula 1ª — prazo de 12 meses; multa de 20%.", t);
    }

    @Test
    void pdfComTextoNaoChamaOModeloDeVisao() throws Exception {
        LeitorDeDocumentos leitor = new LeitorDeDocumentos(ollamaFalso(200, "não devia ser chamado"));

        LeitorDeDocumentos.Leitura l = leitor.ler(Path.of("src/test/resources/pdf/boleto-reportlab.pdf"));

        assertTrue(l.texto().contains("R$ 287,43"));
        assertEquals("texto do PDF", l.como());
        assertTrue(pedidos.isEmpty());
    }

    @Test
    void pdfEscaneadoVaiAoModeloDeVisaoComAImagemDaPagina() throws Exception {
        LeitorDeDocumentos leitor = new LeitorDeDocumentos(ollamaFalso(200, "Documento escaneado: valor R$ 99,90"));

        LeitorDeDocumentos.Leitura l = leitor.ler(Path.of("src/test/resources/pdf/escaneado.pdf"));

        assertEquals("Documento escaneado: valor R$ 99,90", l.texto());
        assertTrue(l.como().contains("qwen2.5vl:7b"), l.como());
        JsonNode pedido = pedidos.get(0);
        assertEquals("qwen2.5vl:7b", pedido.path("model").asText());
        assertEquals("1m", pedido.path("keep_alive").asText(), "libera a placa logo para o modelo de conversa");
        byte[] imagem = Base64.getDecoder().decode(pedido.path("messages").get(0).path("images").get(0).asText());
        assertEquals(800, ImageIO.read(new ByteArrayInputStream(imagem)).getWidth());
    }

    @Test
    void printGrandeEhReduzidoAntesDeIrAoModelo(@TempDir Path pasta) throws Exception {
        BufferedImage grande = new BufferedImage(3200, 1800, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(grande, "png", png);
        Path print = pasta.resolve("print.png");
        Files.write(print, png.toByteArray());
        LeitorDeDocumentos leitor = new LeitorDeDocumentos(ollamaFalso(200, "Uma tela preta."));

        LeitorDeDocumentos.Leitura l = leitor.ler(print);

        assertEquals("Uma tela preta.", l.texto());
        byte[] enviada = Base64.getDecoder().decode(pedidos.get(0).path("messages").get(0).path("images").get(0).asText());
        BufferedImage recebida = ImageIO.read(new ByteArrayInputStream(enviada));
        assertEquals(1600, recebida.getWidth());
        assertEquals(900, recebida.getHeight());
    }

    @Test
    void modeloDeVisaoNaoBaixadoDizOComandoExato(@TempDir Path pasta) throws Exception {
        Path foto = pasta.resolve("foto.jpg");
        Files.write(foto, new byte[]{1, 2, 3});
        LeitorDeDocumentos leitor = new LeitorDeDocumentos(ollamaFalso(404, ""));

        RegraDeNegocioException e = assertThrows(RegraDeNegocioException.class, () -> leitor.ler(foto));

        assertTrue(e.getMessage().contains("ollama pull qwen2.5vl:7b"), e.getMessage());
    }

    @Test
    void semModeloDeVisaoImagemViraExplicacao(@TempDir Path pasta) throws Exception {
        Path foto = pasta.resolve("foto.png");
        Files.write(foto, new byte[]{1, 2, 3});

        RegraDeNegocioException e = assertThrows(RegraDeNegocioException.class, () -> new LeitorDeDocumentos(null).ler(foto));

        assertTrue(e.getMessage().contains("modelo de visão"), e.getMessage());
    }

    @Test
    void ollamaDesligadoViraExplicacao(@TempDir Path pasta) throws Exception {
        Path foto = pasta.resolve("foto.png");
        Files.write(foto, new byte[]{1, 2, 3});
        LeitorDeImagem semServidor = new LeitorDeImagem(HttpClient.newHttpClient(), json, "http://127.0.0.1:9", "qwen2.5vl:7b", Duration.ofSeconds(2));

        RegraDeNegocioException e = assertThrows(RegraDeNegocioException.class, () -> new LeitorDeDocumentos(semServidor).ler(foto));

        assertTrue(e.getMessage().contains("Ollama"), e.getMessage());
    }
}
