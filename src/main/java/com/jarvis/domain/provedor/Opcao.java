package com.jarvis.domain.provedor;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Uma lâmpada: um provedor possível para uma peça. A instância real só é criada quando a
 * lâmpada é usada pela primeira vez (fábrica preguiçosa), então opções que exigem chave de
 * API não atrapalham a abertura do app.
 *
 * @param id          identificador estável (ex.: {@code ollama})
 * @param rotulo      nome mostrado na interface
 * @param descricao   detalhe curto (modelo, endereço...)
 * @param gratuitoLocal {@code true} para opções gratuitas que rodam na máquina do usuário
 */
public final class Opcao<T> {

    private final String id;
    private final String rotulo;
    private final String descricao;
    private final boolean gratuitoLocal;
    private final Supplier<T> fabrica;
    private final Supplier<Disponibilidade> verificador;
    private volatile T instancia;

    public Opcao(String id, String rotulo, String descricao, boolean gratuitoLocal,
                 Supplier<T> fabrica, Supplier<Disponibilidade> verificador) {
        this.id = Objects.requireNonNull(id, "id");
        this.rotulo = Objects.requireNonNull(rotulo, "rotulo");
        this.descricao = Objects.requireNonNull(descricao, "descricao");
        this.gratuitoLocal = gratuitoLocal;
        this.fabrica = Objects.requireNonNull(fabrica, "fabrica");
        this.verificador = Objects.requireNonNull(verificador, "verificador");
    }

    public String id() {
        return id;
    }

    public String rotulo() {
        return rotulo;
    }

    public String descricao() {
        return descricao;
    }

    public boolean gratuitoLocal() {
        return gratuitoLocal;
    }

    /** Pode fazer chamadas de rede: não chame na thread da interface. */
    public Disponibilidade verificar() {
        try {
            Disponibilidade resultado = verificador.get();
            return resultado == null ? Disponibilidade.indisponivel("Sem resposta da verificação.") : resultado;
        } catch (RuntimeException e) {
            return Disponibilidade.indisponivel(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    /** Cria a instância na primeira chamada e reaproveita nas seguintes. */
    public T instancia() {
        T atual = instancia;
        if (atual == null) {
            synchronized (this) {
                atual = instancia;
                if (atual == null) {
                    atual = Objects.requireNonNull(fabrica.get(), "fábrica devolveu null para " + id);
                    instancia = atual;
                }
            }
        }
        return atual;
    }
}
