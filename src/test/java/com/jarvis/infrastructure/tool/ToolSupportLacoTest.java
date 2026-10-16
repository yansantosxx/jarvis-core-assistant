package com.jarvis.infrastructure.tool;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.general.TurnoDeConversa;
import com.jarvis.domain.impedimento.ExplicadorDeFalhas;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ToolSupportLacoTest {

    @Test
    void repeticaoDaMesmaFerramentaEhCortadaComOrdemClaraENovaMensagemZera() {
        TurnoDeConversa.reiniciar();
        String ultima = "";
        for (int i = 0; i < ToolSupport.LIMITE_POR_FERRAMENTA + 1; i++) {
            ultima = ToolSupport.executar("identificarVoz", () -> {
                throw new RegraDeNegocioException("Não ouvi 'voz a'");
            });
            if (i < ToolSupport.LIMITE_POR_FERRAMENTA) {
                assertTrue(ultima.contains("Não ouvi 'voz a'") && ultima.contains("Não repita"), ultima);
            }
        }

        assertTrue(ultima.startsWith("PARE"), ultima);
        TurnoDeConversa.reiniciar();
        assertFalse(ToolSupport.executar("identificarVoz", () -> "ok").startsWith("PARE"));
        TurnoDeConversa.encerrar();
    }

    @Test
    void ferramentasDiferentesTambemTemUmTotalMaximo() {
        TurnoDeConversa.reiniciar();
        String ultima = "";
        for (int i = 0; i < ToolSupport.LIMITE_TOTAL + 1; i++) {
            final int n = i;
            ultima = ToolSupport.executar("ferramenta" + n, () -> "ok");
        }

        assertTrue(ultima.startsWith("PARE"), ultima);
        TurnoDeConversa.encerrar();
    }

    @Test
    void laçoDeFerramentasViraExplicacaoEmVezDeErroCru() {
        ExplicadorDeFalhas.Explicacao e = ExplicadorDeFalhas.explicar(new RuntimeException(
                "Something is wrong, exceeded 100 tool calling round trips (maxToolCallingRoundTrips)"));

        assertTrue(e.texto().contains("laço"), e.texto());
    }
}
