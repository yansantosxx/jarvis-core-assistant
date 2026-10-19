package com.jarvis.infrastructure.sandbox;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServicoDeSandboxTest {

    /** Docker de mentira: grava o que seria rodado e devolve o que o teste mandar. */
    private static final class DockerFalso implements ExecutorDeProcesso {
        final List<List<String>> comandos = new ArrayList<>();
        final List<String> entradas = new ArrayList<>();
        Function<List<String>, Resultado> resposta = c -> new Resultado(0, "", false);

        @Override
        public Resultado executar(List<String> comando, String entrada, Duration prazo) throws IOException {
            comandos.add(comando);
            entradas.add(entrada);
            if (comando.get(1).equals("version") || comando.get(1).equals("image")) {
                return new Resultado(0, "ok", false);
            }
            return resposta.apply(comando);
        }

        List<String> ultimoRun() {
            return comandos.stream().filter(c -> c.get(1).equals("run")).reduce((a, b) -> b).orElseThrow();
        }
    }

    private static ServicoDeSandbox servico(Path pasta, ExecutorDeProcesso e, boolean rede) {
        return new ServicoDeSandbox(pasta, "python:3.12-slim", 30, "256m", rede, true, e);
    }

    @Test
    void python_rodaNumContainerSemRedeEComTodasAsTravas(@TempDir Path pasta) {
        DockerFalso docker = new DockerFalso();
        docker.resposta = c -> new ExecutorDeProcesso.Resultado(0, "5050\n", false);

        String r = servico(pasta, docker, false).executarPython("print(sum(range(1, 101)))");

        assertTrue(r.contains("Rodou sem erro"), r);
        assertTrue(r.contains("5050"), r);
        List<String> run = docker.ultimoRun();
        assertEquals("none", run.get(run.indexOf("--network") + 1));
        assertTrue(run.containsAll(List.of("--rm", "--read-only", "--cap-drop", "ALL", "--pids-limit", "no-new-privileges")), run.toString());
        assertTrue(run.contains("256m"));
        assertEquals(pasta.toAbsolutePath().normalize() + ":/work", run.get(run.indexOf("-v") + 1));
        assertEquals("print(sum(range(1, 101)))", docker.entradas.get(docker.entradas.size() - 1)); // o código vai pela entrada, não pela linha de comando
        assertFalse(String.join(" ", run).contains("sum(range"));
    }

    @Test
    void redeSoLigaSeVoceLigar(@TempDir Path pasta) {
        DockerFalso docker = new DockerFalso();

        servico(pasta, docker, true).executarComando("echo oi");

        List<String> run = docker.ultimoRun();
        assertEquals("bridge", run.get(run.indexOf("--network") + 1));
        assertEquals(List.of("sh", "-c", "echo oi"), run.subList(run.size() - 3, run.size()));
    }

    @Test
    void erroDoCodigoApareceComOCodigoDeSaida(@TempDir Path pasta) {
        DockerFalso docker = new DockerFalso();
        docker.resposta = c -> new ExecutorDeProcesso.Resultado(1, "NameError: x", false);

        String r = servico(pasta, docker, false).executarPython("print(x)");

        assertTrue(r.contains("Terminou com erro (código 1"), r);
        assertTrue(r.contains("NameError"), r);
    }

    @Test
    void passarDoPrazoMataOContainerEAvisa(@TempDir Path pasta) {
        DockerFalso docker = new DockerFalso();
        docker.resposta = c -> new ExecutorDeProcesso.Resultado(-1, "parcial", true);

        String r = servico(pasta, docker, false).executarPython("while True: pass");

        assertTrue(r.contains("Parei a execução"), r);
        assertTrue(r.contains("parcial"), r);
        assertTrue(docker.comandos.stream().anyMatch(c -> c.get(1).equals("rm") && c.contains("-f")), "deveria remover o contêiner");
    }

    @Test
    void semDockerDizOMotivoEOPassoExatoSemFingirQueRodou(@TempDir Path pasta) {
        ExecutorDeProcesso semDocker = (c, e, p) -> {
            throw new IOException("Cannot run program \"docker\"");
        };
        ServicoDeSandbox s = servico(pasta, semDocker, false);

        String r = s.executarPython("print(1)");

        assertTrue(r.startsWith("Não consegui rodar:"), r);
        assertTrue(r.contains("Docker Desktop"), r);
        assertTrue(r.contains("docker pull python:3.12-slim"), r);
        assertTrue(s.estado().contains("indisponível"));
    }

    @Test
    void imagemNaoBaixadaPedeODockerPull(@TempDir Path pasta) {
        ExecutorDeProcesso semImagem = (c, e, p) -> c.get(1).equals("image") ? new ExecutorDeProcesso.Resultado(1, "", false)
                : new ExecutorDeProcesso.Resultado(0, "27.0", false);

        String r = servico(pasta, semImagem, false).executarPython("print(1)");

        assertTrue(r.contains("docker pull python:3.12-slim"), r);
    }

    @Test
    void sandboxDesligadaNaoRodaNada(@TempDir Path pasta) {
        DockerFalso docker = new DockerFalso();
        ServicoDeSandbox s = new ServicoDeSandbox(pasta, "x", 30, "256m", false, false, docker);

        assertTrue(s.executarPython("print(1)").contains("desligada"));
        assertTrue(docker.comandos.isEmpty());
    }

    @Test
    void arquivosFicamPresosNaPastaDaSandbox(@TempDir Path pasta) throws IOException {
        ServicoDeSandbox s = servico(pasta, new DockerFalso(), false);

        assertTrue(s.escrever("anuncio.md", "Vendo apartamento").startsWith("Criei"));
        assertTrue(s.escrever("anuncio.md", "Vendo apartamento 2q").startsWith("Atualizei"));
        assertEquals("Vendo apartamento 2q", s.ler("anuncio.md"));
        assertTrue(s.listar().contains("anuncio.md"));
        assertEquals("Vendo apartamento 2q", Files.readString(pasta.resolve("anuncio.md")));

        for (String ruim : List.of("../fora.txt", "/etc/passwd", "C:\\Windows\\x.txt", "a/../../b.txt", "..\\b", "")) {
            assertThrows(IllegalArgumentException.class, () -> s.escrever(ruim, "x"));
            assertThrows(IllegalArgumentException.class, () -> s.ler(ruim));
        }
    }

    @Test
    void executarArquivoEscolheOInterpretadorPelaExtensao(@TempDir Path pasta) throws IOException {
        DockerFalso docker = new DockerFalso();
        ServicoDeSandbox s = servico(pasta, docker, false);
        s.escrever("teste.py", "print(1)");
        s.escrever("rodar.sh", "echo 1");
        s.escrever("dados.csv", "a,b");

        s.executarArquivo("teste.py");
        List<String> py = docker.ultimoRun();
        s.executarArquivo("rodar.sh");
        List<String> sh = docker.ultimoRun();

        assertEquals(List.of("python", "-u", "teste.py"), py.subList(py.size() - 3, py.size()));
        assertEquals(List.of("sh", "rodar.sh"), sh.subList(sh.size() - 2, sh.size()));
        assertThrows(IllegalArgumentException.class, () -> s.executarArquivo("dados.csv"));
        assertThrows(IllegalArgumentException.class, () -> s.executarArquivo("nao-existe.py"));
    }

    @Test
    void codigoVazioOuGigantescoERecusado(@TempDir Path pasta) {
        ServicoDeSandbox s = servico(pasta, new DockerFalso(), false);

        assertThrows(IllegalArgumentException.class, () -> s.executarPython("  "));
        assertThrows(IllegalArgumentException.class, () -> s.executarPython("x".repeat(ServicoDeSandbox.MAXIMO_DE_CODIGO + 1)));
    }

    @Test
    void saidaGrandeECortada(@TempDir Path pasta) {
        DockerFalso docker = new DockerFalso();
        docker.resposta = c -> new ExecutorDeProcesso.Resultado(0, "a".repeat(20_000), false);

        String r = servico(pasta, docker, false).executarPython("print('a'*20000)");

        assertTrue(r.contains("saída cortada"), r);
        assertTrue(r.length() < ServicoDeSandbox.MAXIMO_DE_SAIDA + 200);
    }
}
