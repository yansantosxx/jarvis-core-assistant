package com.jarvis.application.service;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.ambiente.EscutaAmbienteService;
import com.jarvis.domain.texto.Textos;
import com.jarvis.domain.voice.FalhaDeVozException;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;

/**
 * Comandos de controle do próprio Jarvis que valem por voz ou texto e NÃO passam pelo modelo de
 * linguagem: resposta instantânea e sem risco de o modelo escolher a ferramenta errada. Por
 * enquanto, ligar, desligar e consultar a escuta ambiente.
 *
 * <p>Só reage a frases curtas (até 8 palavras) que citam a escuta ou o ambiente e têm um verbo de
 * comando, para não confundir com conversa comum.
 */
public class ComandosRapidos {

    private static final int MAXIMO_DE_PALAVRAS = 8;
    private static final Set<String> LIGAR = Set.of("ligar", "liga", "ligue", "ative", "ativar", "ativa",
            "inicie", "iniciar", "comece", "comecar", "habilite", "habilitar", "abra");
    private static final Set<String> DESLIGAR = Set.of("desligar", "desliga", "desligue", "desative", "desativar",
            "desativa", "pare", "parar", "encerre", "encerrar", "interrompa", "interromper", "cancele", "cancelar");
    private static final Set<String> CONSULTAR = Set.of("status", "estado", "esta", "ligada", "desligada", "ativa", "ativada");
    private static final Set<String> ASSUNTO = Set.of("escuta");

    private final EscutaAmbienteService escuta;

    public ComandosRapidos(EscutaAmbienteService escuta) {
        this.escuta = escuta;
    }

    /** @return a resposta, se a mensagem era um comando; vazio se deve seguir para o modelo */
    public Optional<String> interpretar(String mensagem) {
        String[] palavras = Textos.normalizar(mensagem).split(" ");
        if (palavras.length == 0 || palavras.length > MAXIMO_DE_PALAVRAS || Arrays.stream(palavras).noneMatch(ASSUNTO::contains)) {
            return Optional.empty();
        }
        Set<String> conjunto = Set.of(palavras);
        boolean desligar = conjunto.stream().anyMatch(DESLIGAR::contains);
        boolean ligar = conjunto.stream().anyMatch(LIGAR::contains);
        boolean consultar = conjunto.stream().anyMatch(CONSULTAR::contains);
        try {
            if (desligar) {
                return Optional.of(escuta.desligar());
            }
            if (ligar) {
                return Optional.of(escuta.ligar());
            }
            if (consultar) {
                return Optional.of(escuta.status());
            }
        } catch (RegraDeNegocioException | FalhaDeVozException e) {
            return Optional.of("Não consegui: " + e.getMessage());
        }
        return Optional.empty();
    }
}
