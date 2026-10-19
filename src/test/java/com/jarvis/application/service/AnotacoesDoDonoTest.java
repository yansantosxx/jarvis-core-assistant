package com.jarvis.application.service;

import com.jarvis.domain.memoria.CategoriaMemoria;
import com.jarvis.domain.memoria.Memoria;
import com.jarvis.domain.memoria.MemoriaRepository;
import com.jarvis.domain.memoria.MemoriaService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnotacoesDoDonoTest {

    private static final class Repositorio implements MemoriaRepository {
        final List<Memoria> itens = new ArrayList<>();

        @Override
        public List<Memoria> listarTodas() {
            return List.copyOf(itens);
        }

        @Override
        public void salvar(Memoria m) {
            itens.removeIf(x -> x.id().equals(m.id()));
            itens.add(m);
        }

        @Override
        public Optional<Memoria> remover(String id) {
            Optional<Memoria> achada = itens.stream().filter(m -> m.id().equalsIgnoreCase(id)).findFirst();
            achada.ifPresent(itens::remove);
            return achada;
        }
    }

    private static final class Relogio extends Clock {
        private Instant agora = Instant.parse("2026-10-19T04:00:00Z");

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            agora = agora.plusSeconds(60);
            return agora;
        }
    }

    private static MemoriaService memoriaSuja() {
        MemoriaService m = new MemoriaService(new Repositorio(), new Relogio());
        m.lembrar("O nome do dono do Jarvis (o usuário) é Ian.", CategoriaMemoria.FATO);
        m.lembrar("O nome do dono do Jarvis (o usuário) é Yan.", CategoriaMemoria.FATO);
        m.lembrar("O usuário disse: Meu nome é Ian com I.", CategoriaMemoria.FATO);
        m.lembrar("O usuário disse: Quem eu sou então?", CategoriaMemoria.FATO);
        m.lembrar("O usuário disse: você já me conhece? Você sabe quem eu sou?", CategoriaMemoria.FATO);
        m.lembrar("O usuário disse: Eu moro em Santos e trabalho com delivery.", CategoriaMemoria.FATO);
        return m;
    }

    @Test
    void aoDizerONomeSomeAGrafiaAntigaOsDuplicadosEAsPerguntas() {
        MemoriaService m = memoriaSuja();

        AnotacoesDoDono.limpar(m, "Yan");

        List<String> textos = m.listar().stream().map(Memoria::texto).toList();
        assertEquals(List.of("O usuário disse: Eu moro em Santos e trabalho com delivery."), textos);
    }

    @Test
    void quemSouEuTemONomePrimeiroECurtoSemDespejarLixo() {
        MemoriaService m = memoriaSuja();
        AnotacoesDoDono.limpar(m, "Yan");
        m.lembrar("O nome do dono do Jarvis (o usuário) é Yan.", CategoriaMemoria.FATO);

        String r = AnotacoesDoDono.resumo(m, "Yan");

        assertTrue(r.startsWith("Você é Yan."), r);
        assertTrue(r.contains("Santos"), r);
        assertFalse(r.contains("Ian"), r);
        assertFalse(r.contains("?"), r);
        assertEquals(1, r.split("\n- ", -1).length - 1, r);
    }

    @Test
    void semNadaAnotadoDizIssoSemInventar() {
        MemoriaService m = new MemoriaService(new Repositorio(), new Relogio());

        assertTrue(AnotacoesDoDono.resumo(m, "Yan").contains("não tenho nada anotado"));
        assertTrue(AnotacoesDoDono.resumo(m, null).contains("Ainda não sei nada"));
    }

    @Test
    void perguntaNaoVirafato() {
        assertFalse(AnotacoesDoDono.ehFato("você já me conhece? eu sou o Yan"));
        assertTrue(AnotacoesDoDono.ehFato("eu moro em Santos"));
    }
}
