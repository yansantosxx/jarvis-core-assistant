package com.jarvis.infrastructure.seguranca;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Tranca a pasta com os dados pessoais (memória, pessoas, rotinas, documentos) para que só o seu
 * usuário do sistema leia e grave nela, sem nenhum passo manual e sem atrapalhar o Jarvis:
 * o próprio processo roda como você, então continua com acesso total.
 *
 * <ul>
 *   <li>Windows: {@code icacls} remove a herança de permissões e deixa só o seu usuário e o
 *       SISTEMA (backup e antivírus continuam funcionando). Arquivos novos herdam isso da pasta.</li>
 *   <li>Linux/macOS: pastas {@code rwx------} e arquivos {@code rw-------}.</li>
 * </ul>
 *
 * <p>O que isto NÃO faz: não protege contra um programa malicioso rodando como você, nem contra
 * alguém com o disco em mãos. Para o segundo caso, use BitLocker (Windows 11 Pro tem).
 */
public class ProtecaoDeDiretorios {

    private static final Logger log = LoggerFactory.getLogger(ProtecaoDeDiretorios.class);

    static final String MARCADOR = ".jarvis-protegido";
    private static final String VERSAO = "v1";
    private static final List<String> PASTAS_SINCRONIZADAS = List.of("onedrive", "dropbox", "google drive", "googledrive", "icloud");

    /** Executa um programa externo e devolve o código de saída (0 = sucesso). */
    @FunctionalInterface
    public interface Comando {
        int executar(List<String> argumentos) throws IOException, InterruptedException;
    }

    /** Resultado: se a pasta ficou protegida e o que merece a sua atenção. */
    public record Relatorio(boolean protegido, String metodo, List<String> avisos) {
        public Relatorio {
            avisos = List.copyOf(avisos);
        }
    }

    private final Path raiz;
    private final boolean windows;
    private final String usuario;
    private final Comando comando;
    private final Path gitignore;

    /**
     * @param gitignore .gitignore do projeto, para conferir se a pasta está fora do Git; pode ser
     *                  {@code null} ou inexistente (ex.: rodando o JAR fora do repositório)
     */
    public ProtecaoDeDiretorios(Path raiz, boolean windows, String usuario, Comando comando, Path gitignore) {
        this.raiz = raiz.toAbsolutePath().normalize();
        this.windows = windows;
        this.usuario = usuario;
        this.comando = comando;
        this.gitignore = gitignore;
    }

    /** Usa o sistema operacional e o usuário atuais e o comando real. */
    public static ProtecaoDeDiretorios doSistema(Path raiz, Path gitignore) {
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        String nome = System.getProperty("user.name", "");
        String dominio = System.getenv("USERDOMAIN");
        String usuario = windows && dominio != null && !dominio.isBlank() ? dominio + "\\" + nome : nome;
        return new ProtecaoDeDiretorios(raiz, windows, usuario, ProtecaoDeDiretorios::executarProcesso, gitignore);
    }

    /** Cria a pasta se preciso, aplica as permissões e confere os pontos de vazamento mais comuns. */
    public Relatorio proteger() {
        List<String> avisos = new ArrayList<>();
        String metodo = windows ? "icacls" : "permissoes-posix";
        boolean protegido;
        try {
            Files.createDirectories(raiz);
            protegido = windows ? protegerNoWindows(avisos) : protegerNoPosix(avisos);
        } catch (IOException | RuntimeException e) {
            avisos.add("Não consegui proteger " + raiz + ": " + e.getMessage());
            protegido = false;
        }
        conferirGit(avisos);
        conferirSincronizacao(avisos);
        for (String aviso : avisos) {
            log.warn("Segurança dos dados: {}", aviso);
        }
        if (protegido) {
            log.info("Pasta de dados pessoais protegida ({}): {}", metodo, raiz);
        }
        return new Relatorio(protegido, metodo, avisos);
    }

    // --- Windows --------------------------------------------------------------------------

    private boolean protegerNoWindows(List<String> avisos) throws IOException {
        String conteudo = usuario + "|icacls|" + VERSAO;
        Path marcador = raiz.resolve(MARCADOR);
        if (Files.isRegularFile(marcador) && conteudo.equals(Files.readString(marcador, StandardCharsets.UTF_8).strip())) {
            return true; // já protegida para este usuário; arquivos novos herdam as permissões
        }
        if (usuario == null || usuario.isBlank()) {
            avisos.add("Não consegui descobrir o usuário atual do Windows; a pasta não foi trancada.");
            return false;
        }
        int codigo = rodar(List.of("icacls", raiz.toString(),
                "/grant:r", usuario + ":(OI)(CI)F",
                "/grant:r", "*S-1-5-18:(OI)(CI)F",
                "/inheritance:r"));
        if (codigo != 0) {
            avisos.add("O icacls falhou (código " + codigo + ") ao trancar " + raiz + ".");
            return false;
        }
        if (temConteudo()) {
            // Arquivos que já existiam voltam a herdar as permissões (agora restritas) da pasta.
            int reset = rodar(List.of("icacls", raiz.resolve("*").toString(), "/reset", "/T", "/C", "/Q"));
            if (reset != 0) {
                avisos.add("Não consegui restringir os arquivos que já existiam em " + raiz + " (icacls /reset, código " + reset + ").");
                return false;
            }
        }
        Files.writeString(marcador, conteudo + System.lineSeparator(), StandardCharsets.UTF_8);
        return true;
    }

    private boolean temConteudo() throws IOException {
        try (Stream<Path> filhos = Files.list(raiz)) {
            return filhos.anyMatch(p -> !p.getFileName().toString().equals(MARCADOR));
        }
    }

    private int rodar(List<String> argumentos) throws IOException {
        try {
            return comando.executar(argumentos);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrompido ao executar " + argumentos.get(0), e);
        }
    }

    private static int executarProcesso(List<String> argumentos) throws IOException, InterruptedException {
        Process processo = new ProcessBuilder(argumentos).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        if (!processo.waitFor(60, TimeUnit.SECONDS)) {
            processo.destroyForcibly();
            throw new IOException("Tempo esgotado executando " + argumentos.get(0));
        }
        return processo.exitValue();
    }

    // --- Linux / macOS --------------------------------------------------------------------

    private static final Set<PosixFilePermission> PASTA = PosixFilePermissions.fromString("rwx------");
    private static final Set<PosixFilePermission> ARQUIVO = PosixFilePermissions.fromString("rw-------");

    private boolean protegerNoPosix(List<String> avisos) throws IOException {
        if (!raiz.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            avisos.add("Este sistema de arquivos não suporta permissões POSIX; a pasta não foi trancada.");
            return false;
        }
        try (Stream<Path> arvore = Files.walk(raiz)) {
            for (Path caminho : (Iterable<Path>) arvore::iterator) {
                if (Files.isSymbolicLink(caminho)) {
                    continue; // nunca altera o destino de um atalho
                }
                Files.setPosixFilePermissions(caminho,
                        Files.isDirectory(caminho, LinkOption.NOFOLLOW_LINKS) ? PASTA : ARQUIVO);
            }
        }
        return true;
    }

    // --- Conferências ---------------------------------------------------------------------

    private void conferirGit(List<String> avisos) {
        if (gitignore == null || !Files.isRegularFile(gitignore)) {
            return;
        }
        try {
            String nome = raiz.getFileName().toString();
            String pai = raiz.getParent() == null ? "" : raiz.getParent().getFileName().toString();
            boolean ignorada = Files.readAllLines(gitignore, StandardCharsets.UTF_8).stream()
                    .map(String::strip)
                    .anyMatch(linha -> !linha.startsWith("#")
                            && (linha.contains(pai + "/" + nome) || linha.equals(nome + "/") || linha.equals(nome)));
            if (!ignorada) {
                avisos.add("A pasta " + pai + "/" + nome + " NÃO está no .gitignore: seus dados pessoais podem ir parar no GitHub.");
            }
        } catch (IOException e) {
            avisos.add("Não consegui ler o .gitignore para conferir a pasta de dados: " + e.getMessage());
        }
    }

    private void conferirSincronizacao(List<String> avisos) {
        String caminho = raiz.toString().toLowerCase(Locale.ROOT);
        for (String nuvem : PASTAS_SINCRONIZADAS) {
            if (caminho.contains(nuvem)) {
                avisos.add("A pasta de dados está dentro de uma pasta sincronizada (" + nuvem
                        + "): uma cópia dos seus dados pessoais vai para a nuvem de terceiros. Mova o projeto para fora dela.");
                return;
            }
        }
    }
}
