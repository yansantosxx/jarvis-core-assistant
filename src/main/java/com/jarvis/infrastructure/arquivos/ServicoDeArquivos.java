package com.jarvis.infrastructure.arquivos;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.memoria.FiltroDeSegredos;
import com.jarvis.domain.texto.Textos;

import java.io.IOException;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Lê, busca e organiza arquivos DENTRO de uma única pasta do usuário. Qualquer caminho que escape
 * dela (.., caminho absoluto, atalho que aponta para fora) é recusado. Não existe apagar: mover
 * nunca sobrescreve e organizar só move.
 */
public class ServicoDeArquivos {

    static final long TAMANHO_MAXIMO_PARA_LER = 200_000;
    static final int CARACTERES_MAXIMOS_NA_LEITURA = 8_000;
    static final int MAXIMO_NA_LISTAGEM = 100;
    static final int MAXIMO_NA_BUSCA = 20;
    static final int MAXIMO_DE_ARQUIVOS_NA_BUSCA = 5_000;
    static final int PROFUNDIDADE_DA_BUSCA = 6;
    static final int MAXIMO_AO_ORGANIZAR = 500;
    private static final int TAMANHO_DO_TRECHO = 120;

    private static final Set<String> TEXTO = Set.of("txt", "md", "csv", "tsv", "json", "xml", "yml", "yaml", "log", "ini", "properties",
            "html", "css", "js", "ts", "java", "py", "sql", "sh", "ps1", "bat", "c", "cpp", "h", "cs", "go", "rs", "kt", "tex", "rtf");

    private static final Map<String, List<String>> CATEGORIAS = new LinkedHashMap<>();

    static {
        CATEGORIAS.put("Imagens", List.of("jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "heic", "tiff"));
        CATEGORIAS.put("Documentos", List.of("pdf", "doc", "docx", "odt", "txt", "md", "rtf", "epub"));
        CATEGORIAS.put("Planilhas", List.of("xls", "xlsx", "csv", "ods", "tsv"));
        CATEGORIAS.put("Apresentacoes", List.of("ppt", "pptx", "odp"));
        CATEGORIAS.put("Audio", List.of("mp3", "wav", "flac", "m4a", "ogg", "aac"));
        CATEGORIAS.put("Videos", List.of("mp4", "mkv", "avi", "mov", "webm", "wmv"));
        CATEGORIAS.put("Compactados", List.of("zip", "rar", "7z", "tar", "gz", "bz2"));
        CATEGORIAS.put("Codigo", List.of("java", "py", "js", "ts", "html", "css", "json", "xml", "yml", "yaml", "sql", "ps1", "sh", "c", "cpp", "cs", "go", "rs", "kt"));
        CATEGORIAS.put("Instaladores", List.of("exe", "msi", "dmg", "apk", "iso"));
    }

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    static final int CARACTERES_MAXIMOS_DE_DOCUMENTO = 12_000;
    static final long TAMANHO_MAXIMO_RECEBIDO = 40L * 1024 * 1024;

    private final Path raiz;
    private final ZoneId zona;
    private LeitorDeDocumentos documentos;

    public ServicoDeArquivos(Path raiz, ZoneId zona) {
        this.raiz = raiz.toAbsolutePath().normalize();
        this.zona = zona;
    }

    public Path raiz() {
        return raiz;
    }

    /** Liga a leitura de PDF, Word, imagens e prints (sem ela, só arquivos de texto). */
    public void usarLeitorDeDocumentos(LeitorDeDocumentos leitor) {
        this.documentos = leitor;
    }

    /**
     * Copia um arquivo de fora (arrastado para a janela) para a subpasta "recebidos" da pasta do Jarvis, sem sobrescrever
     * nada, e devolve o caminho da cópia. O original não é tocado.
     */
    public Path receber(Path original) {
        if (original == null || !Files.isRegularFile(original)) {
            throw new RegraDeNegocioException("O que foi solto não é um arquivo.");
        }
        try {
            if (Files.size(original) > TAMANHO_MAXIMO_RECEBIDO) {
                throw new RegraDeNegocioException("O arquivo é grande demais (máximo " + TAMANHO_MAXIMO_RECEBIDO / (1024 * 1024) + " MB).");
            }
            Path pasta = raiz.resolve("recebidos");
            Files.createDirectories(pasta);
            String nome = original.getFileName().toString().replaceAll("[\\\\/:*?\"<>|]", "_");
            Path destino = pasta.resolve(nome);
            int n = 2;
            int ponto = nome.lastIndexOf('.');
            while (Files.exists(destino, LinkOption.NOFOLLOW_LINKS)) {
                destino = pasta.resolve(ponto > 0 ? nome.substring(0, ponto) + " (" + n + ")" + nome.substring(ponto) : nome + " (" + n + ")");
                n++;
            }
            Files.copy(original, destino);
            return destino;
        } catch (IOException e) {
            throw new RegraDeNegocioException("Não consegui copiar o arquivo para a pasta do Jarvis: " + e.getMessage());
        }
    }

    /** O texto de um PDF, Word ou imagem (já cortado), e de onde ele saiu. */
    public LeitorDeDocumentos.Leitura lerDocumento(Path arquivo) {
        if (documentos == null) {
            throw new RegraDeNegocioException("A leitura de PDF, Word e imagens não está ligada.");
        }
        LeitorDeDocumentos.Leitura l = documentos.ler(arquivo);
        String t = l.texto();
        if (t.length() > CARACTERES_MAXIMOS_DE_DOCUMENTO) {
            t = t.substring(0, CARACTERES_MAXIMOS_DE_DOCUMENTO) + "\n[... cortado: o documento tem " + l.texto().length() + " caracteres]";
        }
        return new LeitorDeDocumentos.Leitura(t.isBlank() ? "(o documento não tem texto)" : t, l.como());
    }

    // --- Consultas ------------------------------------------------------------------------

    public String listar(String subpasta) {
        Path pasta = resolver(subpasta);
        exigirPasta(pasta, subpasta);
        try (Stream<Path> itens = Files.list(pasta)) {
            List<Path> lista = itens.sorted((a, b) -> {
                boolean da = Files.isDirectory(a);
                boolean db = Files.isDirectory(b);
                return da != db ? (da ? -1 : 1) : a.getFileName().toString().compareToIgnoreCase(b.getFileName().toString());
            }).toList();
            if (lista.isEmpty()) {
                return "A pasta " + relativo(pasta) + " está vazia.";
            }
            String texto = lista.stream().limit(MAXIMO_NA_LISTAGEM).map(this::linha).collect(Collectors.joining("\n"));
            return lista.size() > MAXIMO_NA_LISTAGEM ? texto + "\n(e mais " + (lista.size() - MAXIMO_NA_LISTAGEM) + " itens)" : texto;
        } catch (IOException e) {
            throw new RegraDeNegocioException("Não consegui listar " + relativo(pasta) + ": " + e.getMessage());
        }
    }

    public String ler(String caminho) {
        Path arquivo = resolver(caminho);
        if (!Files.isRegularFile(arquivo)) {
            throw new RegraDeNegocioException("Não encontrei o arquivo '" + caminho + "' na pasta do Jarvis.");
        }
        String extensao = extensao(arquivo);
        if (documentos != null && LeitorDeDocumentos.sabeLer(arquivo)) {
            LeitorDeDocumentos.Leitura l = lerDocumento(arquivo);
            return "(" + l.como() + ")\n" + l.texto();
        }
        if (!TEXTO.contains(extensao)) {
            throw new RegraDeNegocioException("Leio texto (txt, md, csv, json, logs, código), PDF, Word (.docx) e imagens. Arquivos ."
                    + (extensao.isEmpty() ? "?" : extensao) + " eu não sei ler.");
        }
        try {
            if (Files.size(arquivo) > TAMANHO_MAXIMO_PARA_LER) {
                throw new RegraDeNegocioException("O arquivo é grande demais para ler de uma vez (máximo " + TAMANHO_MAXIMO_PARA_LER / 1000 + " KB).");
            }
            String conteudo = Files.readString(arquivo, StandardCharsets.UTF_8);
            if (conteudo.length() > CARACTERES_MAXIMOS_NA_LEITURA) {
                return conteudo.substring(0, CARACTERES_MAXIMOS_NA_LEITURA) + "\n[... cortado: o arquivo tem " + conteudo.length() + " caracteres]";
            }
            return conteudo.isEmpty() ? "(arquivo vazio)" : conteudo;
        } catch (MalformedInputException e) {
            throw new RegraDeNegocioException("O arquivo não está em UTF-8; não consegui ler como texto.");
        } catch (IOException e) {
            throw new RegraDeNegocioException("Não consegui ler o arquivo: " + e.getMessage());
        }
    }

    /** Procura pelo nome e pelo conteúdo (arquivos de texto pequenos). */
    public String buscar(String termo) {
        String busca = Textos.normalizar(termo);
        if (busca.isEmpty()) {
            throw new RegraDeNegocioException("Diga o que procurar.");
        }
        List<String> achados = new ArrayList<>();
        int[] vistos = {0};
        try (Stream<Path> todos = Files.walk(raiz, PROFUNDIDADE_DA_BUSCA)) {
            for (Path p : (Iterable<Path>) todos.filter(x -> Files.isRegularFile(x, LinkOption.NOFOLLOW_LINKS))::iterator) {
                if (++vistos[0] > MAXIMO_DE_ARQUIVOS_NA_BUSCA || achados.size() >= MAXIMO_NA_BUSCA) {
                    break;
                }
                String nome = Textos.normalizar(p.getFileName().toString());
                if (nome.contains(busca)) {
                    achados.add(relativo(p) + " (nome)");
                } else {
                    String trecho = trechoComOTermo(p, busca);
                    if (trecho != null) {
                        achados.add(relativo(p) + ": " + trecho);
                    }
                }
            }
        } catch (IOException e) {
            throw new RegraDeNegocioException("Não consegui percorrer a pasta: " + e.getMessage());
        }
        if (achados.isEmpty()) {
            return "Não achei nada com '" + termo + "' no nome nem no texto dos arquivos.";
        }
        return String.join("\n", achados) + (achados.size() >= MAXIMO_NA_BUSCA ? "\n(mostrei só os primeiros " + MAXIMO_NA_BUSCA + ")" : "");
    }

    // --- Mudanças -------------------------------------------------------------------------

    public String criarPasta(String caminho) {
        if (caminho == null || caminho.isBlank()) {
            throw new RegraDeNegocioException("Diga o nome da pasta.");
        }
        Path pasta = resolver(caminho);
        if (Files.exists(pasta)) {
            throw new RegraDeNegocioException("Já existe '" + caminho + "'.");
        }
        try {
            Files.createDirectories(pasta);
        } catch (IOException e) {
            throw new RegraDeNegocioException("Não consegui criar a pasta: " + e.getMessage());
        }
        return "Pasta criada: " + relativo(pasta);
    }

    /** Move (ou renomeia) um arquivo ou pasta. Se o destino for uma pasta existente, move para dentro dela. Nunca sobrescreve. */
    public String mover(String origem, String destino) {
        Path de = resolver(origem);
        if (!Files.exists(de, LinkOption.NOFOLLOW_LINKS)) {
            throw new RegraDeNegocioException("Não encontrei '" + origem + "'.");
        }
        if (de.equals(raiz)) {
            throw new RegraDeNegocioException("Não movo a pasta principal do Jarvis.");
        }
        Path para = resolver(destino);
        if (Files.isDirectory(para)) {
            para = para.resolve(de.getFileName());
        }
        if (para.equals(de)) {
            throw new RegraDeNegocioException("A origem e o destino são o mesmo lugar.");
        }
        if (para.startsWith(de) && Files.isDirectory(de)) {
            throw new RegraDeNegocioException("Não dá para mover uma pasta para dentro dela mesma.");
        }
        if (Files.exists(para, LinkOption.NOFOLLOW_LINKS)) {
            throw new RegraDeNegocioException("Já existe '" + relativo(para) + "'. Não sobrescrevo; escolha outro nome.");
        }
        try {
            Files.createDirectories(para.getParent());
            Files.move(de, para);
        } catch (IOException e) {
            throw new RegraDeNegocioException("Não consegui mover: " + e.getMessage());
        }
        return "Movido: " + relativo(de) + " -> " + relativo(para);
    }

    /**
     * Separa os arquivos soltos de uma pasta em subpastas por tipo (Imagens, Documentos...). Sem
     * {@code aplicar}, só mostra o plano.
     */
    public String organizarPorTipo(String subpasta, boolean aplicar) {
        Path pasta = resolver(subpasta);
        exigirPasta(pasta, subpasta);
        List<Path> arquivos;
        try (Stream<Path> itens = Files.list(pasta)) {
            arquivos = itens.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)).sorted().toList();
        } catch (IOException e) {
            throw new RegraDeNegocioException("Não consegui ler a pasta: " + e.getMessage());
        }
        if (arquivos.isEmpty()) {
            return "Não há arquivos soltos em " + relativo(pasta) + " para organizar.";
        }
        if (arquivos.size() > MAXIMO_AO_ORGANIZAR) {
            throw new RegraDeNegocioException("São " + arquivos.size() + " arquivos; organizo no máximo " + MAXIMO_AO_ORGANIZAR + " por vez. Mova alguns antes.");
        }
        List<String> linhas = new ArrayList<>();
        int movidos = 0;
        int pulados = 0;
        for (Path arquivo : arquivos) {
            String categoria = categoriaDe(arquivo);
            Path destino = pasta.resolve(categoria).resolve(arquivo.getFileName());
            if (Files.exists(destino, LinkOption.NOFOLLOW_LINKS)) {
                pulados++;
                linhas.add(arquivo.getFileName() + " -> já existe em " + categoria + "/ (pulado)");
                continue;
            }
            linhas.add(arquivo.getFileName() + " -> " + categoria + "/");
            if (aplicar) {
                try {
                    Files.createDirectories(destino.getParent());
                    Files.move(arquivo, destino);
                    movidos++;
                } catch (IOException e) {
                    pulados++;
                    linhas.add("  (falhou: " + e.getMessage() + ")");
                }
            }
        }
        String plano = String.join("\n", linhas);
        if (!aplicar) {
            return "Plano para " + relativo(pasta) + " (nada foi movido ainda):\n" + plano + "\nPeça para aplicar se estiver de acordo.";
        }
        return "Organizei " + relativo(pasta) + ": " + movidos + " movidos, " + pulados + " pulados.\n" + plano;
    }

    // --- Segurança e apoio ----------------------------------------------------------------

    /** Resolve um caminho relativo à pasta do Jarvis, recusando qualquer coisa que saia dela. */
    Path resolver(String caminho) {
        String texto = caminho == null ? "" : caminho.strip();
        Path alvo;
        try {
            if (texto.matches("(?i)^[a-z]:.*") || texto.startsWith("/") || texto.startsWith("\\\\") || Path.of(texto).isAbsolute()) {
                throw new RegraDeNegocioException("Só acesso a pasta do Jarvis (" + raiz + "). Use caminhos relativos a ela.");
            }
            alvo = raiz.resolve(texto).normalize();
        } catch (InvalidPathException e) {
            throw new RegraDeNegocioException("Caminho inválido: '" + caminho + "'.");
        }
        if (!alvo.startsWith(raiz)) {
            throw new RegraDeNegocioException("Esse caminho sai da pasta do Jarvis (" + raiz + "). Não posso acessá-lo.");
        }
        garantirRaiz();
        try {
            Path real = existentePaiMaisProximo(alvo).toRealPath();
            if (!real.startsWith(raiz.toRealPath())) {
                throw new RegraDeNegocioException("Esse caminho aponta para fora da pasta do Jarvis (atalho). Não posso acessá-lo.");
            }
        } catch (IOException e) {
            throw new RegraDeNegocioException("Não consegui conferir o caminho: " + e.getMessage());
        }
        return alvo;
    }

    private void garantirRaiz() {
        try {
            Files.createDirectories(raiz);
        } catch (IOException e) {
            throw new RegraDeNegocioException("Não consegui criar a pasta do Jarvis em " + raiz + ": " + e.getMessage());
        }
    }

    private static Path existentePaiMaisProximo(Path p) {
        Path atual = p;
        while (atual != null && !Files.exists(atual, LinkOption.NOFOLLOW_LINKS)) {
            atual = atual.getParent();
        }
        return atual == null ? p : atual;
    }

    private void exigirPasta(Path pasta, String pedido) {
        if (!Files.isDirectory(pasta)) {
            throw new RegraDeNegocioException("'" + (pedido == null || pedido.isBlank() ? "." : pedido) + "' não é uma pasta existente.");
        }
    }

    private String relativo(Path p) {
        String r = raiz.relativize(p.toAbsolutePath().normalize()).toString().replace('\\', '/');
        return r.isEmpty() ? "(pasta principal)" : r;
    }

    private String linha(Path p) {
        try {
            if (Files.isDirectory(p)) {
                return "[pasta] " + p.getFileName();
            }
            return "%s | %s | %s".formatted(p.getFileName(), tamanho(Files.size(p)),
                    DATA.format(Instant.ofEpochMilli(Files.getLastModifiedTime(p).toMillis()).atZone(zona)));
        } catch (IOException e) {
            return p.getFileName().toString();
        }
    }

    private static String tamanho(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return bytes / 1024 + " KB";
        }
        return "%.1f MB".formatted(bytes / (1024.0 * 1024.0));
    }

    private static String extensao(Path p) {
        String nome = p.getFileName().toString();
        int ponto = nome.lastIndexOf('.');
        return ponto < 0 ? "" : nome.substring(ponto + 1).toLowerCase(Locale.ROOT);
    }

    static String categoriaDe(Path p) {
        String ext = extensao(p);
        for (Map.Entry<String, List<String>> e : CATEGORIAS.entrySet()) {
            if (e.getValue().contains(ext)) {
                return e.getKey();
            }
        }
        return "Outros";
    }

    private String trechoComOTermo(Path p, String busca) {
        try {
            if (!TEXTO.contains(extensao(p)) || Files.size(p) > TAMANHO_MAXIMO_PARA_LER) {
                return null;
            }
            for (String linha : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                if (Textos.normalizar(linha).contains(busca) && !FiltroDeSegredos.contemSegredo(linha)) {
                    String limpa = linha.strip();
                    return "\"" + (limpa.length() > TAMANHO_DO_TRECHO ? limpa.substring(0, TAMANHO_DO_TRECHO - 1) + "…" : limpa) + "\"";
                }
            }
        } catch (IOException | RuntimeException e) {
            // arquivo ilegível ou em outra codificação: só não entra na busca por conteúdo
        }
        return null;
    }
}
