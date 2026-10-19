package com.jarvis.infrastructure.persistence.json;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.ambiente.Caracteristicas;
import com.jarvis.domain.ambiente.CiclosDeRotina;
import com.jarvis.domain.ambiente.Falante;
import com.jarvis.domain.ambiente.PerfilDeVoz;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonAmbienteRepositoriesTest {

    @Test
    void perfilDeVozSobreviveAoReinicio(@TempDir Path pasta) {
        Path arquivo = pasta.resolve("voz-usuario.json");
        JsonPerfilDeVozRepository repo = new JsonPerfilDeVozRepository(new ObjectMapper(), arquivo);
        assertTrue(repo.carregar().isEmpty());

        PerfilDeVoz perfil = new PerfilDeVoz();
        for (int i = 0; i < 8; i++) {
            perfil.aprender(new Caracteristicas(118 + i, 0.11, 0.1, 0.9));
        }
        repo.salvar(perfil.exportar());

        PerfilDeVoz recarregado = new PerfilDeVoz(new JsonPerfilDeVozRepository(new ObjectMapper(), arquivo).carregar().orElseThrow());
        assertEquals(8, recarregado.amostras());
        assertEquals(perfil.mediaF0(), recarregado.mediaF0(), 1e-9);
        assertEquals(perfil.desvioF0(), recarregado.desvioF0(), 1e-9);
    }

    @Test
    void ciclosSobrevivemAoReinicio(@TempDir Path pasta) {
        Path arquivo = pasta.resolve("ciclos.json");
        Clock relogio = Clock.fixed(Instant.parse("2026-10-16T19:30:00Z"), ZoneOffset.UTC);
        CiclosDeRotina ciclos = new CiclosDeRotina(relogio);
        for (int i = 0; i < 5; i++) {
            ciclos.registrar(Instant.parse("2026-10-" + (12 + i) + "T19:00:00Z"), Falante.OUTRO, 300);
        }
        new JsonCiclosRepository(new ObjectMapper(), arquivo).salvar(ciclos.exportar());

        CiclosDeRotina recarregado = new CiclosDeRotina(relogio,
                new JsonCiclosRepository(new ObjectMapper(), arquivo).carregar().orElseThrow());

        assertEquals(ciclos.resumo(Instant.parse("2026-10-16T19:30:00Z")), recarregado.resumo(Instant.parse("2026-10-16T19:30:00Z")));
        assertTrue(recarregado.temDados());
    }

    @Test
    void semArquivoNaoHaEstado(@TempDir Path pasta) {
        assertTrue(new JsonCiclosRepository(new ObjectMapper(), pasta.resolve("a.json")).carregar().isEmpty());
        assertTrue(new JsonPerfilDeVozRepository(new ObjectMapper(), pasta.resolve("b.json")).carregar().isEmpty());
    }
}
