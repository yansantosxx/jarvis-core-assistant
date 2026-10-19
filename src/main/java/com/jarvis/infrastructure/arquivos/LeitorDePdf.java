package com.jarvis.infrastructure.arquivos;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
import javax.imageio.ImageIO;

/**
 * Tira o texto de um PDF, em Java puro (sem biblioteca externa). Cobre o que os PDFs do dia a dia usam: objetos
 * comprimidos (Flate) e em fluxos de objetos, páginas na ordem da árvore, recursos herdados, fontes simples
 * (WinAnsi, MacRoman, /Differences) e compostas (Type0) com mapa /ToUnicode, larguras dos glifos para decidir
 * onde entram espaços e quebras de linha, formulários (XObject) e imagens embutidas (puladas).
 *
 * <p>Não cobre: PDF criptografado (com senha ou permissões), página escaneada (é imagem: aí o caminho é o modelo
 * de visão) e fontes compostas sem /ToUnicode (raro; o texto dessas sai vazio). A ordem é a do desenho, que nos
 * documentos comuns é a de leitura; em layouts de várias colunas pode misturar.
 */
public final class LeitorDePdf {

    public static final int TAMANHO_MAXIMO_EM_BYTES = 40 * 1024 * 1024;
    private static final int MAXIMO_DE_PAGINAS = 300;
    private static final int MAXIMO_DE_CARACTERES = 200_000;
    private static final int PROFUNDIDADE_MAXIMA = 12;

    private static final Pattern INICIO_DE_OBJETO = Pattern.compile("(?<![0-9])(\\d{1,10})\\s+(\\d{1,5})\\s+obj\\b");

    private final byte[] dados;
    private final String bruto;   // os mesmos bytes como texto ISO-8859-1 (um caractere por byte), para procurar palavras-chave
    private final Map<Integer, Object> objetos = new HashMap<>();
    private final Map<Integer, byte[]> fluxos = new HashMap<>();
    private final Map<Object, Fonte> fontes = new HashMap<>();
    private final StringBuilder saida = new StringBuilder();

    private LeitorDePdf(byte[] dados) {
        this.dados = dados;
        this.bruto = new String(dados, StandardCharsets.ISO_8859_1);
    }

    /** O texto do PDF, página por página (separadas por uma linha em branco). */
    public static String extrairTexto(byte[] pdf) {
        if (pdf == null || pdf.length < 8 || !new String(pdf, 0, Math.min(1024, pdf.length), StandardCharsets.ISO_8859_1).contains("%PDF")) {
            throw new IllegalArgumentException("O arquivo não parece ser um PDF.");
        }
        if (pdf.length > TAMANHO_MAXIMO_EM_BYTES) {
            throw new IllegalArgumentException("O PDF é grande demais (máximo " + TAMANHO_MAXIMO_EM_BYTES / (1024 * 1024) + " MB).");
        }
        LeitorDePdf leitor = new LeitorDePdf(pdf);
        leitor.lerObjetos();
        if (leitor.criptografado()) {
            throw new IllegalArgumentException("O PDF é protegido (criptografado); não consigo ler o texto dele. Abra, imprima como PDF de novo ou mande um print.");
        }
        return leitor.lerPaginas();
    }

    /**
     * As imagens das páginas (para PDF escaneado, que não tem texto): JPEG como estão no arquivo e imagens em
     * pixels (Flate, cinza ou RGB de 8 bits, com ou sem preditor PNG) convertidas para PNG. Na ordem das páginas,
     * só as maiores que 200x200 pixels.
     */
    public static List<byte[]> extrairImagens(byte[] pdf, int maximo) {
        if (pdf == null || pdf.length > TAMANHO_MAXIMO_EM_BYTES) {
            return List.of();
        }
        LeitorDePdf leitor = new LeitorDePdf(pdf);
        leitor.lerObjetos();
        List<byte[]> imagens = new ArrayList<>();
        List<Integer> numeros = new ArrayList<>(leitor.fluxos.keySet());
        numeros.sort(Integer::compare);
        for (int numero : numeros) {
            if (imagens.size() >= maximo) {
                break;
            }
            if (!(leitor.objetos.get(numero) instanceof Map<?, ?> d) || !nome(d.get("Subtype")).equals("Image")) {
                continue;
            }
            int largura = numero(leitor.resolver(d.get("Width")), 0);
            int altura = numero(leitor.resolver(d.get("Height")), 0);
            if (largura < 200 || altura < 200) {
                continue;
            }
            try {
                byte[] imagem = leitor.imagem(numero, d, largura, altura);
                if (imagem != null) {
                    imagens.add(imagem);
                }
            } catch (RuntimeException | IOException e) {
                // imagem num formato que não sei montar: segue
            }
        }
        return imagens;
    }

    private byte[] imagem(int numero, Map<?, ?> d, int largura, int altura) throws IOException {
        List<?> filtros = lista(d.get("Filter"));
        String ultimo = filtros.isEmpty() ? "" : nome(resolver(filtros.get(filtros.size() - 1)));
        if (ultimo.equals("DCTDecode") || ultimo.equals("DCT")) {
            byte[] b = fluxos.get(numero);
            for (Object f : filtros.subList(0, filtros.size() - 1)) {
                String nf = nome(resolver(f));
                b = nf.equals("FlateDecode") || nf.equals("Fl") ? inflar(b) : null;
                if (b == null) {
                    return null;
                }
            }
            return b;   // já é um JPEG
        }
        if (filtros.size() != 1 || !(ultimo.equals("FlateDecode") || ultimo.equals("Fl"))) {
            return null;
        }
        String cor = nome(resolver(d.get("ColorSpace")));
        int componentes = cor.equals("DeviceRGB") ? 3 : cor.equals("DeviceGray") ? 1 : 0;
        if (componentes == 0 || numero(resolver(d.get("BitsPerComponent")), 8) != 8) {
            return null;
        }
        byte[] pixels = inflar(fluxos.get(numero));
        Map<?, ?> parametros = dicionario(d.get("DecodeParms"));
        if (numero(resolver(parametros.get("Predictor")), 1) >= 10) {
            pixels = desfazerPreditorPng(pixels, largura * componentes, componentes);
        }
        if (pixels == null || pixels.length < largura * altura * componentes) {
            return null;
        }
        BufferedImage img = new BufferedImage(largura, altura,
                componentes == 3 ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_BYTE_GRAY);
        for (int y = 0; y < altura; y++) {
            for (int x = 0; x < largura; x++) {
                int i = (y * largura + x) * componentes;
                int rgb = componentes == 3
                        ? ((pixels[i] & 0xFF) << 16) | ((pixels[i + 1] & 0xFF) << 8) | (pixels[i + 2] & 0xFF)
                        : ((pixels[i] & 0xFF) * 0x010101);
                img.setRGB(x, y, rgb);
            }
        }
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(img, "png", png);
        return png.toByteArray();
    }

    /** Cada linha começa com o tipo do filtro PNG (0 a 4); devolve só os pixels. */
    static byte[] desfazerPreditorPng(byte[] dados, int bytesPorLinha, int bytesPorPixel) {
        int linhas = dados.length / (bytesPorLinha + 1);
        byte[] saida = new byte[linhas * bytesPorLinha];
        byte[] anterior = new byte[bytesPorLinha];
        for (int y = 0; y < linhas; y++) {
            int tipo = dados[y * (bytesPorLinha + 1)] & 0xFF;
            int base = y * (bytesPorLinha + 1) + 1;
            byte[] atual = new byte[bytesPorLinha];
            for (int x = 0; x < bytesPorLinha; x++) {
                int bruto = dados[base + x] & 0xFF;
                int a = x >= bytesPorPixel ? atual[x - bytesPorPixel] & 0xFF : 0;
                int b = anterior[x] & 0xFF;
                int c = x >= bytesPorPixel ? anterior[x - bytesPorPixel] & 0xFF : 0;
                int v = switch (tipo) {
                    case 1 -> bruto + a;
                    case 2 -> bruto + b;
                    case 3 -> bruto + ((a + b) >> 1);
                    case 4 -> {
                        int p = a + b - c;
                        int pa = Math.abs(p - a);
                        int pb = Math.abs(p - b);
                        int pc = Math.abs(p - c);
                        yield bruto + (pa <= pb && pa <= pc ? a : pb <= pc ? b : c);
                    }
                    default -> bruto;
                };
                atual[x] = (byte) v;
            }
            System.arraycopy(atual, 0, saida, y * bytesPorLinha, bytesPorLinha);
            anterior = atual;
        }
        return saida;
    }

    // --- Objetos -----------------------------------------------------------------------------------------------

    private void lerObjetos() {
        Matcher m = INICIO_DE_OBJETO.matcher(bruto);
        int de = 0;
        while (m.find(de)) {
            int numero = Integer.parseInt(m.group(1));
            int inicio = m.end();
            int fim = bruto.indexOf("endobj", inicio);
            if (fim < 0) {
                fim = bruto.length();
            }
            int seguinte = fim + 6;
            try {
                Lexico lex = new Lexico(dados, inicio, fim);
                Object valor = lex.valor();
                int depois = lex.pos;
                int posStream = palavraChave(bruto, "stream", depois, fim);
                if (valor instanceof Map<?, ?> dicionario && posStream >= 0) {
                    int dadosInicio = posStream + 6;
                    if (dadosInicio < dados.length && dados[dadosInicio] == '\r') {
                        dadosInicio++;
                    }
                    if (dadosInicio < dados.length && dados[dadosInicio] == '\n') {
                        dadosInicio++;
                    }
                    int dadosFim = fimDoFluxo(dicionario, dadosInicio);
                    fluxos.put(numero, Arrays.copyOfRange(dados, dadosInicio, dadosFim));
                    int fimReal = bruto.indexOf("endobj", dadosFim);
                    seguinte = fimReal < 0 ? bruto.length() : fimReal + 6;
                }
                objetos.put(numero, valor);
            } catch (RuntimeException e) {
                // objeto estragado: segue para o próximo
            }
            de = Math.max(seguinte, m.end());
        }
        // objetos guardados dentro de fluxos de objetos (PDF 1.5+)
        for (Map.Entry<Integer, Object> e : new ArrayList<>(objetos.entrySet())) {
            if (e.getValue() instanceof Map<?, ?> d && nome(d.get("Type")).equals("ObjStm")) {
                lerFluxoDeObjetos(e.getKey(), d);
            }
        }
    }

    private int fimDoFluxo(Map<?, ?> dicionario, int inicio) {
        Object comprimento = dicionario.get("Length");
        if (comprimento instanceof Number n) {
            int fim = inicio + n.intValue();
            if (fim <= dados.length && fim >= inicio) {
                int k = fim;
                while (k < dados.length && k < fim + 4 && (dados[k] == '\r' || dados[k] == '\n' || dados[k] == ' ')) {
                    k++;
                }
                if (bruto.startsWith("endstream", k)) {
                    return fim;
                }
            }
        }
        int fim = bruto.indexOf("endstream", inicio);
        if (fim < 0) {
            return dados.length;
        }
        if (fim > inicio && dados[fim - 1] == '\n') {
            fim--;
        }
        if (fim > inicio && dados[fim - 1] == '\r') {
            fim--;
        }
        return fim;
    }

    private void lerFluxoDeObjetos(int numero, Map<?, ?> d) {
        byte[] conteudo = decodificar(numero, d);
        if (conteudo == null) {
            return;
        }
        int n = numero(d.get("N"), 0);
        int primeiro = numero(d.get("First"), 0);
        Lexico cabecalho = new Lexico(conteudo, 0, Math.min(primeiro, conteudo.length));
        int[] nums = new int[n];
        int[] offs = new int[n];
        for (int i = 0; i < n; i++) {
            Object a = cabecalho.valor();
            Object b = cabecalho.valor();
            if (!(a instanceof Number) || !(b instanceof Number)) {
                return;
            }
            nums[i] = ((Number) a).intValue();
            offs[i] = ((Number) b).intValue();
        }
        for (int i = 0; i < n; i++) {
            if (objetos.containsKey(nums[i]) && !(objetos.get(nums[i]) instanceof Map<?, ?> m && nome(m.get("Type")).equals("ObjStm"))) {
                continue;   // a definição solta (de uma atualização) vale mais
            }
            int ini = primeiro + offs[i];
            int fim = i + 1 < n ? primeiro + offs[i + 1] : conteudo.length;
            if (ini < 0 || ini >= conteudo.length) {
                continue;
            }
            try {
                objetos.put(nums[i], new Lexico(conteudo, ini, Math.min(fim, conteudo.length)).valor());
            } catch (RuntimeException e) {
                // objeto estragado
            }
        }
    }

    /** Tem /Encrypt no trailer (clássico ou de fluxo de referências)? */
    private boolean criptografado() {
        if (palavraChave(bruto, "/Encrypt", 0, bruto.length()) < 0) {
            return false;
        }
        if (objetos.values().stream().anyMatch(o -> o instanceof Map<?, ?> d && d.containsKey("Encrypt") && d.containsKey("Root"))) {
            return true;
        }
        int i = palavraChave(bruto, "trailer", 0, bruto.length());
        while (i >= 0) {
            try {
                if (new Lexico(dados, i + 7, dados.length).valor() instanceof Map<?, ?> d && d.containsKey("Encrypt")) {
                    return true;
                }
            } catch (RuntimeException e) {
                // trailer estragado
            }
            i = palavraChave(bruto, "trailer", i + 7, bruto.length());
        }
        return false;
    }

    private Object resolver(Object o) {
        int voltas = 0;
        while (o instanceof Ref r && voltas++ < PROFUNDIDADE_MAXIMA) {
            o = objetos.get(r.numero());
        }
        return o;
    }

    private Map<?, ?> dicionario(Object o) {
        return resolver(o) instanceof Map<?, ?> d ? d : Map.of();
    }

    private List<?> lista(Object o) {
        Object r = resolver(o);
        return r instanceof List<?> l ? l : r == null ? List.of() : List.of(r);
    }

    /** Os bytes de um fluxo, já sem compressão; nulo se o filtro não é suportado (imagens). */
    private byte[] decodificar(int numero, Map<?, ?> d) {
        byte[] b = fluxos.get(numero);
        if (b == null) {
            return null;
        }
        for (Object filtro : lista(d.get("Filter"))) {
            String f = nome(resolver(filtro));
            switch (f) {
                case "FlateDecode", "Fl" -> b = inflar(b);
                case "ASCIIHexDecode", "AHx" -> b = deHex(b);
                case "ASCII85Decode", "A85" -> b = deAscii85(b);
                default -> {
                    return null;
                }
            }
            if (b == null) {
                return null;
            }
        }
        return b;
    }

    private byte[] fluxoDe(Object referencia) {
        if (referencia instanceof Ref r && resolver(r) instanceof Map<?, ?> d) {
            return decodificar(r.numero(), d);
        }
        return null;
    }

    static byte[] inflar(byte[] comprimido) {
        Inflater inf = new Inflater();
        inf.setInput(comprimido);
        ByteArrayOutputStream out = new ByteArrayOutputStream(comprimido.length * 3);
        byte[] buf = new byte[16384];
        try {
            while (!inf.finished()) {
                int n = inf.inflate(buf);
                if (n == 0) {
                    if (inf.needsInput() || inf.needsDictionary()) {
                        break;   // fluxo truncado: fica com o que deu
                    }
                }
                out.write(buf, 0, n);
                if (out.size() > TAMANHO_MAXIMO_EM_BYTES * 2) {
                    break;
                }
            }
        } catch (DataFormatException e) {
            if (out.size() == 0) {
                return null;
            }
        } finally {
            inf.end();
        }
        return out.toByteArray();
    }

    private static byte[] deHex(byte[] b) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int alto = -1;
        for (byte c : b) {
            if (c == '>') {
                break;
            }
            int v = Character.digit((char) c, 16);
            if (v < 0) {
                continue;
            }
            if (alto < 0) {
                alto = v;
            } else {
                out.write(alto * 16 + v);
                alto = -1;
            }
        }
        if (alto >= 0) {
            out.write(alto * 16);
        }
        return out.toByteArray();
    }

    private static byte[] deAscii85(byte[] b) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        long grupo = 0;
        int n = 0;
        for (int i = 0; i < b.length; i++) {
            char c = (char) (b[i] & 0xFF);
            if (c == '~') {
                break;
            }
            if (Character.isWhitespace(c) || (c == '<' && i + 1 < b.length && b[i + 1] == '~')) {
                if (c == '<') {
                    i++;
                }
                continue;
            }
            if (c == 'z' && n == 0) {
                out.write(0);
                out.write(0);
                out.write(0);
                out.write(0);
                continue;
            }
            grupo = grupo * 85 + (c - 33);
            if (++n == 5) {
                for (int k = 3; k >= 0; k--) {
                    out.write((int) (grupo >> (8 * k)) & 0xFF);
                }
                grupo = 0;
                n = 0;
            }
        }
        if (n > 1) {
            for (int k = n; k < 5; k++) {
                grupo = grupo * 85 + 84;
            }
            for (int k = 3; k > 3 - (n - 1); k--) {
                out.write((int) (grupo >> (8 * k)) & 0xFF);
            }
        }
        return out.toByteArray();
    }

    // --- Páginas -----------------------------------------------------------------------------------------------

    private String lerPaginas() {
        List<Map<?, ?>> paginas = new ArrayList<>();
        Map<?, ?> catalogo = objetos.values().stream().filter(o -> o instanceof Map<?, ?> d && nome(d.get("Type")).equals("Catalog"))
                .map(o -> (Map<?, ?>) o).reduce((a, b) -> b).orElse(null);
        if (catalogo != null) {
            juntarPaginas(catalogo.get("Pages"), paginas, new HashSet<>(), 0);
        }
        if (paginas.isEmpty()) {
            objetos.entrySet().stream().sorted(Map.Entry.comparingByKey())
                    .filter(e -> e.getValue() instanceof Map<?, ?> d && nome(d.get("Type")).equals("Page"))
                    .forEach(e -> paginas.add((Map<?, ?>) e.getValue()));
        }
        int numero = 0;
        for (Map<?, ?> pagina : paginas) {
            if (++numero > MAXIMO_DE_PAGINAS || saida.length() > MAXIMO_DE_CARACTERES) {
                break;
            }
            int antes = saida.length();
            try {
                Map<?, ?> recursos = recursosDe(pagina);
                ByteArrayOutputStream conteudo = new ByteArrayOutputStream();
                for (Object ref : referenciasDeConteudo(pagina.get("Contents"))) {
                    byte[] b = fluxoDe(ref);
                    if (b != null) {
                        conteudo.writeBytes(b);
                        conteudo.write('\n');
                    }
                }
                new Interpretador(recursos, 0).executar(conteudo.toByteArray());
            } catch (RuntimeException e) {
                // página com problema: segue para a próxima
            }
            if (saida.length() > antes) {
                aparar();
                saida.append("\n\n");
            }
        }
        String texto = saida.toString().replaceAll("[ \\t]+\\n", "\n").replaceAll("\\n{3,}", "\n\n").strip();
        return texto.length() > MAXIMO_DE_CARACTERES ? texto.substring(0, MAXIMO_DE_CARACTERES) : texto;
    }

    /** /Contents é uma referência a um fluxo, ou uma lista (direta ou por referência) de referências a fluxos. */
    private List<Object> referenciasDeConteudo(Object contents) {
        List<Object> refs = new ArrayList<>();
        if (contents instanceof Ref r && !(resolver(r) instanceof List<?>)) {
            refs.add(r);
            return refs;
        }
        Object lista = resolver(contents);
        if (lista instanceof List<?> itens) {
            for (Object item : itens) {
                if (item instanceof Ref) {
                    refs.add(item);
                }
            }
        }
        return refs;
    }

    private void juntarPaginas(Object no, List<Map<?, ?>> paginas, Set<Object> vistos, int profundidade) {
        if (profundidade > 40 || !vistos.add(no instanceof Ref r ? r.numero() : System.identityHashCode(no))) {
            return;
        }
        Map<?, ?> d = dicionario(no);
        String tipo = nome(d.get("Type"));
        if (tipo.equals("Page") || (!d.containsKey("Kids") && d.containsKey("Contents"))) {
            paginas.add(d);
            return;
        }
        for (Object filho : lista(d.get("Kids"))) {
            juntarPaginas(filho, paginas, vistos, profundidade + 1);
        }
    }

    /** Os recursos da página, herdados das páginas-pai quando ela não tem os seus. */
    private Map<?, ?> recursosDe(Map<?, ?> pagina) {
        Map<?, ?> d = pagina;
        for (int i = 0; i < 40 && d != null && !d.isEmpty(); i++) {
            if (d.containsKey("Resources")) {
                return dicionario(d.get("Resources"));
            }
            d = dicionario(d.get("Parent"));
        }
        return Map.of();
    }

    private void aparar() {
        int fim = saida.length();
        while (fim > 0 && Character.isWhitespace(saida.charAt(fim - 1))) {
            fim--;
        }
        saida.setLength(fim);
    }

    // --- Interpretação do conteúdo da página ---------------------------------------------------------------------

    private final class Interpretador {

        private final Map<?, ?> recursos;
        private final int profundidade;
        private Fonte fonte = Fonte.PADRAO;
        private double tamanho = 12;
        private double espacoEntreLetras;
        private double espacoEntrePalavras;
        private double escalaHorizontal = 1;
        private double entrelinha;
        private double[] tm = {1, 0, 0, 1, 0, 0};
        private double[] tlm = {1, 0, 0, 1, 0, 0};
        private double ultimoX = Double.NaN;
        private double ultimoY = Double.NaN;

        Interpretador(Map<?, ?> recursos, int profundidade) {
            this.recursos = recursos;
            this.profundidade = profundidade;
        }

        void executar(byte[] conteudo) {
            Lexico lex = new Lexico(conteudo, 0, conteudo.length);
            List<Object> pilha = new ArrayList<>();
            while (true) {
                Object t = lex.valorOuOperador();
                if (t == Lexico.FIM) {
                    return;
                }
                if (!(t instanceof Operador op)) {
                    pilha.add(t);
                    if (pilha.size() > 64) {
                        pilha.remove(0);
                    }
                    continue;
                }
                try {
                    operar(op.nome(), pilha, lex);
                } catch (RuntimeException e) {
                    // operador com argumentos estranhos: ignora
                }
                pilha.clear();
                if (saida.length() > MAXIMO_DE_CARACTERES) {
                    return;
                }
            }
        }

        private void operar(String op, List<Object> a, Lexico lex) {
            switch (op) {
                case "BT" -> {
                    tm = new double[]{1, 0, 0, 1, 0, 0};
                    tlm = tm.clone();
                }
                case "Tf" -> {
                    fonte = fonteDe(a.get(a.size() - 2));
                    tamanho = num(a.get(a.size() - 1));
                }
                case "Tc" -> espacoEntreLetras = num(a.get(0));
                case "Tw" -> espacoEntrePalavras = num(a.get(0));
                case "Tz" -> escalaHorizontal = num(a.get(0)) / 100.0;
                case "TL" -> entrelinha = num(a.get(0));
                case "Td" -> mover(num(a.get(0)), num(a.get(1)));
                case "TD" -> {
                    entrelinha = -num(a.get(1));
                    mover(num(a.get(0)), num(a.get(1)));
                }
                case "Tm" -> {
                    tlm = new double[]{num(a.get(0)), num(a.get(1)), num(a.get(2)), num(a.get(3)), num(a.get(4)), num(a.get(5))};
                    tm = tlm.clone();
                }
                case "T*" -> mover(0, -entrelinha);
                case "Tj" -> mostrar(texto(a.get(a.size() - 1)));
                case "'" -> {
                    mover(0, -entrelinha);
                    mostrar(texto(a.get(a.size() - 1)));
                }
                case "\"" -> {
                    espacoEntrePalavras = num(a.get(0));
                    espacoEntreLetras = num(a.get(1));
                    mover(0, -entrelinha);
                    mostrar(texto(a.get(2)));
                }
                case "TJ" -> {
                    for (Object item : (List<?>) a.get(a.size() - 1)) {
                        if (item instanceof Number n) {
                            avancar(-n.doubleValue() / 1000.0 * tamanho * escalaHorizontal);
                        } else {
                            mostrar(texto(item));
                        }
                    }
                }
                case "Do" -> formulario(a.get(a.size() - 1));
                case "BI" -> lex.pularImagemEmbutida();
                default -> {
                    // desenho, cor e estado gráfico não importam para o texto
                }
            }
        }

        private void mover(double tx, double ty) {
            tlm = new double[]{tlm[0], tlm[1], tlm[2], tlm[3], tx * tlm[0] + ty * tlm[2] + tlm[4], tx * tlm[1] + ty * tlm[3] + tlm[5]};
            tm = tlm.clone();
        }

        private void avancar(double tx) {
            tm[4] += tx * tm[0];
            tm[5] += tx * tm[1];
        }

        private double escala() {
            double s = Math.hypot(tm[0], tm[1]);
            return (s == 0 ? 1 : s) * Math.max(0.5, Math.abs(tamanho));
        }

        /** Escreve um trecho, decidindo antes se ele começa numa linha nova ou depois de um espaço. */
        private void mostrar(byte[] bytes) {
            if (bytes == null || bytes.length == 0) {
                return;
            }
            double x = tm[4];
            double y = tm[5];
            double em = escala();
            if (!Double.isNaN(ultimoY)) {
                if (Math.abs(y - ultimoY) > em * 0.5) {
                    novaLinha();
                } else if (x - ultimoX > em * 0.18 || x < ultimoX - em * 1.5) {
                    espaco();
                }
            }
            int passo = fonte.bytesPorCodigo();
            for (int i = 0; i + passo <= bytes.length; i += passo) {
                int codigo = 0;
                for (int k = 0; k < passo; k++) {
                    codigo = (codigo << 8) | (bytes[i + k] & 0xFF);
                }
                String t = fonte.texto(codigo);
                if (!t.isEmpty() && !(t.equals(" ") && terminaComEspaco())) {
                    saida.append(t.replace(' ', ' '));
                }
                double largura = fonte.largura(codigo) / 1000.0 * tamanho;
                double extra = espacoEntreLetras + (passo == 1 && codigo == 32 ? espacoEntrePalavras : 0);
                avancar((largura + extra) * escalaHorizontal);
            }
            ultimoX = tm[4];
            ultimoY = tm[5];
        }

        private boolean terminaComEspaco() {
            return saida.isEmpty() || Character.isWhitespace(saida.charAt(saida.length() - 1));
        }

        private void espaco() {
            if (!terminaComEspaco()) {
                saida.append(' ');
            }
        }

        private void novaLinha() {
            aparar();
            if (!saida.isEmpty()) {
                saida.append('\n');
            }
        }

        private Fonte fonteDe(Object nomeDaFonte) {
            Object ref = dicionario(recursos.get("Font")).get(nome(nomeDaFonte));
            if (ref == null) {
                return Fonte.PADRAO;
            }
            Object chave = ref instanceof Ref r ? r : System.identityHashCode(ref);
            return fontes.computeIfAbsent(chave, k -> criarFonte(dicionario(ref)));
        }

        private void formulario(Object nomeDoObjeto) {
            if (profundidade >= 6) {
                return;
            }
            Object ref = dicionario(recursos.get("XObject")).get(nome(nomeDoObjeto));
            Map<?, ?> d = dicionario(ref);
            if (!nome(d.get("Subtype")).equals("Form")) {
                return;   // imagem
            }
            byte[] conteudo = fluxoDe(ref);
            if (conteudo != null) {
                Map<?, ?> seus = d.containsKey("Resources") ? dicionario(d.get("Resources")) : recursos;
                Interpretador dentro = new Interpretador(seus, profundidade + 1);
                dentro.ultimoX = ultimoX;
                dentro.ultimoY = ultimoY;
                dentro.executar(conteudo);
            }
        }

        private byte[] texto(Object o) {
            return o instanceof Texto t ? t.bytes() : null;
        }
    }

    // --- Fontes --------------------------------------------------------------------------------------------------

    private Fonte criarFonte(Map<?, ?> d) {
        boolean composta = nome(d.get("Subtype")).equals("Type0");
        Map<Integer, String> unicode = new HashMap<>();
        int bytes = composta ? 2 : 1;
        byte[] cmap = fluxoDe(d.get("ToUnicode"));
        if (cmap != null) {
            int lidos = lerCMap(cmap, unicode);
            if (composta && lidos > 0) {
                bytes = lidos;   // fonte simples tem sempre 1 byte por código, mesmo que o mapa diga 2
            }
        }
        String[] base = null;
        if (!composta) {
            base = codificacao(d.get("Encoding"));
        }
        Map<Integer, Double> larguras = new HashMap<>();
        double padrao = 1000;
        if (composta) {
            Map<?, ?> descendente = dicionario(lista(d.get("DescendantFonts")).stream().findFirst().orElse(null));
            padrao = numero(resolver(descendente.get("DW")), 1000);
            List<?> w = lista(descendente.get("W"));
            for (int i = 0; i < w.size(); ) {
                int primeiro = ((Number) resolver(w.get(i))).intValue();
                Object seguinte = resolver(w.get(i + 1));
                if (seguinte instanceof List<?> ws) {
                    for (int k = 0; k < ws.size(); k++) {
                        larguras.put(primeiro + k, num(resolver(ws.get(k))));
                    }
                    i += 2;
                } else {
                    int ultimo = ((Number) seguinte).intValue();
                    double largura = num(resolver(w.get(i + 2)));
                    for (int c = primeiro; c <= ultimo && c - primeiro < 65536; c++) {
                        larguras.put(c, largura);
                    }
                    i += 3;
                }
            }
        } else {
            int primeiro = numero(resolver(d.get("FirstChar")), 0);
            List<?> ws = lista(d.get("Widths"));
            for (int k = 0; k < ws.size(); k++) {
                larguras.put(primeiro + k, num(resolver(ws.get(k))));
            }
            Map<?, ?> descritor = dicionario(d.get("FontDescriptor"));
            padrao = descritor.containsKey("MissingWidth") ? num(resolver(descritor.get("MissingWidth"))) : 500;
            if (nome(d.get("Subtype")).equals("Type3")) {
                List<?> matriz = lista(d.get("FontMatrix"));
                if (!matriz.isEmpty()) {
                    double fator = num(resolver(matriz.get(0))) * 1000;
                    larguras.replaceAll((c, l) -> l * fator);
                    padrao *= fator;
                }
            }
        }
        return new Fonte(bytes, unicode, base, larguras, padrao);
    }

    /** Lê um mapa /ToUnicode; devolve quantos bytes tem cada código (0 se não deu para saber). */
    static int lerCMap(byte[] cmap, Map<Integer, String> unicode) {
        Lexico lex = new Lexico(cmap, 0, cmap.length);
        int bytes = 0;
        List<Object> pilha = new ArrayList<>();
        while (true) {
            Object t = lex.valorOuOperador();
            if (t == Lexico.FIM) {
                break;
            }
            if (!(t instanceof Operador op)) {
                pilha.add(t);
                continue;
            }
            switch (op.nome()) {
                case "endcodespacerange" -> {
                    for (Object o : pilha) {
                        if (o instanceof Texto tx) {
                            bytes = Math.max(bytes, tx.bytes().length);
                        }
                    }
                }
                case "endbfchar" -> {
                    for (int i = 0; i + 1 < pilha.size(); i += 2) {
                        if (pilha.get(i) instanceof Texto origem) {
                            unicode.put(codigo(origem.bytes()), destino(pilha.get(i + 1)));
                            bytes = Math.max(bytes, Math.min(origem.bytes().length, 4));
                        }
                    }
                }
                case "endbfrange" -> {
                    for (int i = 0; i + 2 < pilha.size(); i += 3) {
                        if (!(pilha.get(i) instanceof Texto lo) || !(pilha.get(i + 1) instanceof Texto hi)) {
                            continue;
                        }
                        int a = codigo(lo.bytes());
                        int b = codigo(hi.bytes());
                        Object dst = pilha.get(i + 2);
                        for (int c = a; c <= b && c - a < 65536; c++) {
                            if (dst instanceof List<?> nomes) {
                                if (c - a < nomes.size()) {
                                    unicode.put(c, destino(nomes.get(c - a)));
                                }
                            } else if (dst instanceof Texto inicial) {
                                byte[] v = inicial.bytes().clone();
                                int soma = c - a;
                                for (int k = v.length - 1; k >= 0 && soma > 0; k--) {
                                    int s = (v[k] & 0xFF) + soma;
                                    v[k] = (byte) s;
                                    soma = s >> 8;
                                }
                                unicode.put(c, utf16(v));
                            }
                        }
                        bytes = Math.max(bytes, Math.min(lo.bytes().length, 4));
                    }
                }
                default -> {
                    // begincmap, def, findresource etc.
                }
            }
            if (op.nome().startsWith("end") || op.nome().startsWith("begin") || op.nome().equals("def")) {
                pilha.clear();
            }
        }
        return bytes;
    }

    private static int codigo(byte[] b) {
        int c = 0;
        for (int i = 0; i < b.length && i < 4; i++) {
            c = (c << 8) | (b[i] & 0xFF);
        }
        return c;
    }

    private static String destino(Object o) {
        if (o instanceof Texto t) {
            return utf16(t.bytes());
        }
        if (o instanceof Nome n) {
            return Glifos.paraTexto(n.valor());
        }
        return "";
    }

    private static String utf16(byte[] b) {
        if (b.length == 1) {
            return String.valueOf((char) (b[0] & 0xFF));
        }
        String s = new String(b, StandardCharsets.UTF_16BE);
        return s.replace("\u0000", "");
    }

    /** A tabela de 256 caracteres de uma fonte simples: a codificação base com as /Differences por cima. */
    private String[] codificacao(Object encoding) {
        Object e = resolver(encoding);
        String baseNome = e instanceof Nome n ? n.valor() : e instanceof Map<?, ?> d ? nome(d.get("BaseEncoding")) : "";
        String[] tabela = tabelaBase(baseNome);
        if (e instanceof Map<?, ?> d) {
            int codigo = 0;
            for (Object item : lista(d.get("Differences"))) {
                Object v = resolver(item);
                if (v instanceof Number n) {
                    codigo = n.intValue();
                } else if (v instanceof Nome glifo && codigo >= 0 && codigo < 256) {
                    tabela[codigo++] = Glifos.paraTexto(glifo.valor());
                }
            }
        }
        return tabela;
    }

    private static String[] tabelaBase(String nome) {
        Charset cs;
        try {
            cs = nome.equals("MacRomanEncoding") ? Charset.forName("x-MacRoman") : Charset.forName("windows-1252");
        } catch (RuntimeException e) {
            cs = StandardCharsets.ISO_8859_1;
        }
        String[] t = new String[256];
        for (int i = 0; i < 256; i++) {
            t[i] = i < 32 ? "" : new String(new byte[]{(byte) i}, cs);
        }
        return t;
    }

    private record Fonte(int bytesPorCodigo, Map<Integer, String> unicode, String[] base, Map<Integer, Double> larguras, double padrao) {

        static final Fonte PADRAO = new Fonte(1, Map.of(), tabelaBase("WinAnsiEncoding"), Map.of(), 500);

        String texto(int codigo) {
            String u = unicode.get(codigo);
            if (u != null) {
                return u;
            }
            if (base != null && codigo >= 0 && codigo < 256) {
                return base[codigo] == null ? "" : base[codigo];
            }
            return "";
        }

        double largura(int codigo) {
            Double l = larguras.get(codigo);
            return l == null || l <= 0 ? padrao : l;
        }
    }

    // --- Utilidades ---------------------------------------------------------------------------------------------

    private static String nome(Object o) {
        return o instanceof Nome n ? n.valor() : "";
    }

    private static int numero(Object o, int padrao) {
        return o instanceof Number n ? n.intValue() : padrao;
    }

    private static double num(Object o) {
        return o instanceof Number n ? n.doubleValue() : 0;
    }

    /** Posição de uma palavra-chave inteira (não parte de outra) entre {@code de} e {@code ate}; -1 se não houver. */
    private static int palavraChave(String texto, String chave, int de, int ate) {
        int i = texto.indexOf(chave, de);
        while (i >= 0 && i < ate) {
            boolean antes = i == 0 || !Character.isLetter(texto.charAt(i - 1));
            int depois = i + chave.length();
            boolean fim = depois >= texto.length() || !Character.isLetter(texto.charAt(depois));
            if (antes && fim) {
                return i;
            }
            i = texto.indexOf(chave, i + 1);
        }
        return -1;
    }

    // --- Tipos do analisador ---------------------------------------------------------------------------------------

    record Ref(int numero, int geracao) {
    }

    record Nome(String valor) {
    }

    record Operador(String nome) {
    }

    record Texto(byte[] bytes) {
    }

    /** Lê os valores do PDF (números, nomes, textos, listas, dicionários, referências) e os operadores do conteúdo. */
    static final class Lexico {

        static final Object FIM = new Object();
        private static final Object FECHA_LISTA = new Object();
        private static final Object FECHA_DICIONARIO = new Object();

        private final byte[] b;
        private final int fim;
        int pos;

        Lexico(byte[] b, int inicio, int fim) {
            this.b = b;
            this.pos = inicio;
            this.fim = Math.min(fim, b.length);
        }

        /** Um valor completo (sem operadores); FIM se acabou. */
        Object valor() {
            Object v = valorOuOperador();
            return v instanceof Operador ? FIM : v;
        }

        Object valorOuOperador() {
            return ler(0);
        }

        private Object ler(int nivel) {
            if (nivel > 64) {
                throw new IllegalStateException("aninhamento demais");
            }
            pularBrancos();
            if (pos >= fim) {
                return FIM;
            }
            int c = b[pos] & 0xFF;
            switch (c) {
                case '/':
                    return new Nome(lerNome());
                case '(':
                    return new Texto(lerTextoLiteral());
                case '[': {
                    pos++;
                    List<Object> lista = new ArrayList<>();
                    while (true) {
                        Object v = ler(nivel + 1);
                        if (v == FECHA_LISTA || v == FIM) {
                            return lista;
                        }
                        if (v != FECHA_DICIONARIO) {
                            lista.add(v);
                        }
                    }
                }
                case ']':
                    pos++;
                    return FECHA_LISTA;
                case '<':
                    if (pos + 1 < fim && b[pos + 1] == '<') {
                        pos += 2;
                        Map<String, Object> d = new LinkedHashMap<>();
                        while (true) {
                            Object k = ler(nivel + 1);
                            if (k == FECHA_DICIONARIO || k == FIM) {
                                return d;
                            }
                            if (!(k instanceof Nome chave)) {
                                continue;
                            }
                            Object v = ler(nivel + 1);
                            if (v == FECHA_DICIONARIO || v == FIM) {
                                return d;
                            }
                            d.put(chave.valor(), v);
                        }
                    }
                    return new Texto(lerTextoHex());
                case '>':
                    pos += (pos + 1 < fim && b[pos + 1] == '>') ? 2 : 1;
                    return FECHA_DICIONARIO;
                case '{':
                case '}':
                    pos++;
                    return ler(nivel + 1);
                default:
                    break;
            }
            if (c == '+' || c == '-' || c == '.' || (c >= '0' && c <= '9')) {
                Number n = lerNumero();
                if (n instanceof Long inteiro) {
                    int volta = pos;
                    pularBrancos();
                    if (pos < fim && Character.isDigit(b[pos])) {
                        Number g = lerNumero();
                        pularBrancos();
                        if (g instanceof Long geracao && pos < fim && b[pos] == 'R' && (pos + 1 >= fim || delimitadorOuBranco(b[pos + 1]))) {
                            pos++;
                            return new Ref(inteiro.intValue(), geracao.intValue());
                        }
                    }
                    pos = volta;
                }
                return n;
            }
            int inicio = pos;
            while (pos < fim && !delimitadorOuBranco(b[pos])) {
                pos++;
            }
            if (pos == inicio) {
                pos++;
                return ler(nivel);
            }
            String palavra = new String(b, inicio, pos - inicio, StandardCharsets.ISO_8859_1);
            return switch (palavra) {
                case "true" -> Boolean.TRUE;
                case "false" -> Boolean.FALSE;
                case "null" -> null;
                default -> new Operador(palavra);
            };
        }

        void pularImagemEmbutida() {
            // depois de BI vêm pares chave/valor até ID, um espaço e os bytes da imagem até " EI"
            while (true) {
                Object t = valorOuOperador();
                if (t == FIM || (t instanceof Operador op && op.nome().equals("ID"))) {
                    break;
                }
            }
            pos++;
            while (pos + 2 < fim) {
                if (branco(b[pos]) && b[pos + 1] == 'E' && b[pos + 2] == 'I' && (pos + 3 >= fim || delimitadorOuBranco(b[pos + 3]))) {
                    pos += 3;
                    return;
                }
                pos++;
            }
            pos = fim;
        }

        private void pularBrancos() {
            while (pos < fim) {
                byte c = b[pos];
                if (branco(c)) {
                    pos++;
                } else if (c == '%') {
                    while (pos < fim && b[pos] != '\n' && b[pos] != '\r') {
                        pos++;
                    }
                } else {
                    return;
                }
            }
        }

        private String lerNome() {
            pos++;
            StringBuilder sb = new StringBuilder();
            while (pos < fim && !delimitadorOuBranco(b[pos])) {
                char c = (char) (b[pos] & 0xFF);
                if (c == '#' && pos + 2 < fim && Character.digit((char) b[pos + 1], 16) >= 0 && Character.digit((char) b[pos + 2], 16) >= 0) {
                    sb.append((char) Integer.parseInt(new String(b, pos + 1, 2, StandardCharsets.ISO_8859_1), 16));
                    pos += 3;
                } else {
                    sb.append(c);
                    pos++;
                }
            }
            return sb.toString();
        }

        private byte[] lerTextoLiteral() {
            pos++;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            int nivel = 1;
            while (pos < fim) {
                int c = b[pos++] & 0xFF;
                if (c == '\\' && pos < fim) {
                    int e = b[pos++] & 0xFF;
                    switch (e) {
                        case 'n' -> out.write('\n');
                        case 'r' -> out.write('\r');
                        case 't' -> out.write('\t');
                        case 'b' -> out.write('\b');
                        case 'f' -> out.write('\f');
                        case '\r' -> {
                            if (pos < fim && b[pos] == '\n') {
                                pos++;
                            }
                        }
                        case '\n' -> {
                            // continuação de linha
                        }
                        default -> {
                            if (e >= '0' && e <= '7') {
                                int v = e - '0';
                                for (int k = 0; k < 2 && pos < fim && b[pos] >= '0' && b[pos] <= '7'; k++) {
                                    v = v * 8 + (b[pos++] - '0');
                                }
                                out.write(v & 0xFF);
                            } else {
                                out.write(e);
                            }
                        }
                    }
                } else if (c == '(') {
                    nivel++;
                    out.write(c);
                } else if (c == ')') {
                    if (--nivel == 0) {
                        break;
                    }
                    out.write(c);
                } else {
                    out.write(c);
                }
            }
            return out.toByteArray();
        }

        private byte[] lerTextoHex() {
            pos++;
            int inicio = pos;
            while (pos < fim && b[pos] != '>') {
                pos++;
            }
            byte[] hex = Arrays.copyOfRange(b, inicio, pos);
            pos++;
            return deHex(hex);
        }

        private Number lerNumero() {
            int inicio = pos;
            if (b[pos] == '+' || b[pos] == '-') {
                pos++;
            }
            boolean ponto = false;
            while (pos < fim && (Character.isDigit(b[pos]) || (b[pos] == '.' && !ponto))) {
                ponto |= b[pos] == '.';
                pos++;
            }
            String s = new String(b, inicio, pos - inicio, StandardCharsets.ISO_8859_1);
            try {
                if (!ponto) {
                    return Long.parseLong(s.startsWith("+") ? s.substring(1) : s);
                }
                return Double.parseDouble(s.equals(".") || s.equals("-.") ? "0" : s);
            } catch (NumberFormatException e) {
                return 0L;
            }
        }

        private static boolean branco(byte c) {
            return c == ' ' || c == '\n' || c == '\r' || c == '\t' || c == '\f' || c == 0;
        }

        private static boolean delimitadorOuBranco(byte c) {
            return branco(c) || c == '(' || c == ')' || c == '<' || c == '>' || c == '[' || c == ']' || c == '{' || c == '}' || c == '/' || c == '%';
        }
    }

    /** Nomes de glifos ("aacute", "uni00E9", "quoteright") para texto. */
    static final class Glifos {

        private static final Map<String, String> NOMES = new HashMap<>();
        private static final Map<String, String> ACENTOS = Map.of("acute", "́", "grave", "̀", "circumflex", "̂", "tilde", "̃",
                "dieresis", "̈", "ring", "̊", "cedilla", "̧", "caron", "̌");

        static {
            String[] digitos = {"zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine"};
            for (int i = 0; i < 10; i++) {
                NOMES.put(digitos[i], String.valueOf(i));
            }
            String[][] pares = {{"space", " "}, {"nbspace", " "}, {"exclam", "!"}, {"quotedbl", "\""}, {"numbersign", "#"}, {"dollar", "$"},
                    {"percent", "%"}, {"ampersand", "&"}, {"quotesingle", "'"}, {"parenleft", "("}, {"parenright", ")"}, {"asterisk", "*"},
                    {"plus", "+"}, {"comma", ","}, {"hyphen", "-"}, {"minus", "-"}, {"period", "."}, {"slash", "/"}, {"colon", ":"},
                    {"semicolon", ";"}, {"less", "<"}, {"equal", "="}, {"greater", ">"}, {"question", "?"}, {"at", "@"},
                    {"bracketleft", "["}, {"backslash", "\\"}, {"bracketright", "]"}, {"underscore", "_"}, {"braceleft", "{"},
                    {"bar", "|"}, {"braceright", "}"}, {"asciitilde", "~"}, {"quoteleft", "‘"}, {"quoteright", "’"},
                    {"quotedblleft", "“"}, {"quotedblright", "”"}, {"endash", "–"}, {"emdash", "—"}, {"bullet", "•"},
                    {"ellipsis", "…"}, {"degree", "°"}, {"ordfeminine", "ª"}, {"ordmasculine", "º"}, {"germandbls", "ß"},
                    {"ae", "æ"}, {"AE", "Æ"}, {"oslash", "ø"}, {"Oslash", "Ø"}, {"euro", "€"}, {"section", "§"}, {"copyright", "©"},
                    {"registered", "®"}, {"trademark", "™"}, {"fi", "fi"}, {"fl", "fl"}, {"guillemotleft", "«"}, {"guillemotright", "»"},
                    {"exclamdown", "¡"}, {"questiondown", "¿"}, {"sterling", "£"}, {"yen", "¥"}, {"cent", "¢"}, {"multiply", "×"},
                    {"divide", "÷"}, {"plusminus", "±"}, {"periodcentered", "·"}, {"dotlessi", "ı"}};
            for (String[] p : pares) {
                NOMES.put(p[0], p[1]);
            }
        }

        static String paraTexto(String glifo) {
            if (glifo == null || glifo.isEmpty()) {
                return "";
            }
            String g = glifo.contains(".") ? glifo.substring(0, glifo.indexOf('.')) : glifo;
            if (g.length() == 1) {
                return g;
            }
            String conhecido = NOMES.get(g);
            if (conhecido != null) {
                return conhecido;
            }
            try {
                if (g.startsWith("uni") && g.length() >= 7) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 3; i + 4 <= g.length(); i += 4) {
                        sb.append((char) Integer.parseInt(g.substring(i, i + 4), 16));
                    }
                    return sb.toString();
                }
                if (g.startsWith("u") && g.length() >= 5 && g.length() <= 7) {
                    return new String(Character.toChars(Integer.parseInt(g.substring(1), 16)));
                }
            } catch (IllegalArgumentException e) {
                return "";
            }
            for (Map.Entry<String, String> a : ACENTOS.entrySet()) {
                if (g.length() == 1 + a.getKey().length() && g.endsWith(a.getKey())) {
                    return Normalizer.normalize(g.charAt(0) + a.getValue(), Normalizer.Form.NFC);
                }
            }
            return "";
        }
    }
}
