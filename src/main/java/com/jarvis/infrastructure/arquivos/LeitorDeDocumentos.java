package com.jarvis.infrastructure.arquivos;

import com.jarvis.domain.RegraDeNegocioException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Transforma um documento em texto: PDF ({@link LeitorDePdf}; se for escaneado, as imagens das páginas vão ao
 * modelo de visão), Word (.docx), imagens e prints ({@link LeitorDeImagem}) e arquivos de texto.
 */
public class LeitorDeDocumentos {

    /** Uma leitura: o texto e de onde ele saiu, para o Jarvis dizer com honestidade. */
    public record Leitura(String texto, String como) {
    }

    public static final Set<String> IMAGENS = Set.of("png", "jpg", "jpeg", "webp", "bmp", "gif");
    public static final Set<String> DOCUMENTOS = Set.of("pdf", "docx");
    private static final int PAGINAS_ESCANEADAS_MAXIMAS = 3;
    private static final int MINIMO_DE_TEXTO = 20;
    private static final long TAMANHO_MAXIMO_DOCX = 30L * 1024 * 1024;
    private static final Pattern ENTIDADE_NUMERICA = Pattern.compile("&#(x?)([0-9a-fA-F]+);");
    private static final Pattern PALAVRA_WORD = Pattern.compile("<w:t(?:\\s[^>]*)?>([^<]*)</w:t>|</w:p>|<w:tab/>|<w:br/>|<w:cr/>");

    private final LeitorDeImagem visao;

    /** @param visao nulo quando não há modelo de visão (aí imagens e PDF escaneado são recusados com explicação) */
    public LeitorDeDocumentos(LeitorDeImagem visao) {
        this.visao = visao;
    }

    public static boolean sabeLer(Path arquivo) {
        String e = extensao(arquivo);
        return DOCUMENTOS.contains(e) || IMAGENS.contains(e);
    }

    public Leitura ler(Path arquivo) {
        String e = extensao(arquivo);
        try {
            if (e.equals("pdf")) {
                return lerPdf(Files.readAllBytes(arquivo));
            }
            if (e.equals("docx")) {
                if (Files.size(arquivo) > TAMANHO_MAXIMO_DOCX) {
                    throw new RegraDeNegocioException("O documento Word é grande demais (máximo 30 MB).");
                }
                return new Leitura(lerDocx(Files.readAllBytes(arquivo)), "texto do documento Word");
            }
            if (IMAGENS.contains(e)) {
                return new Leitura(precisaDeVisao().ler(Files.readAllBytes(arquivo)), "lido pelo modelo de visão " + visao.modelo());
            }
            return new Leitura(Files.readString(arquivo, StandardCharsets.UTF_8), "texto do arquivo");
        } catch (IOException ex) {
            throw new RegraDeNegocioException("Não consegui abrir o arquivo: " + ex.getMessage());
        } catch (IllegalArgumentException ex) {
            throw new RegraDeNegocioException(ex.getMessage());
        }
    }

    private Leitura lerPdf(byte[] pdf) {
        String texto = LeitorDePdf.extrairTexto(pdf);
        if (texto.replaceAll("\\s", "").length() >= MINIMO_DE_TEXTO) {
            return new Leitura(texto, "texto do PDF");
        }
        // sem texto: página escaneada ou foto. As imagens das páginas vão ao modelo de visão.
        List<byte[]> imagens = LeitorDePdf.extrairImagens(pdf, PAGINAS_ESCANEADAS_MAXIMAS);
        if (imagens.isEmpty()) {
            throw new RegraDeNegocioException("O PDF não tem texto nem imagens que eu consiga tirar dele. Mande um print ou foto da página.");
        }
        LeitorDeImagem leitor = precisaDeVisao();
        List<String> partes = new ArrayList<>();
        for (int i = 0; i < imagens.size(); i++) {
            partes.add((imagens.size() > 1 ? "Página " + (i + 1) + ":\n" : "") + leitor.ler(imagens.get(i)));
        }
        return new Leitura(String.join("\n\n", partes), "PDF escaneado, lido pelo modelo de visão " + leitor.modelo()
                + (imagens.size() == PAGINAS_ESCANEADAS_MAXIMAS ? " (só as " + PAGINAS_ESCANEADAS_MAXIMAS + " primeiras imagens)" : ""));
    }

    private LeitorDeImagem precisaDeVisao() {
        if (visao == null) {
            throw new RegraDeNegocioException("Para ler imagens e PDF escaneado eu preciso de um modelo de visão no Ollama, e ele está desligado aqui.");
        }
        return visao;
    }

    /** O texto de um .docx: os parágrafos de word/document.xml, com tabulações e quebras. */
    static String lerDocx(byte[] docx) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(docx))) {
            ZipEntry entrada;
            while ((entrada = zip.getNextEntry()) != null) {
                if (entrada.getName().equals("word/document.xml")) {
                    String xml = new String(zip.readNBytes(60 * 1024 * 1024), StandardCharsets.UTF_8);
                    StringBuilder sb = new StringBuilder();
                    Matcher m = PALAVRA_WORD.matcher(xml);
                    while (m.find()) {
                        if (m.group(1) != null) {
                            sb.append(desescapar(m.group(1)));
                        } else if (m.group().equals("<w:tab/>")) {
                            sb.append('\t');
                        } else {
                            sb.append('\n');
                        }
                    }
                    return sb.toString().replaceAll("\\n{3,}", "\n\n").strip();
                }
            }
        }
        throw new IllegalArgumentException("O arquivo não parece ser um documento Word (.docx).");
    }

    private static String desescapar(String s) {
        Matcher m = ENTIDADE_NUMERICA.matcher(s.replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&apos;", "'"));
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            int cp = Integer.parseInt(m.group(2), m.group(1).isEmpty() ? 10 : 16);
            m.appendReplacement(sb, Matcher.quoteReplacement(new String(Character.toChars(cp))));
        }
        m.appendTail(sb);
        return sb.toString().replace("&amp;", "&");
    }

    static String extensao(Path arquivo) {
        String nome = arquivo.getFileName().toString();
        int ponto = nome.lastIndexOf('.');
        return ponto < 0 ? "" : nome.substring(ponto + 1).toLowerCase(Locale.ROOT);
    }
}
