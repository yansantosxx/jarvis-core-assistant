package com.jarvis.infrastructure.voice;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.texto.Textos;
import com.jarvis.domain.voice.CatalogoDeVozes;
import com.jarvis.domain.voice.PreferenciaDeVoz;
import com.jarvis.infrastructure.voice.windows.VozesDoWindows;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Junta as vozes do Piper (masculinas, em arquivo) e as do Windows (inclui femininas) numa lista só. */
public class CatalogoCombinado implements CatalogoDeVozes {

    private final CatalogoDeVozes piper;
    private final VozesDoWindows windows;
    private final PreferenciaDeVoz preferencia;

    public CatalogoCombinado(CatalogoDeVozes piper, VozesDoWindows windows, PreferenciaDeVoz preferencia) {
        this.piper = piper;
        this.windows = windows;
        this.preferencia = preferencia;
    }

    @Override
    public List<VozLocal> listar() {
        List<VozLocal> todas = new ArrayList<>(piper.listar());
        todas.addAll(windows.listar());
        return todas;
    }

    @Override
    public Optional<VozLocal> atual() {
        Optional<VozLocal> doWindows = vozDoWindowsEscolhida();
        return doWindows.isPresent() ? doWindows : piper.atual();
    }

    /** A voz do Windows escolhida, se for ela que deve falar agora (e ainda estiver instalada). */
    public Optional<VozLocal> vozDoWindowsEscolhida() {
        Optional<String> id = preferencia.ler().filter(i -> i.startsWith(VozesDoWindows.PREFIXO));
        if (id.isEmpty()) {
            return Optional.empty();
        }
        return windows.listar().stream().filter(v -> v.id().equals(id.get())).findFirst();
    }

    @Override
    public VozLocal escolher(String referencia) {
        String busca = Textos.normalizar(referencia);
        List<VozLocal> doWindows = windows.listar();
        Optional<VozLocal> pedida = busca.isEmpty() ? Optional.empty() : doWindows.stream()
                .filter(v -> Textos.normalizar(v.id()).equals(busca) || Textos.normalizar(v.nome()).contains(busca)
                        || Textos.normalizar(v.id()).contains(busca))
                .findFirst();
        // o nome do Piper vence quando o mesmo nome existe nos dois (ex.: ninguém tem "Maria" no Piper)
        try {
            VozLocal escolhida = piper.escolher(referencia);
            return escolhida;
        } catch (RegraDeNegocioException naoEhDoPiper) {
            if (pedida.isPresent()) {
                preferencia.gravar(pedida.get().id());
                return pedida.get();
            }
            throw new RegraDeNegocioException("Não tenho a voz \"" + referencia + "\". Tenho: "
                    + String.join(", ", listar().stream().map(VozLocal::nome).toList()) + ".");
        }
    }
}
