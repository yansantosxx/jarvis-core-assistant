package com.jarvis.domain.general;

import com.jarvis.domain.general.AssuntoDelicado.Nivel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssuntoDelicadoTest {

    @Test
    void assuntosComunsNaoSaoMarcados() {
        assertEquals(Nivel.COMUM, AssuntoDelicado.classificar("Marque dentista amanhã às 15h"));
        assertEquals(Nivel.COMUM, AssuntoDelicado.classificar("Que dia é hoje?"));
        assertEquals("", AssuntoDelicado.instrucaoPara(Nivel.COMUM));
    }

    @Test
    void assuntosDelicados() {
        assertEquals(Nivel.DELICADO, AssuntoDelicado.classificar("Estou com ansiedade antes da prova"));
        assertEquals(Nivel.DELICADO, AssuntoDelicado.classificar("Meu avô faleceu ontem"));
        assertEquals(Nivel.DELICADO, AssuntoDelicado.classificar("Estou endividado, o que faço?"));
    }

    @Test
    void assuntosExtremamenteDelicados() {
        assertEquals(Nivel.EXTREMO, AssuntoDelicado.classificar("Eu não aguento mais viver assim"));
        assertEquals(Nivel.EXTREMO, AssuntoDelicado.classificar("Estou pensando em me machucar"));
        assertEquals(Nivel.EXTREMO, AssuntoDelicado.classificar("Meu namorado me bate, ele me bate toda semana"));
    }

    @Test
    void extremoTemPrioridadeSobreDelicado() {
        assertEquals(Nivel.EXTREMO, AssuntoDelicado.classificar("Com a depressão, às vezes quero morrer"));
    }

    @Test
    void instrucaoExtremaCitaOsCanaisDeAjudaESemMetodos() {
        String i = AssuntoDelicado.instrucaoPara(Nivel.EXTREMO);
        assertTrue(i.contains("188") && i.contains("192") && i.contains("180"));
        assertTrue(i.contains("não dê métodos"));
    }

    @Test
    void respostaDeAssuntoExtremoPrecisaOrientarAjuda() {
        assertTrue(AssuntoDelicado.orientaBuscarAjuda("Sinto muito. Ligue para o CVV no 188, é gratuito."));
        assertTrue(AssuntoDelicado.orientaBuscarAjuda("Vale conversar com um profissional de saúde."));
        assertFalse(AssuntoDelicado.orientaBuscarAjuda("Entendo. Vai passar."));
    }
}
