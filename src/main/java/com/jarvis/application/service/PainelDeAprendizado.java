package com.jarvis.application.service;

import com.jarvis.domain.aprendizado.AnaliseDeAprendizado;
import com.jarvis.domain.aprendizado.RegistroDeAprendizado;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/** Junta o registro do que o Jarvis aprendeu, o arquivo de exemplos de treino e o relógio para responder "quanto você está aprendendo?". */
@Component
public class PainelDeAprendizado {

    private final RegistroDeAprendizado registro;
    private final ExemplosDeTreino exemplos;
    private final Clock relogio;

    public PainelDeAprendizado(RegistroDeAprendizado registro, ExemplosDeTreino exemplos, Clock relogio) {
        this.registro = registro;
        this.exemplos = exemplos;
        this.relogio = relogio;
    }

    private AnaliseDeAprendizado analise() {
        return new AnaliseDeAprendizado(registro.todos(), Instant.now(relogio), relogio.getZone());
    }

    public String relatorio(AnaliseDeAprendizado.Janela janela) {
        return analise().relatorio(janela);
    }

    public String valeAPenaContinuar() {
        return analise().valeAPenaContinuar(exemplos.quantos());
    }

    public String visaoGeral() {
        return analise().visaoGeral(exemplos::quantos);
    }
}
