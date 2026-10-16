package com.jarvis.infrastructure.seguranca;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProtecaoDeDiretoriosTest {

    private static boolean posix(Path p) {
        return p.getFileSystem().supportedFileAttributeViews().contains("posix");
    }

    @Test
    void naPosixTrancaPastasEArquivosExistentesENovos(@TempDir Path base) throws IOException {
        if (!posix(base)) {
            return;
        }
        Path raiz = base.resolve("privado");
        Files.createDirectories(raiz.resolve("conhecimento"));
        Path antigo = Files.writeString(raiz.resolve("conhecimento/nota.md"), "oi");
        Files.setPosixFilePermissions(antigo, PosixFilePermissions.fromString("rw-r--r--"));

        ProtecaoDeDiretorios.Relatorio r = new ProtecaoDeDiretorios(raiz, false, "eu", a -> 0, null).proteger();

        assertTrue(r.protegido());
        assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(raiz)));
        assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(raiz.resolve("conhecimento"))));
        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(antigo)));
        // o dono continua lendo e gravando: a automação não quebra
        Files.writeString(antigo, "ainda escrevo");
        assertEquals("ainda escrevo", Files.readString(antigo));
    }

    @Test
    void criaAPastaSeNaoExiste(@TempDir Path base) {
        Path raiz = base.resolve("a/b/privado");
        new ProtecaoDeDiretorios(raiz, false, "eu", a -> 0, null).proteger();
        assertTrue(Files.isDirectory(raiz));
    }

    @Test
    void naoSegueAtalhoParaForaDaPasta(@TempDir Path base) throws IOException {
        if (!posix(base)) {
            return;
        }
        Path fora = Files.writeString(base.resolve("fora.txt"), "x");
        Files.setPosixFilePermissions(fora, PosixFilePermissions.fromString("rw-r--r--"));
        Path raiz = Files.createDirectories(base.resolve("privado"));
        Files.createSymbolicLink(raiz.resolve("atalho"), fora);

        new ProtecaoDeDiretorios(raiz, false, "eu", a -> 0, null).proteger();

        assertEquals("rw-r--r--", PosixFilePermissions.toString(Files.getPosixFilePermissions(fora)));
    }

    @Test
    void noWindowsUsaIcaclsSoComUsuarioESistemaEGravaMarcador(@TempDir Path base) throws IOException {
        Path raiz = Files.createDirectories(base.resolve("privado"));
        Files.writeString(raiz.resolve("memoria.json"), "[]");
        List<List<String>> chamadas = new ArrayList<>();

        ProtecaoDeDiretorios.Relatorio r = new ProtecaoDeDiretorios(raiz, true, "PC\\yan",
                a -> { chamadas.add(a); return 0; }, null).proteger();

        assertTrue(r.protegido());
        assertEquals(2, chamadas.size());
        List<String> trancar = chamadas.get(0);
        assertEquals("icacls", trancar.get(0));
        assertTrue(trancar.contains("PC\\yan:(OI)(CI)F"));
        assertTrue(trancar.contains("*S-1-5-18:(OI)(CI)F"));
        assertTrue(trancar.contains("/inheritance:r"));
        assertFalse(trancar.stream().anyMatch(s -> s.contains("Everyone") || s.contains("Users")));
        assertTrue(chamadas.get(1).contains("/reset") && chamadas.get(1).contains("/T"));
        assertTrue(Files.exists(raiz.resolve(ProtecaoDeDiretorios.MARCADOR)));
    }

    @Test
    void noWindowsNaoRepeteOTrabalhoQuandoJaEstaProtegida(@TempDir Path base) {
        Path raiz = base.resolve("privado");
        List<List<String>> chamadas = new ArrayList<>();
        ProtecaoDeDiretorios protecao = new ProtecaoDeDiretorios(raiz, true, "PC\\yan",
                a -> { chamadas.add(a); return 0; }, null);

        protecao.proteger();
        int depoisDaPrimeira = chamadas.size();
        ProtecaoDeDiretorios.Relatorio segunda = protecao.proteger();

        assertTrue(segunda.protegido());
        assertEquals(depoisDaPrimeira, chamadas.size());
    }

    @Test
    void noWindowsRefazSeOUsuarioMudou(@TempDir Path base) {
        Path raiz = base.resolve("privado");
        List<List<String>> chamadas = new ArrayList<>();
        new ProtecaoDeDiretorios(raiz, true, "PC\\yan", a -> { chamadas.add(a); return 0; }, null).proteger();
        int antes = chamadas.size();

        new ProtecaoDeDiretorios(raiz, true, "PC\\outro", a -> { chamadas.add(a); return 0; }, null).proteger();

        assertTrue(chamadas.size() > antes);
    }

    @Test
    void falhaDoIcaclsViraAvisoENaoGravaMarcador(@TempDir Path base) {
        Path raiz = base.resolve("privado");

        ProtecaoDeDiretorios.Relatorio r = new ProtecaoDeDiretorios(raiz, true, "PC\\yan", a -> 5, null).proteger();

        assertFalse(r.protegido());
        assertTrue(r.avisos().get(0).contains("icacls falhou"));
        assertFalse(Files.exists(raiz.resolve(ProtecaoDeDiretorios.MARCADOR)));
    }

    @Test
    void excecaoNoComandoNaoDerrubaOApp(@TempDir Path base) {
        Path raiz = base.resolve("privado");

        ProtecaoDeDiretorios.Relatorio r = new ProtecaoDeDiretorios(raiz, true, "PC\\yan",
                a -> { throw new IOException("icacls não encontrado"); }, null).proteger();

        assertFalse(r.protegido());
        assertTrue(r.avisos().get(0).contains("icacls não encontrado"));
    }

    @Test
    void avisaQuandoAPastaNaoEstaNoGitignore(@TempDir Path base) throws IOException {
        Path raiz = base.resolve("data/privado");
        Path gitignore = Files.writeString(base.resolve(".gitignore"), "target/\n# data/privado/\n");

        ProtecaoDeDiretorios.Relatorio r = new ProtecaoDeDiretorios(raiz, false, "eu", a -> 0, gitignore).proteger();

        assertTrue(r.avisos().stream().anyMatch(a -> a.contains(".gitignore")));
    }

    @Test
    void naoAvisaQuandoEstaNoGitignoreOuNaoHaGitignore(@TempDir Path base) throws IOException {
        Path raiz = base.resolve("data/privado");
        Path gitignore = Files.writeString(base.resolve(".gitignore"), "target/\ndata/privado/\n");

        assertTrue(new ProtecaoDeDiretorios(raiz, false, "eu", a -> 0, gitignore).proteger().avisos().isEmpty());
        assertTrue(new ProtecaoDeDiretorios(raiz, false, "eu", a -> 0, base.resolve("nao-existe")).proteger().avisos().isEmpty());
    }

    @Test
    void avisaQuandoEstaEmPastaSincronizada(@TempDir Path base) {
        Path raiz = base.resolve("OneDrive/Documentos/jarvis/data/privado");

        ProtecaoDeDiretorios.Relatorio r = new ProtecaoDeDiretorios(raiz, false, "eu", a -> 0, null).proteger();

        assertTrue(r.avisos().stream().anyMatch(a -> a.toLowerCase().contains("onedrive")));
    }
}
