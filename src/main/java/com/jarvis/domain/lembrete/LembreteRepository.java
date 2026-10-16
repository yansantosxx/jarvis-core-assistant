package com.jarvis.domain.lembrete;

import java.util.List;

public interface LembreteRepository {

    List<Lembrete> listar();

    void salvar(List<Lembrete> lembretes);
}
