package com.jarvis.domain.lembrete;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

class RecorrenciaTest {

    @Test
    void interpretaTextosEmPortugues() {
        Assertions.assertEquals(Recorrencia.NENHUMA, Recorrencia.de(null));
        Assertions.assertEquals(Recorrencia.DIARIA, Recorrencia.de("Diária"));
        Assertions.assertEquals(Recorrencia.DIAS_UTEIS, Recorrencia.de("dias úteis"));
        Assertions.assertEquals(Recorrencia.SEMANAL, Recorrencia.de("toda semana"));
        Assertions.assertEquals(Recorrencia.MENSAL, Recorrencia.de("mensal"));
        Assertions.assertThrows(IllegalArgumentException.class, () -> Recorrencia.de("de vez em quando"));
    }

    @Test
    void diasUteisPulamOFimDeSemana() {
        LocalDateTime sexta = LocalDateTime.of(2026, 10, 16, 9, 0);

        Assertions.assertEquals(LocalDateTime.of(2026, 10, 19, 9, 0), Recorrencia.DIAS_UTEIS.proxima(sexta, sexta));
        Assertions.assertEquals(LocalDateTime.of(2026, 11, 16, 9, 0), Recorrencia.MENSAL.proxima(sexta, sexta));
    }

    @Test
    void recuperaVariasOcorrenciasPerdidasDeUmaVez() {
        LocalDateTime base = LocalDateTime.of(2026, 10, 1, 9, 0);
        LocalDateTime agora = LocalDateTime.of(2026, 10, 16, 12, 0);

        Assertions.assertEquals(LocalDateTime.of(2026, 10, 17, 9, 0), Recorrencia.DIARIA.proxima(base, agora));
    }
}
