package com.jarvis.application.service;

import com.jarvis.domain.ambiente.EscutaAmbienteService;
import com.jarvis.domain.pessoa.Indagador;
import com.jarvis.domain.pessoa.Pergunta;
import com.jarvis.domain.pessoa.PessoaService;
import com.jarvis.domain.privacidade.PoliticaDePrivacidade;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Monta, a cada mensagem, o que o General precisa saber sobre as pessoas ao redor do usuário,
 * os ciclos do dia a dia e o que vale perguntar. Respeita a política de privacidade: com o
 * cérebro na nuvem, nomes, arquétipos e rotinas ficam de fora. Nunca derruba a conversa.
 */
@Service
public class ContextoPessoalService {

    private static final Logger log = LoggerFactory.getLogger(ContextoPessoalService.class);

    /** O que entra no prompt. */
    public record ContextoPessoal(String pessoas, String rotinas, String perguntas) {
    }

    private final PessoaService pessoas;
    private final EscutaAmbienteService escuta;
    private final Indagador indagador;
    private final PoliticaDePrivacidade politica;
    private final LimitesDoContextoPessoal limites;

    public ContextoPessoalService(PessoaService pessoas, EscutaAmbienteService escuta, Indagador indagador,
                                  PoliticaDePrivacidade politica, LimitesDoContextoPessoal limites) {
        this.pessoas = pessoas;
        this.escuta = escuta;
        this.indagador = indagador;
        this.politica = politica;
        this.limites = limites;
    }

    /** O nome do dono, quando ele já se apresentou. */
    public Optional<String> nomeDoDono() {
        return pessoas.nomeDoProtagonista();
    }

    public void definirNomeDoDono(String nome) {
        pessoas.definirNomeDoProtagonista(nome);
    }

    public ContextoPessoal montar() {
        try {
            boolean aberto = politica.dadosDePessoasPodemIrParaOCerebro();
            List<Pergunta> candidatas = new ArrayList<>();
            for (Pergunta p : pessoas.perguntas()) {
                // sem acesso, só perguntas que não citam ninguém
                if (aberto || p.chave().startsWith("protagonista:")) {
                    candidatas.add(p);
                }
            }
            candidatas.addAll(escuta.perguntas(aberto));
            List<Pergunta> liberadas = indagador.proximas(candidatas, limites.perguntasPorVez());
            String perguntas = liberadas.isEmpty() ? "(nenhuma)"
                    : liberadas.stream().map(p -> "- " + p.texto()).reduce((a, b) -> a + "\n" + b).orElse("(nenhuma)");
            if (!aberto) {
                String oculto = "(oculto: " + politica.motivoDaRecusa() + ")";
                return new ContextoPessoal(oculto, oculto, perguntas);
            }
            return new ContextoPessoal(pessoas.panorama(limites.caracteresDePessoas()), escuta.resumoDeRotinas(), perguntas);
        } catch (RuntimeException e) {
            log.warn("Não consegui montar o contexto pessoal; seguindo sem ele: {}", e.getMessage());
            return new ContextoPessoal("(indisponível)", "(indisponível)", "(nenhuma)");
        }
    }
}
