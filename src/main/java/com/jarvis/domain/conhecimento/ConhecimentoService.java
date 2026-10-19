package com.jarvis.domain.conhecimento;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.memoria.FiltroDeSegredos;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Os documentos do usuário: indexa (divide em trechos e cria vetores), busca por relevância
 * (vetor semântico quando o Ollama responde, vetor lexical sempre) e monta o contexto que entra
 * no prompt do General (RAG).
 */
public class ConhecimentoService {

    private com.jarvis.domain.aprendizado.Aprendizado aprendizado = com.jarvis.domain.aprendizado.Aprendizado.NENHUM;

    public void usarAprendizado(com.jarvis.domain.aprendizado.Aprendizado aprendizado) {
        this.aprendizado = aprendizado;
    }


    public static final String PREFIXO_ARQUIVO = "arquivo:";
    public static final String PREFIXO_NOTA = "nota:";
    public static final String PREFIXO_WEB = "web:";

    private static final double PESO_SEMANTICO = 0.7;
    /** Nota mínima da mistura semântica + lexical. */
    private static final double MINIMO_HIBRIDO = 0.45;
    /** Quando há palavras em comum, vale mesmo que o embedding discorde (nomes próprios, siglas...). */
    private static final double MINIMO_LEXICAL_COM_SEMANTICO = 0.30;
    private static final double MINIMO_LEXICAL = 0.15;
    private static final long TAMANHO_MAXIMO_DE_ARQUIVO = 1_000_000;
    private static final int MAXIMO_DE_ARQUIVOS = 500;
    private static final int MAXIMO_DE_PROFUNDIDADE = 5;
    private static final int TAMANHO_MAXIMO_DA_NOTA = 20_000;
    private static final Set<String> EXTENSOES = Set.of(".md", ".txt");

    /** O que aconteceu ao ler a pasta. */
    public record Resumo(int arquivos, int atualizados, int removidos, int trechos, boolean comSemantico) {
    }

    /** Controla se o serviço de embeddings caiu durante uma rodada, para não tentar de novo a cada trecho. */
    private static final class Circuito {
        boolean aberto;
    }

    private final ConhecimentoRepository repository;
    private final Embedder embedder;
    private final int tamanhoDoTrecho;
    private final int sobreposicao;

    public ConhecimentoService(ConhecimentoRepository repository, Embedder embedder,
                               int tamanhoDoTrecho, int sobreposicao) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.embedder = Objects.requireNonNull(embedder, "embedder");
        this.tamanhoDoTrecho = tamanhoDoTrecho;
        this.sobreposicao = sobreposicao;
        Chunker.dividir("validação", tamanhoDoTrecho, sobreposicao);
    }

    // --- Indexação -----------------------------------------------------------------------

    /** Guarda uma nota digitada ou ditada pelo usuário como uma fonte própria. */
    public synchronized Fonte anotar(String titulo, String texto) {
        String nome = titulo == null ? "" : titulo.strip().replaceAll("\\s+", " ");
        String corpo = texto == null ? "" : texto.strip();
        if (nome.isEmpty() || corpo.isEmpty()) {
            throw new RegraDeNegocioException("Uma nota precisa de título e de texto.");
        }
        if (corpo.length() > TAMANHO_MAXIMO_DA_NOTA) {
            throw new RegraDeNegocioException("Nota longa demais (máximo " + TAMANHO_MAXIMO_DA_NOTA
                    + " caracteres). Salve como arquivo .md na pasta de conhecimento.");
        }
        if (FiltroDeSegredos.contemSegredo(corpo)) {
            throw new RegraDeNegocioException(
                    "Não guardo senhas, tokens, chaves de API, CPF nem números de cartão em notas.");
        }
        String fonte = PREFIXO_NOTA + nome;
        indexar(fonte, corpo, new Circuito());
        aprendizado.ocorreu(com.jarvis.domain.aprendizado.Evento.NOTA);
        return listarFontes().stream().filter(f -> f.nome().equals(fonte)).findFirst().orElseThrow();
    }

    /**
     * Guarda o conteúdo de uma fonte pública da internet (ex.: notícias de um feed), substituindo a
     * versão anterior. Não passa pelo limite das notas porque vem de fora, não do usuário.
     *
     * @return {@code true} se mudou, {@code false} se o conteúdo era igual ao já indexado
     */
    public synchronized boolean atualizarFonteExterna(String nome, String texto) {
        String limpo = nome == null ? "" : nome.strip();
        if (limpo.isEmpty() || texto == null || texto.isBlank()) {
            throw new RegraDeNegocioException("Uma fonte pública precisa de nome e de texto.");
        }
        return indexar(PREFIXO_WEB + limpo, texto.strip(), new Circuito());
    }

    /**
     * Sincroniza a pasta com o índice: indexa arquivos novos ou alterados, remove do índice os
     * arquivos que sumiram. Só lê {@code .md} e {@code .txt}, sem seguir atalhos, até 5 níveis.
     */
    public synchronized Resumo sincronizarPasta(Path pasta) {
        Path raiz = pasta.toAbsolutePath().normalize();
        if (!Files.isDirectory(raiz)) {
            throw new RegraDeNegocioException("A pasta de conhecimento não existe: " + raiz);
        }
        Circuito circuito = new Circuito();
        Map<String, Path> arquivos = new LinkedHashMap<>();
        try (Stream<Path> caminhos = Files.walk(raiz, MAXIMO_DE_PROFUNDIDADE)) {
            caminhos.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                    .filter(p -> !p.getFileName().toString().startsWith("."))
                    .filter(p -> EXTENSOES.contains(extensao(p)))
                    .sorted()
                    .limit(MAXIMO_DE_ARQUIVOS)
                    .forEach(p -> arquivos.put(PREFIXO_ARQUIVO + relativo(raiz, p), p));
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível ler a pasta " + raiz + ": " + e.getMessage(), e);
        }

        int atualizados = 0;
        for (Map.Entry<String, Path> arquivo : arquivos.entrySet()) {
            String texto = lerArquivo(arquivo.getValue());
            if (texto != null && indexar(arquivo.getKey(), texto, circuito)) {
                atualizados++;
            }
        }
        int removidos = 0;
        for (Fonte fonte : listarFontes()) {
            if (fonte.nome().startsWith(PREFIXO_ARQUIVO) && !arquivos.containsKey(fonte.nome())) {
                repository.removerFonte(fonte.nome());
                removidos++;
            }
        }
        List<Fonte> fontes = listarFontes();
        int trechos = fontes.stream().mapToInt(Fonte::trechos).sum();
        boolean semantico = !fontes.isEmpty() && fontes.stream().allMatch(Fonte::comSemantico);
        return new Resumo(arquivos.size(), atualizados, removidos, trechos, semantico);
    }

    /** @return {@code true} se a fonte foi (re)indexada, {@code false} se já estava em dia */
    private boolean indexar(String fonte, String texto, Circuito circuito) {
        String hash = sha256(texto);
        List<Trecho> atuais = trechosDa(fonte);
        if (!atuais.isEmpty() && atuais.stream().allMatch(t -> t.hashDaFonte().equals(hash) && t.semantico() != null)) {
            return false;
        }
        List<String> pedacos = Chunker.dividir(texto, tamanhoDoTrecho, sobreposicao);
        List<Trecho> novos = new ArrayList<>(pedacos.size());
        for (int i = 0; i < pedacos.size(); i++) {
            String pedaco = pedacos.get(i);
            novos.add(new Trecho(fonte, hash, i, pedaco, VetorLexico.de(pedaco), vetorSemantico(pedaco, circuito)));
        }
        repository.substituirFonte(fonte, novos);
        return true;
    }

    private float[] vetorSemantico(String texto, Circuito circuito) {
        if (circuito.aberto) {
            return null;
        }
        try {
            return embedder.vetorizar(texto);
        } catch (FalhaDeEmbeddingException e) {
            circuito.aberto = true;
            return null;
        }
    }

    // --- Consulta ------------------------------------------------------------------------

    public List<Fonte> listarFontes() {
        Map<String, List<Trecho>> porFonte = new LinkedHashMap<>();
        for (Trecho trecho : repository.listarTodos()) {
            porFonte.computeIfAbsent(trecho.fonte(), k -> new ArrayList<>()).add(trecho);
        }
        return porFonte.entrySet().stream()
                .map(e -> new Fonte(e.getKey(), e.getValue().size(),
                        e.getValue().stream().allMatch(t -> t.semantico() != null)))
                .sorted(Comparator.comparing(Fonte::nome))
                .toList();
    }

    public int esquecerFonte(String nome) {
        String procurada = nome == null ? "" : nome.strip();
        int removidos = repository.removerFonte(procurada);
        if (removidos == 0) {
            throw new RegraDeNegocioException("Não existe a fonte '" + procurada + "'. Veja a lista de fontes.");
        }
        return removidos;
    }

    /** Os {@code limite} trechos mais relevantes para a consulta, do melhor para o pior. */
    public List<TrechoEncontrado> buscar(String consulta, int limite) {
        if (consulta == null || consulta.isBlank()) {
            return List.of();
        }
        List<Trecho> todos = repository.listarTodos();
        if (todos.isEmpty()) {
            return List.of();
        }
        float[] lexicoDaConsulta = VetorLexico.de(consulta);
        float[] semanticoDaConsulta = null;
        if (todos.stream().anyMatch(t -> t.semantico() != null)) {
            try {
                semanticoDaConsulta = embedder.vetorizar(consulta.length() > 2000 ? consulta.substring(0, 2000) : consulta);
            } catch (FalhaDeEmbeddingException e) {
                semanticoDaConsulta = null;
            }
        }
        List<TrechoEncontrado> encontrados = new ArrayList<>();
        for (Trecho trecho : todos) {
            double lexical = Similaridade.cosseno(lexicoDaConsulta, trecho.lexico());
            double pontuacao;
            boolean aceito;
            if (semanticoDaConsulta != null && trecho.semantico() != null) {
                double semantica = Similaridade.cosseno(semanticoDaConsulta, trecho.semantico());
                double hibrida = PESO_SEMANTICO * semantica + (1 - PESO_SEMANTICO) * lexical;
                aceito = hibrida >= MINIMO_HIBRIDO || lexical >= MINIMO_LEXICAL_COM_SEMANTICO;
                pontuacao = Math.max(hibrida, lexical);
            } else {
                aceito = lexical >= MINIMO_LEXICAL;
                pontuacao = lexical;
            }
            if (aceito) {
                encontrados.add(new TrechoEncontrado(trecho.fonte(), trecho.texto(), pontuacao));
            }
        }
        return encontrados.stream()
                .sorted(Comparator.comparingDouble(TrechoEncontrado::pontuacao).reversed())
                .limit(Math.max(1, limite))
                .toList();
    }

    /**
     * Texto pronto para o prompt: os melhores trechos para a pergunta, rotulados com a fonte,
     * até {@code limiteDeCaracteres}. Vazio se nada for relevante.
     */
    public String contextoPara(String pergunta, int quantidade, int limiteDeCaracteres) {
        StringBuilder contexto = new StringBuilder();
        for (TrechoEncontrado achado : buscar(pergunta, quantidade)) {
            String bloco = "[" + achado.fonte() + "] " + achado.texto() + "\n";
            if (contexto.length() + bloco.length() > limiteDeCaracteres) {
                if (contexto.length() == 0) {
                    contexto.append(bloco, 0, Math.min(bloco.length(), limiteDeCaracteres));
                }
                break;
            }
            contexto.append(bloco);
        }
        return contexto.toString().stripTrailing();
    }

    // --- Utilidades ----------------------------------------------------------------------

    private List<Trecho> trechosDa(String fonte) {
        return repository.listarTodos().stream().filter(t -> t.fonte().equals(fonte)).toList();
    }

    private static String lerArquivo(Path arquivo) {
        try {
            if (Files.size(arquivo) > TAMANHO_MAXIMO_DE_ARQUIVO) {
                return null;
            }
            return Files.readString(arquivo, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;   // ilegível ou não é UTF-8: ignora o arquivo
        }
    }

    private static String extensao(Path arquivo) {
        String nome = arquivo.getFileName().toString().toLowerCase(Locale.ROOT);
        int ponto = nome.lastIndexOf('.');
        return ponto < 0 ? "" : nome.substring(ponto);
    }

    private static String relativo(Path raiz, Path arquivo) {
        return raiz.relativize(arquivo).toString().replace('\\', '/');
    }

    private static String sha256(String texto) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
