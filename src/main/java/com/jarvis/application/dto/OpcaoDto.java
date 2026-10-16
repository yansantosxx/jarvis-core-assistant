package com.jarvis.application.dto;

/** Uma lâmpada como a interface a enxerga. */
public record OpcaoDto(String id, String rotulo, String descricao, boolean gratuitoLocal,
                       boolean ativa, boolean disponivel, String motivo) {
}
