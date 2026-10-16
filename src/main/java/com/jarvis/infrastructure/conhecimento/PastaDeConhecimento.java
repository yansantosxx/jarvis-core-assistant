package com.jarvis.infrastructure.conhecimento;

import java.nio.file.Path;

/** A pasta (configurada) onde ficam os documentos do usuário. */
public record PastaDeConhecimento(Path caminho) {
}
