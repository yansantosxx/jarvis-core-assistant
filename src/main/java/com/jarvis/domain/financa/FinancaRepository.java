package com.jarvis.domain.financa;

public interface FinancaRepository {

    EstadoDasFinancas carregar();

    void salvar(EstadoDasFinancas estado);
}
