package com.jarvis.domain.general;

/**
 * O General do modo "pensa com calma": o mesmo Jarvis (memória e ferramentas), com um modelo maior e o raciocínio
 * ligado, usado só na mensagem que pede isso. {@code fabrica} é nula quando o cérebro ativo não é o Ollama.
 */
public record FabricaProfunda(FabricaDeGenerais fabrica, String modelo) {

    public boolean disponivel() {
        return fabrica != null;
    }
}
