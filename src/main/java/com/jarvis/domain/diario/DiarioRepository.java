package com.jarvis.domain.diario;

import java.util.List;

/** Guarda o diário em disco (arquivo), para sobreviver ao fechamento do Jarvis. */
public interface DiarioRepository {

    List<Anotacao> listar();

    void salvar(List<Anotacao> anotacoes);
}
