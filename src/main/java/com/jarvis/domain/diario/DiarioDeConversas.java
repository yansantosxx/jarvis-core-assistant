package com.jarvis.domain.diario;

import com.jarvis.domain.memoria.FiltroDeSegredos;
import com.jarvis.domain.texto.Textos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Diário persistente de palavras-chave: o que você conversou com o Jarvis e o que o microfone
 * captou, ligado às pessoas citadas ou presentes. Fica em disco (e entra no backup), ao contrário
 * do que a escuta guarda em memória. Só palavras, nunca frases. Segredos são descartados.
 * Nunca derruba quem o chama: falha ao gravar vira aviso no log.
 */
public class DiarioDeConversas {

    private static final Logger log = LoggerFactory.getLogger(DiarioDeConversas.class);

    public static final int MAXIMO_DE_ANOTACOES = 3000;
    public static final int DIAS_GUARDADOS = 365;
    public static final int MAXIMO_DE_PALAVRAS = 8;
    private static final int TAMANHO_MINIMO_DA_PALAVRA = 4;
    private static final int LIMITE_DO_RESUMO = 1500;

    private final DiarioRepository repository;
    private final Clock clock;
    private final Supplier<Collection<String>> nomesConhecidos;
    private List<Anotacao> anotacoes;

    /** @param nomesConhecidos nomes das pessoas cadastradas, para ligar a mensagem a quem foi citado */
    public DiarioDeConversas(DiarioRepository repository, Clock clock, Supplier<Collection<String>> nomesConhecidos) {
        this.repository = repository;
        this.clock = clock;
        this.nomesConhecidos = nomesConhecidos;
    }

    /** Anota as palavras-chave de algo que o usuário disse ao Jarvis. */
    public synchronized void registrarMensagemDoUsuario(String texto) {
        try {
            if (texto == null || texto.isBlank() || FiltroDeSegredos.contemSegredo(texto)) {
                return;
            }
            List<String> palavras = principais(Textos.listaDePalavras(texto));
            List<String> citadas = pessoasCitadas(texto);
            if (palavras.isEmpty() && citadas.isEmpty()) {
                return;
            }
            adicionar(new Anotacao(Instant.now(clock), "voce", citadas, palavras));
        } catch (RuntimeException e) {
            log.warn("Não consegui anotar no diário: {}", e.getMessage());
        }
    }

    /** Anota uma conversa captada pelo microfone; {@code com} é o nome da pessoa ou o rótulo da voz ("voz a"). */
    public synchronized void registrarAmbiente(String com, Instant quando, Collection<String> palavras) {
        try {
            if (palavras == null || palavras.isEmpty()) {
                return;
            }
            List<String> limpas = palavras.stream().filter(p -> !FiltroDeSegredos.contemSegredo(p)).limit(MAXIMO_DE_PALAVRAS).toList();
            if (limpas.isEmpty()) {
                return;
            }
            adicionar(new Anotacao(quando, "ambiente", com == null || com.isBlank() ? List.of() : List.of(com), limpas));
        } catch (RuntimeException e) {
            log.warn("Não consegui anotar no diário: {}", e.getMessage());
        }
    }

    public synchronized List<Anotacao> recentes(Duration janela) {
        Instant desde = Instant.now(clock).minus(janela);
        return carregadas().stream().filter(a -> !a.quando().isBefore(desde)).toList();
    }

    /** Texto para o General: assuntos mais frequentes e, por pessoa, as palavras de cada uma. */
    public synchronized String resumo(int dias) {
        List<Anotacao> lista = recentes(Duration.ofDays(Math.max(1, Math.min(dias, DIAS_GUARDADOS))));
        if (lista.isEmpty()) {
            return "O diário não tem anotações nesse período.";
        }
        StringBuilder sb = new StringBuilder("Diário dos últimos " + dias + " dias (" + lista.size() + " anotações).\nAssuntos mais comuns: ")
                .append(maisFrequentes(lista.stream().flatMap(a -> a.palavras().stream()).toList(), 10)).append('.');
        Map<String, List<String>> porPessoa = new LinkedHashMap<>();
        for (Anotacao a : lista) {
            for (String p : a.pessoas()) {
                porPessoa.computeIfAbsent(p, k -> new ArrayList<>()).addAll(a.palavras());
            }
        }
        for (Map.Entry<String, List<String>> e : porPessoa.entrySet()) {
            sb.append("\n").append(e.getKey()).append(": ").append(maisFrequentes(e.getValue(), 6)).append('.');
            if (sb.length() > LIMITE_DO_RESUMO) {
                sb.append("\n(há mais pessoas; peça por uma delas)");
                break;
            }
        }
        return sb.toString();
    }

    // --- Apoio ----------------------------------------------------------------------------

    private void adicionar(Anotacao nova) {
        List<Anotacao> lista = new ArrayList<>(carregadas());
        lista.add(nova);
        Instant corte = Instant.now(clock).minus(Duration.ofDays(DIAS_GUARDADOS));
        lista.removeIf(a -> a.quando().isBefore(corte));
        if (lista.size() > MAXIMO_DE_ANOTACOES) {
            lista = new ArrayList<>(lista.subList(lista.size() - MAXIMO_DE_ANOTACOES, lista.size()));
        }
        repository.salvar(lista);
        anotacoes = lista;
    }

    private List<Anotacao> carregadas() {
        if (anotacoes == null) {
            anotacoes = new ArrayList<>(repository.listar());
        }
        return anotacoes;
    }

    private List<String> principais(List<String> palavras) {
        Map<String, Integer> contagem = new LinkedHashMap<>();
        for (String p : palavras) {
            if (p.length() >= TAMANHO_MINIMO_DA_PALAVRA && !p.matches(".*\\d.*")) {
                contagem.merge(p, 1, Integer::sum);
            }
        }
        return contagem.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(MAXIMO_DE_PALAVRAS)
                .map(Map.Entry::getKey)
                .toList();
    }

    private List<String> pessoasCitadas(String texto) {
        Set<String> palavrasDoTexto = new HashSet<>(List.of(Textos.normalizar(texto).split(" ")));
        List<String> citadas = new ArrayList<>();
        try {
            for (String nome : nomesConhecidos.get()) {
                for (String parte : Textos.normalizar(nome).split(" ")) {
                    if (parte.length() >= 3 && palavrasDoTexto.contains(parte)) {
                        citadas.add(nome);
                        break;
                    }
                }
            }
        } catch (RuntimeException e) {
            // sem a lista de nomes, anota só as palavras
        }
        return citadas;
    }

    private static String maisFrequentes(List<String> palavras, int limite) {
        Map<String, Long> contagem = palavras.stream().collect(Collectors.groupingBy(p -> p, Collectors.counting()));
        return contagem.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(limite)
                .map(e -> e.getKey() + " (" + e.getValue() + ")")
                .collect(Collectors.joining(", "));
    }
}
