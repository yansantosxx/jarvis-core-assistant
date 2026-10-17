package com.jarvis.application.ui;

import com.jarvis.application.dto.MensagemChatDto.Remetente;
import javafx.geometry.Pos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BolhasDeChatTest {

    @Test
    void cadaRemetenteTemSuaClasseDeEstilo() {
        assertEquals("bolha-voce", BolhasDeChat.classeDe(Remetente.VOCE));
        assertEquals("bolha-jarvis", BolhasDeChat.classeDe(Remetente.JARVIS));
        assertEquals("bolha-sistema", BolhasDeChat.classeDe(Remetente.SISTEMA));
    }

    @Test
    void vocePelaDireitaJarvisPelaEsquerdaESistemaAoCentro() {
        assertEquals(Pos.CENTER_RIGHT, BolhasDeChat.alinhamentoDe(Remetente.VOCE));
        assertEquals(Pos.CENTER_LEFT, BolhasDeChat.alinhamentoDe(Remetente.JARVIS));
        assertEquals(Pos.CENTER, BolhasDeChat.alinhamentoDe(Remetente.SISTEMA));
    }
}
