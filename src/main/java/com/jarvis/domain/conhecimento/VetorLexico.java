package com.jarvis.domain.conhecimento;

import com.jarvis.domain.texto.Textos;

import java.util.List;

/**
 * Vetor "de palavras": cada palavra (e cada par de palavras seguidas) cai em uma de {@value #DIMENSOES}
 * posições por hash. Não entende sinônimos como um embedding de verdade, mas funciona sem nenhum
 * serviço externo, é determinístico e já resolve a maioria das buscas por termos.
 */
public final class VetorLexico {

    public static final int DIMENSOES = 256;

    private VetorLexico() {
    }

    /** Vetor normalizado (tamanho 1); texto sem palavras úteis dá vetor zerado. */
    public static float[] de(String texto) {
        List<String> palavras = Textos.listaDePalavras(texto);
        float[] vetor = new float[DIMENSOES];
        for (int i = 0; i < palavras.size(); i++) {
            somar(vetor, palavras.get(i), 1f);
            if (i + 1 < palavras.size()) {
                somar(vetor, palavras.get(i) + "_" + palavras.get(i + 1), 0.5f);
            }
        }
        return Similaridade.normalizar(vetor);
    }

    private static void somar(float[] vetor, String atributo, float peso) {
        int hash = atributo.hashCode();
        hash ^= hash >>> 16;
        hash *= 0x85ebca6b;
        hash ^= hash >>> 13;
        int posicao = Math.floorMod(hash, DIMENSOES);
        float sinal = ((hash >>> 8) & 1) == 0 ? 1f : -1f;
        vetor[posicao] += sinal * peso;
    }
}
