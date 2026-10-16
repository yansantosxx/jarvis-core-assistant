package com.jarvis.infrastructure.persistence.json.dto;

import com.jarvis.domain.pessoa.Arquetipo;
import com.jarvis.domain.pessoa.Interacao;
import com.jarvis.domain.pessoa.Papel;
import com.jarvis.domain.pessoa.Pessoa;
import com.jarvis.domain.pessoa.Relacao;
import com.jarvis.domain.pessoa.Tom;

import java.time.Instant;
import java.util.List;

/** Formato da pessoa no arquivo JSON. */
public record PessoaJsonDto(String id, String nome, String relacao, String papel, String arquetipo, String universo,
                            List<String> tracos, List<String> costumes, List<InteracaoJsonDto> interacoes,
                            String criadaEm) {

    public record InteracaoJsonDto(String quando, String resumo, String tom, String origem) {
    }

    public static PessoaJsonDto fromDomain(Pessoa p) {
        return new PessoaJsonDto(p.id(), p.nome(), p.relacao().name(), p.papel().name(), p.arquetipo().name(), p.universo(),
                p.tracos(), p.costumes(),
                p.interacoes().stream()
                        .map(i -> new InteracaoJsonDto(i.quando().toString(), i.resumo(), i.tom().name(), i.origem()))
                        .toList(),
                p.criadaEm().toString());
    }

    public Pessoa toDomain() {
        List<Interacao> lidas = (interacoes == null ? List.<InteracaoJsonDto>of() : interacoes).stream()
                .map(i -> new Interacao(Instant.parse(i.quando()), i.resumo(), Tom.valueOf(i.tom()), i.origem()))
                .toList();
        Relacao r = Relacao.valueOf(relacao);
        // arquivos antigos não tinham papel: quem já estava cadastrado era, no mínimo, coadjuvante
        Papel p = papel == null ? (r == Relacao.PROTAGONISTA ? Papel.PROTAGONISTA : Papel.COADJUVANTE) : Papel.valueOf(papel);
        return new Pessoa(id, nome, r, p, Arquetipo.valueOf(arquetipo), universo,
                tracos, costumes, lidas, Instant.parse(criadaEm));
    }
}
