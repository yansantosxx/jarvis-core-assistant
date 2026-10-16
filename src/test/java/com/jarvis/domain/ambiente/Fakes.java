package com.jarvis.domain.ambiente;

import com.jarvis.domain.pessoa.Pessoa;
import com.jarvis.domain.pessoa.PessoaRepository;
import com.jarvis.domain.voice.AudioFala;
import com.jarvis.domain.voice.FalhaDeVozException;
import com.jarvis.domain.voice.LeitorDeAudio;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/** Fakes dos testes da escuta ambiente. */
final class Fakes {

    private Fakes() {
    }

    static final Instant INICIO = Instant.parse("2026-10-16T14:00:00Z");

    static final class RelogioMutavel extends Clock {
        private Instant agora = INICIO;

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

    static final class CapturaFalsa implements CapturaContinua {
        Consumer<Trecho> destino;
        boolean ativa;
        int paradas;
        RuntimeException falhaAoIniciar;

        @Override
        public void iniciar(Consumer<Trecho> aoCapturarFala) {
            if (falhaAoIniciar != null) {
                throw falhaAoIniciar;
            }
            destino = aoCapturarFala;
            ativa = true;
        }

        @Override
        public void parar() {
            ativa = false;
            paradas++;
        }

        @Override
        public boolean ativa() {
            return ativa;
        }
    }

    static final class TranscritorFalso implements TranscritorDeTrecho {
        Function<Trecho, String> resposta = t -> "";
        int chamadas;

        @Override
        public String transcrever(Trecho trecho) {
            chamadas++;
            return resposta.apply(trecho);
        }
    }

    static final class LeitorFalso implements LeitorDeAudio {
        AudioFala audio;
        RuntimeException falha;

        @Override
        public AudioFala ler(Path arquivoWav) {
            if (falha != null) {
                throw falha;
            }
            return audio;
        }
    }

    static final class PerfilEmMemoria implements PerfilDeVozRepository {
        PerfilDeVoz.Estado salvo;
        int gravacoes;

        @Override
        public Optional<PerfilDeVoz.Estado> carregar() {
            return Optional.ofNullable(salvo);
        }

        @Override
        public void salvar(PerfilDeVoz.Estado estado) {
            salvo = estado;
            gravacoes++;
        }
    }

    static final class CiclosEmMemoria implements CiclosRepository {
        CiclosDeRotina.Estado salvo;
        int gravacoes;

        @Override
        public Optional<CiclosDeRotina.Estado> carregar() {
            return Optional.ofNullable(salvo);
        }

        @Override
        public void salvar(CiclosDeRotina.Estado estado) {
            salvo = estado;
            gravacoes++;
        }
    }

    static final class PessoasEmMemoria implements PessoaRepository {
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

    static FalhaDeVozException falha(String m) {
        return new FalhaDeVozException(m);
    }
}
