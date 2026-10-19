package com.jarvis.infrastructure.sandbox;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * A caixa onde o Jarvis executa código de verdade. Cada execução é um contêiner Docker novo, descartado no fim:
 * sem rede (a menos que você ligue), sem nenhuma capacidade do Linux, sistema de arquivos só de leitura, memória,
 * processos e tempo limitados, e só a pasta da sandbox montada. O código vai pela entrada padrão, e o comando
 * é montado como lista (sem shell no computador), então o que o modelo escreve nunca vira comando do seu Windows.
 *
 * <p>O que a sandbox NÃO faz: acessar a internet (sem rede ligada), mexer em arquivos fora da pasta, publicar
 * em sites, usar suas contas. Para isso o Jarvis precisaria de login e ponte, que ficam de fora de propósito.
 */
public class ServicoDeSandbox {

    public static final int MAXIMO_DE_SAIDA = 6_000;
    static final int MAXIMO_DE_ARQUIVO = 200_000;
    static final int MAXIMO_DE_CODIGO = 60_000;
    static final int PRAZO_MAXIMO_EM_SEGUNDOS = 120;
    private static final Duration PRAZO_DA_VERIFICACAO = Duration.ofSeconds(8);

    private final Path pasta;
    private final String imagem;
    private final int segundos;
    private final String memoria;
    private final boolean rede;
    private final boolean ativa;
    private final ExecutorDeProcesso executor;

    public ServicoDeSandbox(Path pasta, String imagem, int segundos, String memoria, boolean rede, boolean ativa, ExecutorDeProcesso executor) {
        this.pasta = pasta.toAbsolutePath().normalize();
        this.imagem = imagem;
        this.segundos = Math.max(1, Math.min(segundos, PRAZO_MAXIMO_EM_SEGUNDOS));
        this.memoria = memoria;
        this.rede = rede;
        this.ativa = ativa;
        this.executor = executor;
    }

    // --- Estado ------------------------------------------------------------------------------

    /** Diz se dá para executar agora; vazio quando está tudo pronto, senão o motivo exato e o que fazer. */
    public String problema() {
        if (!ativa) {
            return "A sandbox está desligada na configuração (jarvis.sandbox.ativa=false).";
        }
        try {
            var docker = executor.executar(List.of("docker", "version", "--format", "{{.Server.Version}}"), null, PRAZO_DA_VERIFICACAO);
            if (docker.codigo() != 0 || docker.estouroDeTempo()) {
                return "O Docker está instalado mas não respondeu. Abra o Docker Desktop, espere ele ficar verde e tente de novo.";
            }
            var img = executor.executar(List.of("docker", "image", "inspect", imagem, "--format", "ok"), null, PRAZO_DA_VERIFICACAO);
            if (img.codigo() != 0) {
                return "Falta baixar a imagem da sandbox. No PowerShell, rode uma vez: docker pull " + imagem;
            }
            return "";
        } catch (IOException e) {
            return "Não encontrei o Docker neste computador. Instale o Docker Desktop (docker.com), abra-o e rode uma vez: docker pull " + imagem;
        }
    }

    public String estado() {
        String p = problema();
        return p.isEmpty()
                ? "Sandbox pronta: Docker respondendo, imagem " + imagem + ", pasta " + pasta + ", limite de " + segundos + " s e "
                + memoria + " de memória, " + (rede ? "COM rede" : "sem rede") + "."
                : "Sandbox indisponível agora. " + p;
    }

    // --- Execução ----------------------------------------------------------------------------

    public String executarPython(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            throw new IllegalArgumentException("Não recebi código para rodar.");
        }
        if (codigo.length() > MAXIMO_DE_CODIGO) {
            throw new IllegalArgumentException("O código é grande demais para a sandbox (limite " + MAXIMO_DE_CODIGO + " caracteres).");
        }
        return rodar(List.of("python", "-u", "-"), codigo);
    }

    public String executarComando(String comando) {
        if (comando == null || comando.isBlank()) {
            throw new IllegalArgumentException("Não recebi comando para rodar.");
        }
        return rodar(List.of("sh", "-c", comando), null);
    }

    /** Roda um arquivo que já está na pasta da sandbox (python para .py, sh para .sh). */
    public String executarArquivo(String caminho) {
        Path alvo = resolver(caminho);
        if (!Files.isRegularFile(alvo)) {
            throw new IllegalArgumentException("Não existe o arquivo " + caminho + " na sandbox.");
        }
        String nome = alvo.getFileName().toString();
        String relativo = pasta.relativize(alvo).toString().replace('\\', '/');
        if (nome.endsWith(".py")) {
            return rodar(List.of("python", "-u", relativo), null);
        }
        if (nome.endsWith(".sh")) {
            return rodar(List.of("sh", relativo), null);
        }
        throw new IllegalArgumentException("Só sei rodar arquivos .py e .sh.");
    }

    private String rodar(List<String> dentroDaCaixa, String entrada) {
        String problema = problema();
        if (!problema.isEmpty()) {
            return "Não consegui rodar: " + problema;
        }
        try {
            Files.createDirectories(pasta);
        } catch (IOException e) {
            throw new IllegalStateException("Não consegui preparar a pasta da sandbox.", e);
        }
        String nome = "jarvis-sbx-" + UUID.randomUUID().toString().substring(0, 8);
        List<String> comando = comandoDocker(nome, dentroDaCaixa, entrada != null);
        long inicio = System.nanoTime();
        try {
            var r = executor.executar(comando, entrada, Duration.ofSeconds(segundos + 5L));
            long ms = (System.nanoTime() - inicio) / 1_000_000;
            if (r.estouroDeTempo()) {
                matar(nome);
                return "Parei a execução: passou de " + segundos + " segundos. Saída até ali:\n" + cortar(r.saida());
            }
            String saida = r.saida().isBlank() ? "(sem saída)" : cortar(r.saida());
            String cabecalho = r.codigo() == 0 ? "Rodou sem erro" : "Terminou com erro (código " + r.codigo() + (r.codigo() == 137 ? ", provavelmente faltou memória" : "") + ")";
            return cabecalho + " em " + ms + " ms.\n" + saida;
        } catch (IOException e) {
            matar(nome);
            throw new IllegalStateException("A execução na sandbox falhou: " + e.getMessage(), e);
        }
    }

    List<String> comandoDocker(String nome, List<String> dentroDaCaixa, boolean comEntrada) {
        List<String> c = new ArrayList<>(List.of("docker", "run", "--rm", "--name", nome));
        if (comEntrada) {
            c.add("-i");
        }
        c.addAll(List.of(
                "--network", rede ? "bridge" : "none",
                "--memory", memoria, "--memory-swap", memoria,
                "--cpus", "1", "--pids-limit", "64",
                "--cap-drop", "ALL", "--security-opt", "no-new-privileges",
                "--read-only", "--tmpfs", "/tmp:rw,size=32m",
                "-v", pasta + ":/work", "-w", "/work",
                "-e", "PYTHONDONTWRITEBYTECODE=1", "-e", "HOME=/tmp",
                imagem));
        c.addAll(dentroDaCaixa);
        return c;
    }

    private void matar(String nome) {
        try {
            executor.executar(List.of("docker", "rm", "-f", nome), null, PRAZO_DA_VERIFICACAO);
        } catch (IOException ignorado) {
            // se nem isso foi possível, o --rm limpa quando o contêiner terminar
        }
    }

    // --- Arquivos da sandbox -----------------------------------------------------------------

    public String listar() {
        try {
            Files.createDirectories(pasta);
            try (Stream<Path> s = Files.walk(pasta, 3)) {
                List<String> itens = s.filter(Files::isRegularFile).sorted().limit(100)
                        .map(f -> pasta.relativize(f).toString().replace('\\', '/') + " (" + tamanho(f) + ")").toList();
                return itens.isEmpty() ? "A sandbox está vazia." : String.join("\n", itens);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Não consegui listar a sandbox.", e);
        }
    }

    public String ler(String caminho) {
        Path alvo = resolver(caminho);
        if (!Files.isRegularFile(alvo)) {
            throw new IllegalArgumentException("Não existe o arquivo " + caminho + " na sandbox.");
        }
        try {
            if (Files.size(alvo) > MAXIMO_DE_ARQUIVO * 5L) {
                throw new IllegalArgumentException("Arquivo grande demais para ler aqui.");
            }
            String texto = Files.readString(alvo, StandardCharsets.UTF_8);
            return texto.length() > MAXIMO_DE_SAIDA ? texto.substring(0, MAXIMO_DE_SAIDA) + "\n[...cortado]" : texto;
        } catch (IOException e) {
            throw new IllegalArgumentException("Esse arquivo não é de texto ou não pôde ser lido.", e);
        }
    }

    public String escrever(String caminho, String conteudo) {
        if (conteudo == null) {
            throw new IllegalArgumentException("Faltou o conteúdo do arquivo.");
        }
        if (conteudo.length() > MAXIMO_DE_ARQUIVO) {
            throw new IllegalArgumentException("Arquivo grande demais (limite " + MAXIMO_DE_ARQUIVO + " caracteres).");
        }
        Path alvo = resolver(caminho);
        try {
            if (alvo.getParent() != null) {
                Files.createDirectories(alvo.getParent());
            }
            boolean existia = Files.exists(alvo);
            Files.writeString(alvo, conteudo, StandardCharsets.UTF_8);
            return (existia ? "Atualizei " : "Criei ") + pasta.relativize(alvo).toString().replace('\\', '/') + " na sandbox.";
        } catch (IOException e) {
            throw new IllegalStateException("Não consegui gravar o arquivo na sandbox.", e);
        }
    }

    /** Só caminhos dentro da pasta da sandbox; "..", caminho absoluto e unidades de disco são recusados. */
    Path resolver(String caminho) {
        if (caminho == null || caminho.isBlank()) {
            throw new IllegalArgumentException("Faltou o nome do arquivo.");
        }
        String limpo = caminho.trim().replace('\\', '/');
        if (limpo.startsWith("/") || limpo.matches("^[A-Za-z]:.*") || limpo.contains("\0")) {
            throw new IllegalArgumentException("Só enxergo a pasta da sandbox, com caminhos relativos.");
        }
        Path alvo = pasta.resolve(limpo).normalize();
        if (!alvo.startsWith(pasta) || alvo.equals(pasta)) {
            throw new IllegalArgumentException("Esse caminho sai da pasta da sandbox, e eu não saio dela.");
        }
        return alvo;
    }

    private static String tamanho(Path f) {
        try {
            long b = Files.size(f);
            return b < 1024 ? b + " B" : (b / 1024) + " KB";
        } catch (IOException e) {
            return "?";
        }
    }

    private static String cortar(String texto) {
        String t = texto.strip();
        return t.length() > MAXIMO_DE_SAIDA ? t.substring(0, MAXIMO_DE_SAIDA) + "\n[...saída cortada]" : t;
    }
}
