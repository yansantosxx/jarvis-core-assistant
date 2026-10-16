package com.jarvis.domain.provedor;

import com.jarvis.domain.RegraDeNegocioException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * O interruptor de uma peça: guarda as lâmpadas e qual está acesa. Seguro para uso entre
 * threads (a interface troca, o pipeline lê).
 */
public final class SeletorDeProvedor<T> {

    private final Peca peca;
    private final Map<String, Opcao<T>> opcoes = new LinkedHashMap<>();
    private volatile String idAtivo;

    /**
     * @param idInicial lâmpada acesa ao abrir. Não é verificada aqui: se estiver indisponível,
     *                  a primeira chamada falha com o motivo e o usuário pode trocar de lâmpada.
     */
    public SeletorDeProvedor(Peca peca, List<Opcao<T>> opcoes, String idInicial) {
        this.peca = Objects.requireNonNull(peca, "peca");
        if (opcoes == null || opcoes.isEmpty()) {
            throw new IllegalArgumentException("A peça " + peca.rotulo() + " precisa de ao menos uma opção.");
        }
        for (Opcao<T> opcao : opcoes) {
            if (this.opcoes.put(opcao.id(), opcao) != null) {
                throw new IllegalArgumentException("Opção repetida: " + opcao.id());
            }
        }
        if (!this.opcoes.containsKey(idInicial)) {
            throw new IllegalArgumentException("Opção inicial desconhecida para " + peca.rotulo() + ": " + idInicial
                    + ". Opções: " + this.opcoes.keySet());
        }
        this.idAtivo = idInicial;
    }

    public Peca peca() {
        return peca;
    }

    public List<Opcao<T>> listar() {
        return new ArrayList<>(opcoes.values());
    }

    public Opcao<T> ativo() {
        return opcoes.get(idAtivo);
    }

    public T instanciaAtiva() {
        return ativo().instancia();
    }

    /**
     * Acende a lâmpada pedida (e apaga a anterior). Se ela não puder ser usada agora, a troca
     * é recusada e a lâmpada atual continua acesa.
     *
     * @throws RegraDeNegocioException id desconhecido ou opção indisponível (com o motivo)
     */
    public Opcao<T> selecionar(String id) {
        Opcao<T> opcao = opcoes.get(id);
        if (opcao == null) {
            throw new RegraDeNegocioException("Não existe a opção '" + id + "' para " + peca.rotulo() + ".");
        }
        Disponibilidade situacao = opcao.verificar();
        if (!situacao.disponivel()) {
            throw new RegraDeNegocioException(opcao.rotulo() + " indisponível: " + situacao.motivo());
        }
        idAtivo = id;
        return opcao;
    }
}
