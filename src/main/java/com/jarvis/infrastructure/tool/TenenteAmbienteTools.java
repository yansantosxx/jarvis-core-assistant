package com.jarvis.infrastructure.tool;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.ambiente.EscutaAmbienteService;
import com.jarvis.domain.privacidade.PoliticaDePrivacidade;
import com.jarvis.domain.texto.Textos;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import static com.jarvis.infrastructure.tool.ToolSupport.executar;

/**
 * Tenente Ambiente: liga a escuta ambiente, relaciona vozes desconhecidas a pessoas e conta o que
 * os ciclos do dia a dia mostram.
 */
@Component
public class TenenteAmbienteTools {

    private final EscutaAmbienteService escuta;
    private final PoliticaDePrivacidade privacidade;

    public TenenteAmbienteTools(EscutaAmbienteService escuta, PoliticaDePrivacidade privacidade) {
        this.escuta = escuta;
        this.privacidade = privacidade;
    }

    @Tool("Liga, desliga ou mostra o estado da escuta ambiente (microfone aberto para entender quando há outras pessoas por perto). "
            + "Só ligue se o usuário pedir. Só funciona com o ouvido local.")
    public String controlarEscutaAmbiente(@P("ligar, desligar ou status") String acao) {
        return executar("controlarEscutaAmbiente", () -> switch (Textos.normalizar(acao)) {
            case "ligar" -> escuta.ligar();
            case "desligar" -> escuta.desligar();
            case "status" -> escuta.status();
            default -> throw new RegraDeNegocioException("A ação deve ser ligar, desligar ou status.");
        });
    }

    @Tool("Diz quem era uma voz captada pela escuta ambiente (ex.: 'voz a'), registrando as conversas dela como interações com a pessoa. "
            + "Se não for uma pessoa (TV, rádio), use 'ignorar' em quem. Use quando o usuário responder 'quem era?'.")
    public String identificarVoz(
            @P("A voz, como aparece na pergunta. Ex.: 'voz a'") String voz,
            @P("Nome da pessoa, ou 'ignorar'") String quem) {
        return executar("identificarVoz", () -> escuta.identificarVoz(voz, quem));
    }

    @Tool("Resume os ciclos do dia a dia do usuário captados pela escuta ambiente: em que horários há outras pessoas por perto "
            + "e quando ele costuma falar. Use para entender rotina e escolher bons momentos.")
    public String consultarRotinas() {
        return executar("consultarRotinas", () ->
                privacidade.dadosDePessoasPodemIrParaOCerebro() ? escuta.resumoDeRotinas() : privacidade.motivoDaRecusa());
    }
}
