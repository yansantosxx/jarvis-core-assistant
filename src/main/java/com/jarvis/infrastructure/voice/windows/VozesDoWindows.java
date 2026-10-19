package com.jarvis.infrastructure.voice.windows;

import com.jarvis.domain.voice.AudioFala;
import com.jarvis.domain.voice.CatalogoDeVozes.VozLocal;
import com.jarvis.domain.voice.FalhaDeVozException;
import com.jarvis.infrastructure.voice.piper.PiperTextToSpeech;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * As vozes de português instaladas no Windows (SAPI), faladas localmente pelo PowerShell: sem rede,
 * sem chave. É por aqui que entram vozes femininas, já que o Piper não tem nenhuma voz feminina em
 * português. Só existe no Windows; em outro sistema a lista é vazia.
 */
public class VozesDoWindows {

    public static final String PREFIXO = "windows:";

    /** Roda um comando e devolve a saída (UTF-8). Trocável em testes. */
    public interface Executor {
        String executar(List<String> comando, Map<String, String> ambiente) throws IOException;
    }

    private static final Duration VALIDADE_DA_LISTA = Duration.ofMinutes(5);
    private static final String SCRIPT_LISTAR = "[Console]::OutputEncoding=[Text.Encoding]::UTF8;"
            + "Add-Type -AssemblyName System.Speech;$s=New-Object System.Speech.Synthesis.SpeechSynthesizer;"
            + "foreach($v in $s.GetInstalledVoices()){if($v.Enabled){$i=$v.VoiceInfo;\"$($i.Name)|$($i.Culture.Name)|$($i.Gender)\"}}";
    private static final String SCRIPT_FALAR = "Add-Type -AssemblyName System.Speech;"
            + "$s=New-Object System.Speech.Synthesis.SpeechSynthesizer;$s.SelectVoice($env:JARVIS_VOZ);"
            + "$f=New-Object System.Speech.AudioFormat.SpeechAudioFormatInfo(22050,[System.Speech.AudioFormat.AudioBitsPerSample]::Sixteen,[System.Speech.AudioFormat.AudioChannel]::Mono);"
            + "$s.SetOutputToWaveFile($env:JARVIS_SAIDA,$f);"
            + "$s.Speak([IO.File]::ReadAllText($env:JARVIS_TEXTO,[Text.Encoding]::UTF8));$s.Dispose()";

    private final boolean windows;
    private final Executor executor;
    private final Supplier<Long> relogioMs;
    private List<VozLocal> cache = List.of();
    private long listadoEm = Long.MIN_VALUE / 2;

    public VozesDoWindows(boolean windows, Executor executor, Supplier<Long> relogioMs) {
        this.windows = windows;
        this.executor = executor;
        this.relogioMs = relogioMs;
    }

    public static VozesDoWindows padrao() {
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        return new VozesDoWindows(windows, VozesDoWindows::executarDeVerdade, System::currentTimeMillis);
    }

    /** Vozes em português instaladas; falha ao listar vira lista vazia (o Piper continua funcionando). */
    public synchronized List<VozLocal> listar() {
        if (!windows) {
            return List.of();
        }
        long agora = relogioMs.get();
        if (agora - listadoEm < VALIDADE_DA_LISTA.toMillis()) {
            return cache;
        }
        List<VozLocal> vozes = new ArrayList<>();
        try {
            String saida = executor.executar(List.of("powershell", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                    "-Command", SCRIPT_LISTAR), Map.of());
            for (String linha : saida.split("\\R")) {
                String[] p = linha.strip().split("\\|");
                if (p.length >= 3 && p[1].toLowerCase(Locale.ROOT).startsWith("pt")) {
                    vozes.add(new VozLocal(PREFIXO + p[0], nomeAmigavel(p[0], p[1], p[2])));
                }
            }
        } catch (IOException | RuntimeException e) {
            vozes.clear();
        }
        cache = List.copyOf(vozes);
        listadoEm = agora;
        return cache;
    }

    /** "Microsoft Maria Desktop", pt-BR, Female vira "Maria (Windows, feminina)". */
    static String nomeAmigavel(String nome, String cultura, String genero) {
        String curto = nome.replace("Microsoft ", "").replace(" Desktop", "").strip();
        String g = genero.equalsIgnoreCase("Female") ? ", feminina" : genero.equalsIgnoreCase("Male") ? ", masculina" : "";
        String regiao = cultura.equalsIgnoreCase("pt-BR") ? "" : ", " + cultura;
        return curto + " (Windows" + g + regiao + ")";
    }

    public AudioFala falar(String idDaVoz, String texto) {
        if (!windows) {
            throw new FalhaDeVozException("As vozes do Windows só funcionam no Windows.");
        }
        String nome = idDaVoz.startsWith(PREFIXO) ? idDaVoz.substring(PREFIXO.length()) : idDaVoz;
        Path textoArq = null;
        Path saida = null;
        try {
            textoArq = Files.createTempFile("jarvis-sapi-", ".txt");
            saida = Files.createTempFile("jarvis-sapi-", ".wav");
            Files.writeString(textoArq, texto.strip(), StandardCharsets.UTF_8);
            executor.executar(List.of("powershell", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-Command", SCRIPT_FALAR),
                    Map.of("JARVIS_VOZ", nome, "JARVIS_SAIDA", saida.toAbsolutePath().toString(),
                            "JARVIS_TEXTO", textoArq.toAbsolutePath().toString()));
            return PiperTextToSpeech.lerWavPublico(saida);
        } catch (IOException e) {
            throw new FalhaDeVozException("A voz do Windows \"" + nome + "\" falhou: " + e.getMessage()
                    + ". Confira se ela ainda está instalada (Configurações > Hora e idioma > Fala).", e);
        } finally {
            apagar(textoArq);
            apagar(saida);
        }
    }

    private static void apagar(Path p) {
        if (p != null) {
            try {
                Files.deleteIfExists(p);
            } catch (IOException ignorado) {
                // temporário: o sistema limpa depois
            }
        }
    }

    private static String executarDeVerdade(List<String> comando, Map<String, String> ambiente) throws IOException {
        ProcessBuilder pb = new ProcessBuilder(comando).redirectErrorStream(true);
        pb.environment().putAll(ambiente);
        Process p = pb.start();
        p.getOutputStream().close();
        String saida = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        try {
            if (!p.waitFor(60, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                throw new IOException("o PowerShell demorou demais");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrompido", e);
        }
        if (p.exitValue() != 0) {
            String r = saida.strip();
            throw new IOException("PowerShell terminou com erro: " + (r.length() > 300 ? r.substring(r.length() - 300) : r));
        }
        return saida;
    }
}
