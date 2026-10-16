package com.jarvis.infrastructure.persistence.json.dto;

import com.jarvis.domain.conhecimento.Trecho;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Formato do trecho no arquivo JSON: os vetores viram bytes (base64 no JSON) para o arquivo não inchar. */
public record TrechoJsonDto(String fonte, String hash, int indice, String texto, byte[] lexico, byte[] semantico) {

    public static TrechoJsonDto fromDomain(Trecho t) {
        return new TrechoJsonDto(t.fonte(), t.hashDaFonte(), t.indice(), t.texto(),
                paraBytes(t.lexico()), t.semantico() == null ? null : paraBytes(t.semantico()));
    }

    public Trecho toDomain() {
        return new Trecho(fonte, hash, indice, texto, paraVetor(lexico), semantico == null ? null : paraVetor(semantico));
    }

    static byte[] paraBytes(float[] vetor) {
        ByteBuffer buffer = ByteBuffer.allocate(vetor.length * Float.BYTES).order(ByteOrder.LITTLE_ENDIAN);
        for (float v : vetor) {
            buffer.putFloat(v);
        }
        return buffer.array();
    }

    static float[] paraVetor(byte[] bytes) {
        ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        float[] vetor = new float[bytes.length / Float.BYTES];
        for (int i = 0; i < vetor.length; i++) {
            vetor[i] = buffer.getFloat();
        }
        return vetor;
    }
}
