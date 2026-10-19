package com.jarvis.infrastructure.backup;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServicoDeBackupTest {

    /** Relógio que anda sozinho, para cada backup ter um nome diferente. */
    private static final class RelogioAndante extends Clock {
        Instant agora = Instant.parse("2026-10-16T21:00:00Z");

        void avancar(Duration d) {
            agora = agora.plus(d);
        }

        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        public Clock withZone(ZoneId z) {
            return this;
        }

        public Instant instant() {
            return agora;
        }
    }

    private final RelogioAndante relogio = new RelogioAndante();
    private int protecoes;

    private ServicoDeBackup servico(Path origem, Path destino, int manter) {
        return new ServicoDeBackup(origem, destino, manter, relogio, () -> protecoes++);
    }

    private static Path escrever(Path arquivo, String texto, Instant quando) throws IOException {
        Files.createDirectories(arquivo.getParent());
        Files.writeString(arquivo, texto, StandardCharsets.UTF_8);
        Files.setLastModifiedTime(arquivo, FileTime.from(quando));
        return arquivo;
    }

    private static List<String> entradas(Path zip) throws IOException {
        List<String> nomes = new ArrayList<>();
        try (ZipFile z = new ZipFile(zip.toFile())) {
            z.stream().map(ZipEntry::getName).forEach(nomes::add);
        }
        return nomes;
    }

    @Test
    void guardaTodaAPastaDeDadosComOsCaminhosRelativos(@TempDir Path raiz) throws Exception {
        Path data = raiz.resolve("data");
        escrever(data.resolve("privado/pessoas.json"), "[]", Instant.parse("2026-10-10T10:00:00Z"));
        escrever(data.resolve("demandas.json"), "[]", Instant.parse("2026-10-10T10:00:00Z"));
        escrever(data.resolve("privado/jarvis-123.tmp"), "lixo", Instant.parse("2026-10-10T10:00:00Z"));

        ServicoDeBackup.Resultado r = servico(data, raiz.resolve("fora/backups"), 5).executar(false);

        assertFalse(r.semMudancas());
        assertEquals(2, r.arquivos());
        assertEquals(List.of("data/demandas.json", "data/privado/pessoas.json"), entradas(r.arquivo()).stream().sorted().toList());
        assertEquals(1, protecoes, "o destino é trancado uma vez");
    }

    @Test
    void semMudancasNaoCriaOutroMasForcarCria(@TempDir Path raiz) throws Exception {
        Path data = raiz.resolve("data");
        escrever(data.resolve("a.json"), "1", Instant.parse("2026-10-10T10:00:00Z"));
        ServicoDeBackup s = servico(data, raiz.resolve("b"), 5);
        s.executar(false);
        relogio.avancar(Duration.ofHours(1));

        ServicoDeBackup.Resultado igual = s.executar(false);
        ServicoDeBackup.Resultado forcado = s.executar(true);

        assertTrue(igual.semMudancas());
        assertFalse(forcado.semMudancas());
        assertEquals(2, Files.list(raiz.resolve("b")).count());
    }

    @Test
    void mudancaDepoisDoUltimoBackupGeraOutro(@TempDir Path raiz) throws Exception {
        Path data = raiz.resolve("data");
        escrever(data.resolve("a.json"), "1", Instant.parse("2026-10-10T10:00:00Z"));
        ServicoDeBackup s = servico(data, raiz.resolve("b"), 5);
        s.executar(false);
        relogio.avancar(Duration.ofHours(2));

        escrever(data.resolve("a.json"), "2", Instant.now().plusSeconds(3600));

        assertFalse(s.executar(false).semMudancas());
    }

    @Test
    void guardaSoOsUltimosNApagandoOsMaisAntigos(@TempDir Path raiz) throws Exception {
        Path data = raiz.resolve("data");
        escrever(data.resolve("a.json"), "1", Instant.parse("2026-10-10T10:00:00Z"));
        ServicoDeBackup s = servico(data, raiz.resolve("b"), 3);

        Path primeiro = s.executar(true).arquivo();
        for (int i = 0; i < 4; i++) {
            relogio.avancar(Duration.ofMinutes(1));
            s.executar(true);
        }

        try (var itens = Files.list(raiz.resolve("b"))) {
            assertEquals(3, itens.count());
        }
        assertFalse(Files.exists(primeiro));
    }

    @Test
    void destinoDentroDaOrigemNaoEntraNoProprioBackup(@TempDir Path raiz) throws Exception {
        Path data = raiz.resolve("data");
        escrever(data.resolve("a.json"), "1", Instant.parse("2026-10-10T10:00:00Z"));
        ServicoDeBackup s = servico(data, data.resolve("backups"), 5);

        s.executar(true);
        relogio.avancar(Duration.ofMinutes(1));
        ServicoDeBackup.Resultado segundo = s.executar(true);

        assertEquals(List.of("data/a.json"), entradas(segundo.arquivo()));
    }

    @Test
    void semDadosAindaExplicaEmVezDeCriarZipVazio(@TempDir Path raiz) {
        ServicoDeBackup s = servico(raiz.resolve("nao-existe"), raiz.resolve("b"), 3);

        assertThrows(IOException.class, () -> s.executar(false));
        assertTrue(s.fazerAgora().startsWith("O backup falhou"));
        assertFalse(Files.exists(raiz.resolve("b/jarvis-backup-x")));
    }

    @Test
    void precisaDeBackupSoSeNuncaTeveOuSeEstaVelhoEComMudancas(@TempDir Path raiz) throws Exception {
        Path data = raiz.resolve("data");
        ServicoDeBackup s = servico(data, raiz.resolve("b"), 3);
        assertFalse(s.precisaDeBackup(Duration.ofHours(24)), "sem dados não há o que guardar");

        escrever(data.resolve("a.json"), "1", Instant.parse("2026-10-10T10:00:00Z"));
        assertTrue(s.precisaDeBackup(Duration.ofHours(24)), "nunca teve backup");

        s.executar(false);
        assertFalse(s.precisaDeBackup(Duration.ofHours(24)));
    }

    @Test
    void situacaoEFazerAgoraFalamEmPortugues(@TempDir Path raiz) throws Exception {
        Path data = raiz.resolve("data");
        escrever(data.resolve("a.json"), "1", Instant.parse("2026-10-10T10:00:00Z"));
        ServicoDeBackup s = servico(data, raiz.resolve("b"), 3);

        assertTrue(s.situacao().startsWith("Ainda não há backups"));
        assertTrue(s.fazerAgora().startsWith("Backup feito em"));
        assertTrue(s.situacao().startsWith("Último backup: "), s.situacao());
        assertTrue(s.situacao().contains("Há 1 backup"));
    }

    @Test
    void reconheceDestinoNaNuvem() {
        assertTrue(ServicoDeBackup.pareceNuvem(Path.of("/home/yan/OneDrive/backups")));
        assertTrue(ServicoDeBackup.pareceNuvem(Path.of("/home/yan/Google Drive/jarvis")));
        assertFalse(ServicoDeBackup.pareceNuvem(Path.of("/mnt/d/JarvisBackups")));
    }

    @Test
    void agendadorFazOBackupEEngoleAsFalhas(@TempDir Path raiz) throws Exception {
        Path data = raiz.resolve("data");
        escrever(data.resolve("a.json"), "1", Instant.parse("2026-10-10T10:00:00Z"));
        ServicoDeBackup s = servico(data, raiz.resolve("b"), 3);

        new AgendadorDeBackup(s, false, Duration.ofHours(24), Runnable::run, true).noHorario();
        new AgendadorDeBackup(s, true, Duration.ofHours(24), Runnable::run, false).noHorario(); // desativado: não faz nada
        new AgendadorDeBackup(servico(raiz.resolve("nao-existe"), raiz.resolve("c"), 3), true, Duration.ZERO, Runnable::run, true)
                .noHorario(); // falha: só vira aviso

        assertEquals(1, Files.list(raiz.resolve("b")).count());
        assertFalse(Files.exists(raiz.resolve("c/x")));
    }

    @Test
    void agendadorAoAbrirSoFazSeEstiverVelho(@TempDir Path raiz) throws Exception {
        Path data = raiz.resolve("data");
        escrever(data.resolve("a.json"), "1", Instant.parse("2026-10-10T10:00:00Z"));
        ServicoDeBackup s = servico(data, raiz.resolve("b"), 3);
        AgendadorDeBackup a = new AgendadorDeBackup(s, false, Duration.ofHours(24), Runnable::run, true);

        a.aoAbrir(); // nunca teve: faz
        a.aoAbrir(); // acabou de fazer: não repete

        assertEquals(1, Files.list(raiz.resolve("b")).count());
    }
}
