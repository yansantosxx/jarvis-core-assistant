package com.jarvis.domain.memoria;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.texto.Textos;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * A memória de longo prazo do Jarvis sobre o usuário: grava (sem duplicar e sem dados
 * sensíveis), esquece, busca e resume o que sabe para entrar no prompt do General.
 */
public class MemoriaService {

    private com.jarvis.domain.aprendizado.Aprendizado aprendizado = com.jarvis.domain.aprendizado.Aprendizado.NENHUM;

    public void usarAprendizado(com.jarvis.domain.aprendizado.Aprendizado aprendizado) {
        this.aprendizado = aprendizado;
    }


    public static final int TAMANHO_MAXIMO_DO_TEXTO = 300;
    public static final int QUANTIDADE_MAXIMA = 500;
    private static final double LIMIAR_DE_DUPLICADA = 0.7;

    /** Resultado de {@link #lembrar}: a memória e se ela é nova ou já existia. */
    public record Resultado(Memoria memoria, boolean nova) {
    }

    private final MemoriaRepository repository;
    private final Clock clock;

    public MemoriaService(MemoriaRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Guarda algo sobre o usuário. Se já existe uma memória praticamente igual, devolve a existente.
     *
     * @throws RegraDeNegocioException texto vazio, longo demais, sensível ou memória cheia
     */
    public synchronized Resultado lembrar(String texto, CategoriaMemoria categoria) {
        String limpo = texto == null ? "" : texto.strip().replaceAll("\\s+", " ");
        if (limpo.length() < 3) {
            throw new RegraDeNegocioException("O que devo lembrar? O texto está vazio.");
        }
        if (limpo.length() > TAMANHO_MAXIMO_DO_TEXTO) {
            throw new RegraDeNegocioException("Texto longo demais para uma memória (máximo "
                    + TAMANHO_MAXIMO_DO_TEXTO + " caracteres). Resuma em uma frase.");
        }
        if (FiltroDeSegredos.contemSegredo(limpo)) {
            throw new RegraDeNegocioException(
                    "Não guardo senhas, tokens, chaves de API, CPF nem números de cartão na memória.");
        }
        List<Memoria> existentes = repository.listarTodas();
        Set<String> palavras = Textos.palavras(limpo);
        for (Memoria existente : existentes) {
            if (Textos.normalizar(existente.texto()).equals(Textos.normalizar(limpo))
                    || Textos.jaccard(palavras, Textos.palavras(existente.texto())) >= LIMIAR_DE_DUPLICADA) {
                return new Resultado(existente, false);
            }
        }
        if (existentes.size() >= QUANTIDADE_MAXIMA) {
            throw new RegraDeNegocioException("A memória está cheia (" + QUANTIDADE_MAXIMA
                    + " itens). Peça para esquecer algo antes de guardar mais.");
        }
        CategoriaMemoria tipo = categoria == null ? CategoriaMemoria.FATO : categoria;
        Memoria nova = new Memoria(proximoId(existentes), limpo, tipo, Instant.now(clock));
        repository.salvar(nova);
        aprendizado.ocorreu(com.jarvis.domain.aprendizado.Evento.MEMORIA_NOVA);
        return new Resultado(nova, true);
    }

    public synchronized Memoria esquecer(String id) {
        String procurado = id == null ? "" : id.strip();
        return repository.remover(procurado).orElseThrow(() -> new MemoriaNaoEncontradaException(procurado));
    }

    /** Da mais recente para a mais antiga. */
    public List<Memoria> listar() {
        return repository.listarTodas().stream()
                .sorted(Comparator.comparing(Memoria::criadaEm, Comparator.reverseOrder())
                        .thenComparing(Memoria::id, Comparator.reverseOrder()))
                .toList();
    }

    /** Memórias que compartilham palavras com a consulta, as mais parecidas primeiro. */
    public List<Memoria> buscar(String consulta, int limite) {
        Set<String> procuradas = Textos.palavras(consulta);
        if (procuradas.isEmpty()) {
            return List.of();
        }
        record Pontuada(Memoria memoria, int pontos) {
        }
        List<Pontuada> pontuadas = new ArrayList<>();
        for (Memoria memoria : repository.listarTodas()) {
            Set<String> palavras = Textos.palavras(memoria.texto());
            int pontos = 0;
            for (String procurada : procuradas) {
                if (palavras.contains(procurada)) {
                    pontos++;
                }
            }
            if (pontos > 0) {
                pontuadas.add(new Pontuada(memoria, pontos));
            }
        }
        return pontuadas.stream()
                .sorted(Comparator.comparingInt(Pontuada::pontos).reversed()
                        .thenComparing(p -> p.memoria().criadaEm(), Comparator.reverseOrder()))
                .limit(Math.max(1, limite))
                .map(Pontuada::memoria)
                .toList();
    }

    /**
     * Resumo do que o Jarvis sabe, agrupado por categoria (mais recentes primeiro), cortado em
     * {@code limiteDeCaracteres}. É o que entra no prompt a cada mensagem.
     */
    public String perfil(int limiteDeCaracteres) {
        List<Memoria> todas = listar();
        if (todas.isEmpty()) {
            return "Ainda não sei nada sobre o usuário.";
        }
        Map<CategoriaMemoria, List<Memoria>> porCategoria = new EnumMap<>(CategoriaMemoria.class);
        for (Memoria memoria : todas) {
            porCategoria.computeIfAbsent(memoria.categoria(), k -> new ArrayList<>()).add(memoria);
        }
        StringBuilder texto = new StringBuilder();
        int omitidas = 0;
        for (Map.Entry<CategoriaMemoria, List<Memoria>> grupo : porCategoria.entrySet()) {
            String cabecalho = grupo.getKey().titulo() + ":\n";
            boolean cabecalhoEscrito = false;
            for (Memoria memoria : grupo.getValue()) {
                String linha = "- " + memoria.texto() + "\n";
                int extra = (cabecalhoEscrito ? 0 : cabecalho.length()) + linha.length();
                if (texto.length() + extra > limiteDeCaracteres) {
                    omitidas++;
                    continue;
                }
                if (!cabecalhoEscrito) {
                    texto.append(cabecalho);
                    cabecalhoEscrito = true;
                }
                texto.append(linha);
            }
        }
        if (omitidas > 0) {
            texto.append("(+").append(omitidas).append(" memórias menos recentes omitidas; use a busca de memórias)\n");
        }
        return texto.toString().stripTrailing();
    }

    private static String proximoId(List<Memoria> existentes) {
        int maior = 0;
        for (Memoria memoria : existentes) {
            String id = memoria.id();
            if (id.startsWith("MEM-")) {
                try {
                    maior = Math.max(maior, Integer.parseInt(id.substring(4)));
                } catch (NumberFormatException ignorado) {
                    // id fora do padrão: não conta
                }
            }
        }
        return "MEM-%03d".formatted(maior + 1);
    }
}
