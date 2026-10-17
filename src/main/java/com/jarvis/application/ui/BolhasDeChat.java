package com.jarvis.application.ui;

import com.jarvis.application.dto.MensagemChatDto;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;

/**
 * Monta os balões arredondados do chat: o do usuário à direita, o do Jarvis à esquerda e os avisos
 * do sistema centralizados e discretos. As cores ficam no jarvis.css (classes bolha-*).
 */
final class BolhasDeChat {

    static final double LARGURA_MAXIMA = 560;
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private BolhasDeChat() {
    }

    static HBox criar(MensagemChatDto mensagem) {
        Label texto = new Label(mensagem.texto());
        texto.setWrapText(true);
        texto.setMaxWidth(LARGURA_MAXIMA);
        texto.getStyleClass().add("bolha-texto");

        Label hora = new Label(mensagem.hora().format(HORA));
        hora.getStyleClass().add("bolha-hora");

        VBox bolha = new VBox(3);
        bolha.getStyleClass().add("bolha");
        bolha.getStyleClass().add(classeDe(mensagem.remetente()));
        bolha.getChildren().add(texto);
        if (mensagem.remetente() != MensagemChatDto.Remetente.SISTEMA) {
            bolha.getChildren().add(hora);
        }

        HBox linha = new HBox();
        linha.setAlignment(alinhamentoDe(mensagem.remetente()));
        linha.getChildren().add(bolha);
        return linha;
    }

    static String classeDe(MensagemChatDto.Remetente remetente) {
        return switch (remetente) {
            case VOCE -> "bolha-voce";
            case JARVIS -> "bolha-jarvis";
            case SISTEMA -> "bolha-sistema";
        };
    }

    static Pos alinhamentoDe(MensagemChatDto.Remetente remetente) {
        return switch (remetente) {
            case VOCE -> Pos.CENTER_RIGHT;
            case JARVIS -> Pos.CENTER_LEFT;
            case SISTEMA -> Pos.CENTER;
        };
    }
}
