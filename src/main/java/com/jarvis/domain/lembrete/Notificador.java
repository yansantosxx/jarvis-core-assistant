package com.jarvis.domain.lembrete;

/** Entrega um aviso ao usuário (na interface, e por voz quando der). Nunca lança exceção. */
public interface Notificador {

    void avisar(String texto);
}
