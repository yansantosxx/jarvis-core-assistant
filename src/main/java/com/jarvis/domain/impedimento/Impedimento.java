package com.jarvis.domain.impedimento;

import java.time.Instant;

/**
 * Algo que o Jarvis não conseguiu fazer: onde aconteceu, o que o usuário pediu (trecho curto,
 * sem segredos), o motivo e o que fazer. É o registro para o usuário evoluir o Jarvis.
 */
public record Impedimento(Instant quando, String onde, String pedido, String motivo, String proximoPasso) {
}
