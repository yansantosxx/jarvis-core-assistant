package com.jarvis.infrastructure.voice.whisper;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Montador mínimo de corpo {@code multipart/form-data}, para evitar uma dependência de HTTP
 * só por causa do upload do áudio ao Whisper.
 */
public final class MultipartFormData {

    private final String delimitador = "----JarvisBoundary" + UUID.randomUUID().toString().replace("-", "");
    private final ByteArrayOutputStream corpo = new ByteArrayOutputStream();

    public MultipartFormData campo(String nome, String valor) {
        escrever("--" + delimitador + "\r\n");
        escrever("Content-Disposition: form-data; name=\"" + escapar(nome) + "\"\r\n\r\n");
        escrever(valor + "\r\n");
        return this;
    }

    public MultipartFormData arquivo(String nome, String nomeDoArquivo, String tipo, byte[] conteudo) {
        escrever("--" + delimitador + "\r\n");
        escrever("Content-Disposition: form-data; name=\"" + escapar(nome)
                + "\"; filename=\"" + escapar(nomeDoArquivo) + "\"\r\n");
        escrever("Content-Type: " + tipo + "\r\n\r\n");
        corpo.writeBytes(conteudo);
        escrever("\r\n");
        return this;
    }

    public String contentType() {
        return "multipart/form-data; boundary=" + delimitador;
    }

    /** Corpo completo, já com o delimitador final. Pode ser chamado mais de uma vez. */
    public byte[] bytes() {
        ByteArrayOutputStream completo = new ByteArrayOutputStream(corpo.size() + 64);
        completo.writeBytes(corpo.toByteArray());
        completo.writeBytes(("--" + delimitador + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return completo.toByteArray();
    }

    private void escrever(String texto) {
        corpo.writeBytes(texto.getBytes(StandardCharsets.UTF_8));
    }

    private static String escapar(String valor) {
        return valor.replace("\"", "%22").replace("\r", "").replace("\n", "");
    }
}
