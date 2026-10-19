package com.jarvis.infrastructure.arquivos;

import com.jarvis.domain.RegraDeNegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServicoDeArquivosTest {

    private static ServicoDeArquivos servico(Path raiz) {
        return new ServicoDeArquivos(raiz, ZoneOffset.UTC);
    }

    @Test
    void listaLeEBuscaDentroDaPasta(@TempDir Path raiz) throws IOException {
        Files.writeString(raiz.resolve("notas.txt"), "Reunião com o contador na terça");
        Files.createDirectories(raiz.resolve("fotos"));
        Files.writeString(raiz.resolve("fotos/viagem.txt"), "praia");
        ServicoDeArquivos s = servico(raiz);

        String lista = s.listar("");
        assertTrue(lista.indexOf("fotos") < lista.indexOf("notas.txt"), lista); // pastas primeiro
        assertEquals("Reunião com o contador na terça", s.ler("notas.txt"));
        assertTrue(s.buscar("contador").contains("notas.txt"));
        assertTrue(s.buscar("viagem").contains("viagem.txt"));
        assertTrue(s.buscar("inexistente123").startsWith("Não achei"));
    }

    @Test
    void naoSaiDaPastaDeNenhumJeito(@TempDir Path base) throws IOException {
        Path raiz = Files.createDirectories(base.resolve("jarvis"));
        Files.writeString(base.resolve("segredo.txt"), "fora");
        ServicoDeArquivos s = servico(raiz);

        assertThrows(RegraDeNegocioException.class, () -> s.ler("../segredo.txt"));
        assertThrows(RegraDeNegocioException.class, () -> s.listar(".."));
        assertThrows(RegraDeNegocioException.class, () -> s.ler("/etc/passwd"));
        assertThrows(RegraDeNegocioException.class, () -> s.ler("C:\\Windows\\win.ini"));
        assertThrows(RegraDeNegocioException.class, () -> s.criarPasta("../fora"));
        assertThrows(RegraDeNegocioException.class, () -> s.mover("../segredo.txt", "x"));
        assertFalse(Files.exists(base.resolve("fora")));
    }

    @Test
    void linkSimbolicoParaForaNaoVaza(@TempDir Path base) throws IOException {
        Path raiz = Files.createDirectories(base.resolve("jarvis"));
        Files.writeString(base.resolve("segredo.txt"), "fora");
        try {
            Files.createSymbolicLink(raiz.resolve("atalho.txt"), base.resolve("segredo.txt"));
        } catch (UnsupportedOperationException | IOException e) {
            return; // sistema sem links simbólicos: nada a testar
        }
        ServicoDeArquivos s = servico(raiz);

        assertThrows(RegraDeNegocioException.class, () -> s.ler("atalho.txt"));
        assertFalse(s.buscar("fora").contains("atalho"));
    }

    @Test
    void soLeTextoEExplicaOQueNaoLe(@TempDir Path raiz) throws IOException {
        Files.write(raiz.resolve("contrato.pdf"), new byte[]{1, 2, 3});
        Files.writeString(raiz.resolve("grande.txt"), "a".repeat(9000));

        RegraDeNegocioException pdf = assertThrows(RegraDeNegocioException.class, () -> servico(raiz).ler("contrato.pdf"));
        String grande = servico(raiz).ler("grande.txt");

        assertTrue(pdf.getMessage().contains("PDF"), pdf.getMessage());
        assertTrue(grande.contains("cortado"), grande.substring(grande.length() - 80));
    }

    @Test
    void moverNuncaSobrescreveNemApaga(@TempDir Path raiz) throws IOException {
        Files.writeString(raiz.resolve("a.txt"), "A");
        Files.writeString(raiz.resolve("b.txt"), "B");
        Files.createDirectories(raiz.resolve("docs"));
        ServicoDeArquivos s = servico(raiz);

        assertThrows(RegraDeNegocioException.class, () -> s.mover("a.txt", "b.txt"));
        assertEquals("B", Files.readString(raiz.resolve("b.txt")));
        s.mover("a.txt", "docs"); // para dentro da pasta
        assertEquals("A", Files.readString(raiz.resolve("docs/a.txt")));
        s.mover("b.txt", "novo/b-renomeado.txt");
        assertTrue(Files.exists(raiz.resolve("novo/b-renomeado.txt")));
        assertThrows(RegraDeNegocioException.class, () -> s.mover("docs", "docs/dentro"));
    }

    @Test
    void organizarPorTipoPrimeiroMostraOPlanoDepoisAplica(@TempDir Path raiz) throws IOException {
        Files.writeString(raiz.resolve("foto.png"), "x");
        Files.writeString(raiz.resolve("planilha.xlsx"), "x");
        Files.writeString(raiz.resolve("texto.txt"), "x");
        ServicoDeArquivos s = servico(raiz);

        String plano = s.organizarPorTipo("", false);
        assertTrue(plano.contains("nada foi movido"), plano);
        assertTrue(Files.exists(raiz.resolve("foto.png")));

        String feito = s.organizarPorTipo("", true);
        assertTrue(feito.contains("3 movidos"), feito);
        assertFalse(Files.exists(raiz.resolve("foto.png")));
        try (var itens = Files.walk(raiz)) {
            assertEquals(3, itens.filter(Files::isRegularFile).count());
        }
    }

    @Test
    void recebeArquivoDeForaSemSobrescreverELePdf(@TempDir Path raiz, @TempDir Path fora) throws Exception {
        ServicoDeArquivos s = servico(raiz);
        s.usarLeitorDeDocumentos(new LeitorDeDocumentos(null));
        Path original = fora.resolve("boleto.pdf");
        Files.copy(Path.of("src/test/resources/pdf/boleto-reportlab.pdf"), original);

        Path primeira = s.receber(original);
        Path segunda = s.receber(original);

        assertEquals(raiz.resolve("recebidos/boleto.pdf").toAbsolutePath().normalize(), primeira);
        assertEquals("boleto (2).pdf", segunda.getFileName().toString());
        assertTrue(Files.exists(original), "o original não é tocado");
        String lido = s.ler("recebidos/boleto.pdf");
        assertTrue(lido.startsWith("(texto do PDF)") && lido.contains("R$ 287,43"), lido);
    }

    @Test
    void semLeitorDeDocumentosPdfViraExplicacao(@TempDir Path raiz) throws Exception {
        Files.copy(Path.of("src/test/resources/pdf/boleto-reportlab.pdf"), raiz.resolve("b.pdf"));

        RegraDeNegocioException e = assertThrows(RegraDeNegocioException.class, () -> servico(raiz).ler("b.pdf"));

        assertTrue(e.getMessage().contains("PDF"), e.getMessage());
    }
}
