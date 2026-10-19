package com.jarvis.infrastructure.tool;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.general.TurnoDeConversa;
import com.jarvis.domain.github.FalhaGitHubException;
import com.jarvis.domain.impedimento.RegistroDeImpedimentos;
import com.jarvis.domain.seguranca.PorteiroDeConteudoExterno;
import com.jarvis.domain.voice.FalhaDeVozException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.DateTimeException;
import java.util.function.Supplier;

/**
 * Executa o corpo de uma ferramenta convertendo exceções em texto para o General Jarvis.
 * Assim um erro (ID inexistente, token ausente, horário em conflito...) vira uma resposta que o
 * modelo consegue explicar ao usuário, em vez de derrubar a conversa.
 */
public final class ToolSupport {

    private static final Logger log = LoggerFactory.getLogger(ToolSupport.class);

    private static volatile RegistroDeImpedimentos impedimentos;

    /** Máximo de vezes que a MESMA ferramenta roda numa mesma mensagem do usuário. */
    static final int LIMITE_POR_FERRAMENTA = 4;
    /** Máximo de ferramentas rodando numa mesma mensagem do usuário. */
    static final int LIMITE_TOTAL = 12;

    private ToolSupport() {
    }

    /** Modelos pequenos às vezes ficam repetindo a mesma ferramenta para sempre; aqui isso é cortado com uma ordem clara. */
    private static String limiteExcedido(String ferramenta) {
        TurnoDeConversa.Contagem c = TurnoDeConversa.registrar(ferramenta);
        int dela = c.daFerramenta();
        int total = c.total();
        if (dela > LIMITE_POR_FERRAMENTA || total > LIMITE_TOTAL) {
            log.warn("Ferramenta {} chamada {} vezes nesta mensagem ({} no total): cortando o laço", ferramenta, dela, total);
            anotar(ferramenta, "o modelo repetiu a ferramenta " + dela + " vezes na mesma mensagem");
            return "PARE. Você já chamou ferramentas demais nesta mensagem sem resolver. Não chame mais nenhuma ferramenta. "
                    + "Responda agora ao usuário dizendo o que tentou, o que não funcionou e o que ele pode fazer.";
        }
        return null;
    }

    /** Liga o caderno de impedimentos: toda recusa ou falha de ferramenta passa a ser anotada. */
    public static void registrarImpedimentosEm(RegistroDeImpedimentos registro) {
        impedimentos = registro;
    }

    private static void anotar(String ferramenta, String motivo) {
        RegistroDeImpedimentos registro = impedimentos;
        if (registro != null) {
            registro.registrar("ferramenta " + ferramenta, null, motivo, "");
        }
    }

    static String executar(String ferramenta, Supplier<String> acao) {
        String corte = limiteExcedido(ferramenta);
        if (corte != null) {
            return corte;
        }
        String barrada = PorteiroDeConteudoExterno.barrar(ferramenta);
        if (barrada != null) {
            log.warn("Porteiro trancou a ferramenta {}: a mensagem leu conteúdo de fora", ferramenta);
            anotar(ferramenta, "trancada pelo porteiro: a mensagem leu conteúdo de fora");
            return barrada;
        }
        try {
            String resultado = acao.get();
            PorteiroDeConteudoExterno.depoisDe(ferramenta);
            return resultado;
        } catch (RegraDeNegocioException | IllegalArgumentException | DateTimeException
                 | FalhaGitHubException | FalhaDeVozException e) {
            log.warn("Ferramenta {} recusou o pedido: {}", ferramenta, e.getMessage());
            anotar(ferramenta, e.getMessage());
            return "Não foi possível concluir: " + e.getMessage()
                    + " (Não repita a mesma chamada com os mesmos dados; explique isso ao usuário.)";
        } catch (RuntimeException e) {
            log.error("Falha inesperada na ferramenta {}", ferramenta, e);
            anotar(ferramenta, "erro inesperado: " + e.getMessage());
            return "Erro inesperado ao executar " + ferramenta + ": " + e.getMessage();
        }
    }
}
