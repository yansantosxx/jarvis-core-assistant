package com.jarvis.infrastructure.voice.piper;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.texto.Textos;
import com.jarvis.domain.voice.CatalogoDeVozes;
import com.jarvis.domain.voice.PreferenciaDeVoz;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * As vozes do Piper são arquivos {@code <idioma>-<nome>-<qualidade>.onnx} (mais um {@code .onnx.json}
 * ao lado) numa pasta. Qualquer voz que você colocar lá aparece na lista, sem reiniciar. A escolha
 * fica guardada em disco; sem escolha, vale a voz padrão da configuração.
 */
public class CatalogoDeVozesPiper implements CatalogoDeVozes {

    private static final List<String> QUALIDADES = List.of("high", "medium", "low", "x_low");

    private final Path pasta;
    private final Path modeloPadrao;
    private final PreferenciaDeVoz preferencia;

    public CatalogoDeVozesPiper(Path pasta, Path modeloPadrao, PreferenciaDeVoz preferencia) {
        this.pasta = pasta;
        this.modeloPadrao = modeloPadrao;
        this.preferencia = preferencia;
    }

    @Override
    public List<VozLocal> listar() {
        return instaladas().entrySet().stream().map(e -> new VozLocal(e.getKey(), nomeDe(e.getKey()))).toList();
    }

    @Override
    public Optional<VozLocal> atual() {
        Map<String, Path> instaladas = instaladas();
        String id = idDoModelo(modeloAtual());
        return instaladas.containsKey(id) ? Optional.of(new VozLocal(id, nomeDe(id))) : Optional.empty();
    }

    /** Arquivo da voz que deve falar agora: a escolhida, se ainda existir, senão a padrão. */
    public Path modeloAtual() {
        Optional<String> escolhida = preferencia.ler();
        if (escolhida.isPresent()) {
            Path caminho = instaladas().get(escolhida.get());
            if (caminho != null) {
                return caminho;
            }
        }
        if (!Files.isRegularFile(modeloPadrao)) {
            // a voz padrão ainda não foi baixada: fala com a primeira que existir em vez de quebrar
            return instaladas().values().stream().findFirst().orElse(modeloPadrao);
        }
        return modeloPadrao;
    }

    @Override
    public VozLocal escolher(String referencia) {
        Map<String, Path> instaladas = instaladas();
        if (instaladas.isEmpty()) {
            throw new RegraDeNegocioException("Não encontrei nenhuma voz instalada em " + pasta
                    + ". Rode scripts\\instalar-local.ps1 ou coloque arquivos .onnx e .onnx.json nessa pasta.");
        }
        String busca = Textos.normalizar(referencia);
        if (busca.isEmpty()) {
            throw new RegraDeNegocioException("Diga qual voz. Tenho: " + nomes(instaladas) + ".");
        }
        String escolhida = instaladas.keySet().stream()
                .filter(id -> Textos.normalizar(id).equals(busca))
                .findFirst()
                .orElseGet(() -> instaladas.keySet().stream()
                        .filter(id -> Textos.normalizar(id).contains(busca) || Textos.normalizar(nomeDe(id)).contains(busca))
                        .findFirst()
                        .orElse(null));
        if (escolhida == null) {
            throw new RegraDeNegocioException("Não tenho a voz \"" + referencia + "\". Tenho: " + nomes(instaladas) + ".");
        }
        preferencia.gravar(escolhida);
        return new VozLocal(escolhida, nomeDe(escolhida));
    }

    // --- Apoio ----------------------------------------------------------------------------

    /** id -> arquivo, só vozes com o .onnx.json ao lado; melhores qualidades primeiro dentro do mesmo nome. */
    private Map<String, Path> instaladas() {
        Map<String, Path> mapa = new LinkedHashMap<>();
        List<Path> arquivos = new ArrayList<>();
        if (Files.isDirectory(pasta)) {
            try (Stream<Path> itens = Files.list(pasta)) {
                itens.filter(p -> p.getFileName().toString().endsWith(".onnx") && Files.isRegularFile(p)
                                && Files.isRegularFile(p.resolveSibling(p.getFileName() + ".json")))
                        .forEach(arquivos::add);
            } catch (IOException e) {
                // pasta ilegível: lista só a padrão, se existir
            }
        }
        if (Files.isRegularFile(modeloPadrao) && arquivos.stream().noneMatch(p -> idDoModelo(p).equals(idDoModelo(modeloPadrao)))) {
            arquivos.add(modeloPadrao);
        }
        arquivos.sort((a, b) -> chaveDeOrdem(idDoModelo(a)).compareTo(chaveDeOrdem(idDoModelo(b))));
        for (Path p : arquivos) {
            mapa.put(idDoModelo(p), p);
        }
        return mapa;
    }

    private static String idDoModelo(Path modelo) {
        String nome = modelo.getFileName().toString();
        return nome.endsWith(".onnx") ? nome.substring(0, nome.length() - 5) : nome;
    }

    /** Nome da voz, depois qualidade da melhor para a pior. */
    private static String chaveDeOrdem(String id) {
        String[] partes = id.split("-");
        String nome = partes.length >= 2 ? partes[1] : id;
        int q = partes.length >= 3 ? QUALIDADES.indexOf(partes[2]) : QUALIDADES.size();
        return nome.toLowerCase(Locale.ROOT) + "-" + (q < 0 ? QUALIDADES.size() : q);
    }

    /** {@code pt_BR-cadu-medium} vira "Cadu (medium)"; vozes de outro idioma mostram o idioma. */
    static String nomeDe(String id) {
        String[] partes = id.split("-");
        if (partes.length < 3) {
            return id;
        }
        String nome = partes[1].substring(0, 1).toUpperCase(Locale.ROOT) + partes[1].substring(1);
        String idioma = partes[0].equals("pt_BR") ? "" : partes[0] + " ";
        return idioma + nome + " (" + partes[2] + ")";
    }

    private static String nomes(Map<String, Path> instaladas) {
        return instaladas.keySet().stream().map(CatalogoDeVozesPiper::nomeDe).collect(Collectors.joining(", "));
    }
}
