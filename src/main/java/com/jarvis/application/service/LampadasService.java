package com.jarvis.application.service;

import com.jarvis.application.dto.OpcaoDto;
import com.jarvis.application.dto.PecaDto;
import com.jarvis.domain.provedor.Disponibilidade;
import com.jarvis.domain.provedor.Opcao;
import com.jarvis.domain.provedor.Peca;
import com.jarvis.domain.provedor.SeletorDeProvedor;
import com.jarvis.domain.voice.SpeechToText;
import com.jarvis.domain.voice.TextToSpeech;
import dev.langchain4j.model.chat.ChatModel;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Painel de lâmpadas: lista o que cada peça oferece (e se dá para acender agora) e troca a
 * lâmpada acesa. Os métodos fazem verificações de rede/disco: chame fora da thread da interface.
 */
@Service
public class LampadasService {

    private final Map<Peca, SeletorDeProvedor<?>> seletores = new EnumMap<>(Peca.class);

    public LampadasService(SeletorDeProvedor<ChatModel> cerebro, SeletorDeProvedor<SpeechToText> ouvido,
                           SeletorDeProvedor<TextToSpeech> voz) {
        seletores.put(Peca.CEREBRO, cerebro);
        seletores.put(Peca.OUVIDO, ouvido);
        seletores.put(Peca.VOZ, voz);
    }

    /** Estado completo do painel, verificando a disponibilidade de cada lâmpada. */
    public List<PecaDto> painel() {
        List<PecaDto> pecas = new ArrayList<>();
        for (Peca peca : Peca.values()) {
            pecas.add(descrever(seletores.get(peca)));
        }
        return pecas;
    }

    /**
     * Acende a lâmpada pedida.
     *
     * @throws com.jarvis.domain.RegraDeNegocioException se ela estiver indisponível (a atual continua acesa)
     */
    public PecaDto selecionar(Peca peca, String idDaOpcao) {
        SeletorDeProvedor<?> seletor = seletores.get(peca);
        seletor.selecionar(idDaOpcao);
        return descrever(seletor);
    }

    /** Rótulo da lâmpada acesa de cada peça, sem fazer verificação. */
    public Map<Peca, String> acesas() {
        Map<Peca, String> acesas = new EnumMap<>(Peca.class);
        seletores.forEach((peca, seletor) -> acesas.put(peca, seletor.ativo().rotulo()));
        return acesas;
    }

    private static <T> PecaDto descrever(SeletorDeProvedor<T> seletor) {
        String ativa = seletor.ativo().id();
        List<OpcaoDto> opcoes = new ArrayList<>();
        for (Opcao<T> opcao : seletor.listar()) {
            Disponibilidade situacao = opcao.verificar();
            opcoes.add(new OpcaoDto(opcao.id(), opcao.rotulo(), opcao.descricao(), opcao.gratuitoLocal(),
                    opcao.id().equals(ativa), situacao.disponivel(), situacao.motivo()));
        }
        return new PecaDto(seletor.peca(), opcoes);
    }
}
