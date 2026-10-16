package com.jarvis.domain.impedimento;

import java.util.List;

public interface ImpedimentoRepository {

    List<Impedimento> listar();

    void salvar(List<Impedimento> impedimentos);
}
