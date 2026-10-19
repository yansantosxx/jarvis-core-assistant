package com.jarvis.domain.impedimento;

import com.jarvis.domain.memoria.FiltroDeSegredos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Caderno dos impedimentos: cada vez que o Jarvis não consegue fazer algo (ferramenta que recusou,
 * cérebro fora do ar...) ele anota o que houve, em disco, para o usuário ver o que falta e
 * evoluir o Jarvis. Nunca derruba quem o chama.
 */
public class RegistroDeImpedimentos {

    private static final Logger log = LoggerFactory.getLogger(RegistroDeImpedimentos.class);

    public static final int MAXIMO = 200;
    private static final int TAMANHO_DO_PEDIDO = 100;
    private static final DateTimeFormatter QUANDO = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final ImpedimentoRepository repository;
    private final Clock clock;
    private List<Impedimento> lista;

    private com.jarvis.domain.aprendizado.Aprendizado aprendizado = com.jarvis.domain.aprendizado.Aprendizado.NENHUM;

    public void usarAprendizado(com.jarvis.domain.aprendizado.Aprendizado aprendizado) {
        this.aprendizado = aprendizado;
    }

    public RegistroDeImpedimentos(ImpedimentoRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public synchronized void registrar(String onde, String pedido, String motivo, String proximoPasso) {
        try {
            List<Impedimento> nova = new ArrayList<>(carregada());
            nova.add(new Impedimento(Instant.now(clock), onde, aparar(pedido), motivo == null ? "" : motivo,
                    proximoPasso == null ? "" : proximoPasso));
            if (nova.size() > MAXIMO) {
                nova = new ArrayList<>(nova.subList(nova.size() - MAXIMO, nova.size()));
            }
            repository.salvar(nova);
            lista = nova;
            aprendizado.ocorreu(com.jarvis.domain.aprendizado.Evento.FALHA);
        } catch (RuntimeException e) {
            log.warn("Não consegui anotar o impedimento: {}", e.getMessage());
        }
    }

    public synchronized List<Impedimento> recentes(int quantos) {
        List<Impedimento> todos = carregada();
        return List.copyOf(todos.subList(Math.max(0, todos.size() - quantos), todos.size()));
    }

    /** Texto para o usuário: os últimos impedimentos, do mais novo para o mais antigo. */
    public synchronized String resumo(int quantos) {
        List<Impedimento> ultimos = new ArrayList<>(recentes(quantos));
        if (ultimos.isEmpty()) {
            return "Não tenho nenhum impedimento anotado. Tudo o que você pediu até agora, ou deu certo, ou eu expliquei na hora o que faltava.";
        }
        java.util.Collections.reverse(ultimos);
        ZoneId zona = clock.getZone();
        return "Últimos impedimentos (do mais novo para o mais antigo):\n" + ultimos.stream()
                .map(i -> "- " + QUANDO.format(i.quando().atZone(zona)) + ", " + i.onde()
                        + (i.pedido().isEmpty() ? "" : " (pedido: \"" + i.pedido() + "\")")
                        + ": " + i.motivo() + (i.proximoPasso().isEmpty() ? "" : (i.motivo().matches(".*[.!?]$") ? " " : ". ") + "Para resolver: " + i.proximoPasso()))
                .collect(Collectors.joining("\n"));
    }

    private List<Impedimento> carregada() {
        if (lista == null) {
            lista = new ArrayList<>(repository.listar());
        }
        return lista;
    }

    private static String aparar(String pedido) {
        if (pedido == null || pedido.isBlank() || FiltroDeSegredos.contemSegredo(pedido)) {
            return "";
        }
        String limpo = pedido.strip().replaceAll("\\s+", " ");
        return limpo.length() <= TAMANHO_DO_PEDIDO ? limpo : limpo.substring(0, TAMANHO_DO_PEDIDO - 1) + "…";
    }
}
