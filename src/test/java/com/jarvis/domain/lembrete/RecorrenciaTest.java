package com.jarvis.domain.lembrete;

import java.time.LocalDateTime;

class RecorrenciaTest {

    @org.junit.jupiter.api.Test
    void interpretaTextosEmPortugues() {
        org.junit.jupiter.api.Assertions.assertEquals(Recorrencia.NENHUMA, Recorrencia.de(null));
        org.junit.jupiter.api.Assertions.assertEquals(Recorrencia.DIARIA, Recorrencia.de("Diária"));
        org.junit.jupiter.api.Assertions.assertEquals(Recorrencia.DIAS_UTEIS, Recorrencia.de("dias úteis"));
        org.junit.jupiter.api.Assertions.assertEquals(Recorrencia.SEMANAL, Recorrencia.de("toda semana"));
        org.junit.jupiter.api.Assertions.assertEquals(Recorrencia.MENSAL, Recorrencia.de("mensal"));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> Recorrencia.de("de vez em quando"));
    }

    @org.junit.jupiter.api.Test
    void diasUteisPulamOFimDeSemana() {
        LocalDateTime sexta = LocalDateTime.of(2026, 10, 16, 9, 0);

        org.junit.jupiter.api.Assertions.assertEquals(LocalDateTime.of(2026, 10, 19, 9, 0), Recorrencia.DIAS_UTEIS.proxima(sexta, sexta));
        org.junit.jupiter.api.Assertions.assertEquals(LocalDateTime.of(2026, 11, 16, 9, 0), Recorrencia.MENSAL.proxima(sexta, sexta));
    }

    @org.junit.jupiter.api.Test
    void recuperaVariasOcorrenciasPerdidasDeUmaVez() {
        LocalDateTime base = LocalDateTime.of(2026, 10, 1, 9, 0);
        LocalDateTime agora = LocalDateTime.of(2026, 10, 16, 12, 0);

        org.junit.jupiter.api.Assertions.assertEquals(LocalDateTime.of(2026, 10, 17, 9, 0), Recorrencia.DIARIA.proxima(base, agora));
    }
}
