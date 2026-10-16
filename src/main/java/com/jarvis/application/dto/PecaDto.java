package com.jarvis.application.dto;

import com.jarvis.domain.provedor.Peca;

import java.util.List;

/** Um interruptor (peça) com suas lâmpadas. */
public record PecaDto(Peca peca, List<OpcaoDto> opcoes) {
}
