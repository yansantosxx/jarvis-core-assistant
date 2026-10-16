package com.jarvis.domain.pessoa;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Fakes compartilhados pelos testes de pessoas. */
final class ApoioDeTeste {

    private ApoioDeTeste() {
    }

    static final class RelogioMutavel extends Clock {
        private Instant agora;

        RelogioMutavel(Instant inicio) {
            this.agora = inicio;
        }

        void avancar(Duration d) {
            agora = agora.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }

    static final class RepositorioEmMemoria implements PessoaRepository {
        final List<Pessoa> pessoas = new ArrayList<>();

        @Override
        public List<Pessoa> listarTodas() {
            return List.copyOf(pessoas);
        }

        @Override
        public void salvar(Pessoa pessoa) {
            pessoas.removeIf(p -> p.id().equals(pessoa.id()));
            pessoas.add(pessoa);
        }

        @Override
        public Optional<Pessoa> remover(String id) {
            Optional<Pessoa> achada = pessoas.stream().filter(p -> p.id().equals(id)).findFirst();
            achada.ifPresent(pessoas::remove);
            return achada;
        }
    }

    static final Instant AGORA = Instant.parse("2026-10-16T12:00:00Z");
}
