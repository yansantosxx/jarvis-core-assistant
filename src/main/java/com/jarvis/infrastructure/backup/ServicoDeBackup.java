package com.jarvis.infrastructure.backup;

import com.jarvis.domain.backup.ControleDeBackup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Backup dos dados do Jarvis: um .zip com toda a pasta de dados (pessoas, memória, diário, ciclos,
 * documentos...) numa pasta de destino, de preferência em OUTRO disco. Mantém só os últimos N.
 * Só faz backup quando algo mudou desde o último (exceto se pedido à mão). O arquivo é escrito
 * como {@code .parcial}, conferido e só então renomeado: nunca sobra um backup pela metade.
 *
 * <p>O backup NÃO é criptografado: ele é tão sensível quanto os dados. Por isso o destino é
 * trancado como a pasta de dados; evite apontá-lo para uma pasta sincronizada com a nuvem.
 */
public class ServicoDeBackup implements ControleDeBackup {

    private static final Logger log = LoggerFactory.getLogger(ServicoDeBackup.class);

    static final String PREFIXO = "jarvis-backup-";
    static final String SUFIXO = ".zip";
    private static final DateTimeFormatter NOME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");
    private static final DateTimeFormatter LEGIVEL = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");
    private static final List<String> PASTAS_NA_NUVEM = List.of("onedrive", "dropbox", "google drive", "googledrive", "icloud");

    public record Resultado(Path arquivo, int arquivos, long bytes, boolean semMudancas) {
    }

    private final Path origem;
    private final Path destino;
    private final int manter;
    private final Clock clock;
    private final Runnable protegerDestino;
    private boolean destinoProtegido;

    /**
     * @param origem          pasta de dados a guardar
     * @param destino         pasta onde os .zip ficam
     * @param manter          quantos backups manter (os mais antigos são apagados)
     * @param protegerDestino chamado uma vez depois de criar o destino, para trancá-lo
     */
    public ServicoDeBackup(Path origem, Path destino, int manter, Clock clock, Runnable protegerDestino) {
        if (manter < 1) {
            throw new IllegalArgumentException("É preciso manter pelo menos 1 backup.");
        }
        this.origem = origem.toAbsolutePath().normalize();
        this.destino = destino.toAbsolutePath().normalize();
        this.manter = manter;
        this.clock = clock;
        this.protegerDestino = protegerDestino;
    }

    public static boolean pareceNuvem(Path pasta) {
        String caminho = pasta.toAbsolutePath().toString().toLowerCase(Locale.ROOT);
        return PASTAS_NA_NUVEM.stream().anyMatch(caminho::contains);
    }

    public Path destino() {
        return destino;
    }

    /** Faz o backup; sem {@code forcar}, não faz se nada mudou desde o último. */
    public synchronized Resultado executar(boolean forcar) throws IOException {
        if (!Files.isDirectory(origem)) {
            throw new IOException("Não há dados em " + origem + " para guardar ainda.");
        }
        Files.createDirectories(destino);
        if (!destinoProtegido) {
            destinoProtegido = true;
            try {
                protegerDestino.run();
            } catch (RuntimeException e) {
                log.warn("Não consegui trancar a pasta de backups {}: {}", destino, e.getMessage());
            }
        }
        List<Path> arquivos = arquivosDaOrigem();
        Optional<Path> ultimo = backups().stream().findFirst();
        if (!forcar && ultimo.isPresent() && !mudouDesde(arquivos, Files.getLastModifiedTime(ultimo.get()).toInstant())) {
            return new Resultado(ultimo.get(), 0, 0, true);
        }
        String nome = PREFIXO + ZonedDateTime.now(clock).format(NOME) + SUFIXO;
        Path parcial = destino.resolve(nome + ".parcial");
        Path finalmente = destino.resolve(nome);
        try {
            escrever(parcial, arquivos);
            conferir(parcial, arquivos.size());
            moverParaOLugar(parcial, finalmente);
        } finally {
            Files.deleteIfExists(parcial);
        }
        apagarOsMaisAntigos();
        long bytes = Files.size(finalmente);
        log.info("Backup feito: {} ({} arquivos, {} bytes)", finalmente, arquivos.size(), bytes);
        return new Resultado(finalmente, arquivos.size(), bytes, false);
    }

    /** Verdadeiro se nunca houve backup (e há dados), ou se há mudanças e o último é mais velho que {@code idadeMaxima}. */
    public synchronized boolean precisaDeBackup(Duration idadeMaxima) {
        try {
            if (!Files.isDirectory(origem)) {
                return false;
            }
            List<Path> arquivos = arquivosDaOrigem();
            if (arquivos.isEmpty()) {
                return false;
            }
            Optional<Path> ultimo = backups().stream().findFirst();
            if (ultimo.isEmpty()) {
                return true;
            }
            Instant quando = Files.getLastModifiedTime(ultimo.get()).toInstant();
            return Duration.between(quando, Instant.now(clock)).compareTo(idadeMaxima) > 0 && mudouDesde(arquivos, quando);
        } catch (IOException e) {
            log.warn("Não consegui conferir se precisa de backup: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public synchronized String fazerAgora() {
        try {
            Resultado r = executar(true);
            return "Backup feito em " + r.arquivo() + " (" + r.arquivos() + " arquivos, " + Math.max(1, r.bytes() / 1024)
                    + " KB). Guardo os últimos " + manter + ".";
        } catch (IOException | RuntimeException e) {
            log.warn("Backup falhou", e);
            return "O backup falhou: " + e.getMessage();
        }
    }

    @Override
    public synchronized String situacao() {
        try {
            List<Path> existentes = backups();
            if (existentes.isEmpty()) {
                return "Ainda não há backups em " + destino + ".";
            }
            Instant quando = Files.getLastModifiedTime(existentes.get(0)).toInstant();
            return "Último backup: " + LEGIVEL.format(quando.atZone(clock.getZone())) + ". Há " + existentes.size()
                    + (existentes.size() == 1 ? " backup" : " backups") + " em " + destino + ".";
        } catch (IOException e) {
            return "Não consegui ler a pasta de backups: " + e.getMessage();
        }
    }

    // --- Apoio ----------------------------------------------------------------------------

    private List<Path> arquivosDaOrigem() throws IOException {
        try (Stream<Path> todos = Files.walk(origem)) {
            return todos
                    .filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                    .filter(p -> !p.normalize().startsWith(destino))
                    .filter(p -> !(p.getFileName().toString().startsWith("jarvis-") && p.getFileName().toString().endsWith(".tmp")))
                    .sorted()
                    .toList();
        }
    }

    private boolean mudouDesde(List<Path> arquivos, Instant quando) throws IOException {
        for (Path p : arquivos) {
            if (Files.getLastModifiedTime(p).toInstant().isAfter(quando)) {
                return true;
            }
        }
        return false;
    }

    private void escrever(Path parcial, List<Path> arquivos) throws IOException {
        Path base = origem.getParent() == null ? origem : origem.getParent();
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(parcial))) {
            for (Path arquivo : arquivos) {
                zip.putNextEntry(new ZipEntry(base.relativize(arquivo).toString().replace('\\', '/')));
                Files.copy(arquivo, zip);
                zip.closeEntry();
            }
        }
    }

    private static void conferir(Path zip, int esperados) throws IOException {
        try (ZipFile z = new ZipFile(zip.toFile())) {
            if (z.size() != esperados) {
                throw new IOException("O backup saiu incompleto (" + z.size() + " de " + esperados + " arquivos); descartado.");
            }
        }
    }

    private static void moverParaOLugar(Path de, Path para) throws IOException {
        try {
            Files.move(de, para, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(de, para);
        }
    }

    /** Backups existentes, do mais novo para o mais antigo (o nome tem a data). */
    private List<Path> backups() throws IOException {
        if (!Files.isDirectory(destino)) {
            return List.of();
        }
        try (Stream<Path> itens = Files.list(destino)) {
            List<Path> lista = new ArrayList<>(itens
                    .filter(p -> p.getFileName().toString().startsWith(PREFIXO) && p.getFileName().toString().endsWith(SUFIXO))
                    .toList());
            lista.sort(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed());
            return lista;
        }
    }

    private void apagarOsMaisAntigos() throws IOException {
        List<Path> existentes = backups();
        for (int i = manter; i < existentes.size(); i++) {
            Files.deleteIfExists(existentes.get(i));
        }
    }
}
