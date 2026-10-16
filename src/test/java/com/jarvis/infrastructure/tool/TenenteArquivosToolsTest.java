package com.jarvis.infrastructure.tool;

import com.jarvis.infrastructure.arquivos.ServicoDeArquivos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertTrue;

class TenenteArquivosToolsTest {

    @Test
    void funcionaEExplicaRecusasEmTexto(@TempDir Path raiz) throws IOException {
        Files.writeString(raiz.resolve("lista.txt"), "ovos, leite");
        TenenteArquivosTools t = new TenenteArquivosTools(new ServicoDeArquivos(raiz, ZoneOffset.UTC));

        assertTrue(t.listarArquivos("").contains("lista.txt"));
        assertTrue(t.lerArquivo("lista.txt").contains("ovos"));
        assertTrue(t.buscarArquivos("leite").contains("lista.txt"));
        assertTrue(t.criarPasta("novas").contains("Pasta criada"));
        assertTrue(t.moverArquivo("lista.txt", "novas").contains("Movido"));
        assertTrue(t.organizarPastaPorTipo("novas", false).length() > 0);
        // recusas viram texto, não exceção
        assertTrue(t.lerArquivo("../fora.txt").contains("sai da pasta"), t.lerArquivo("../fora.txt"));
        assertTrue(t.moverArquivo("nao-existe", "x").contains("Não encontrei"));
    }
}
