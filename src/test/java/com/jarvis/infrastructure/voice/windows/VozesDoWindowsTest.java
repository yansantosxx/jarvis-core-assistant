package com.jarvis.infrastructure.voice.windows;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.voice.CatalogoDeVozes;
import com.jarvis.domain.voice.CatalogoDeVozes.VozLocal;
import com.jarvis.domain.voice.FalhaDeVozException;
import com.jarvis.domain.voice.PreferenciaDeVoz;
import com.jarvis.infrastructure.voice.CatalogoCombinado;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VozesDoWindowsTest {

    private static final String LISTA = "Microsoft Maria Desktop|pt-BR|Female\nMicrosoft David Desktop|en-US|Male\n"
            + "Microsoft Helia Desktop|pt-PT|Female\n";

    private int listagens;
    private long agora = 1_000;

    private VozesDoWindows windows(boolean ehWindows, VozesDoWindows.Executor ex) {
        return new VozesDoWindows(ehWindows, (comando, amb) -> {
            if (comando.get(comando.size() - 1).contains("GetInstalledVoices")) {
                listagens++;
            }
            return ex.executar(comando, amb);
        }, () -> agora);
    }

    @Test
    void listaSoAsVozesEmPortuguesComNomeAmigavel() {
        VozesDoWindows w = windows(true, (c, a) -> LISTA);

        List<VozLocal> vozes = w.listar();

        assertEquals(List.of(new VozLocal("windows:Microsoft Maria Desktop", "Maria (Windows, feminina)"),
                new VozLocal("windows:Microsoft Helia Desktop", "Helia (Windows, feminina, pt-PT)")), vozes);
    }

    @Test
    void guardaAListaPorUmTempoEFalhaVirListaVazia() {
        VozesDoWindows w = windows(true, (c, a) -> LISTA);
        w.listar();
        w.listar();
        assertEquals(1, listagens);
        agora += 6 * 60_000;
        w.listar();
        assertEquals(2, listagens);

        VozesDoWindows quebrado = windows(true, (c, a) -> {
            throw new IOException("sem powershell");
        });
        assertTrue(quebrado.listar().isEmpty());
    }

    @Test
    void foraDoWindowsNaoHaVozesENemFala() {
        VozesDoWindows w = windows(false, (c, a) -> LISTA);

        assertTrue(w.listar().isEmpty());
        assertEquals(0, listagens);
        assertThrows(FalhaDeVozException.class, () -> w.falar("windows:Maria", "oi"));
    }

    @Test
    void falhaDaFalaExplicaOQueFazer() {
        VozesDoWindows w = windows(true, (c, a) -> {
            throw new IOException("voz inexistente");
        });

        FalhaDeVozException e = assertThrows(FalhaDeVozException.class, () -> w.falar("windows:Microsoft Maria Desktop", "oi"));

        assertTrue(e.getMessage().contains("Maria Desktop") && e.getMessage().contains("voz inexistente") && e.getMessage().contains("Fala"));
    }

    // --- catálogo combinado ---

    private static final class Pref implements PreferenciaDeVoz {
        String id;

        public Optional<String> ler() {
            return Optional.ofNullable(id);
        }

        public void gravar(String i) {
            id = i;
        }
    }

    private static final class PiperFalso implements CatalogoDeVozes {
        final List<String> escolhidas = new ArrayList<>();
        final Pref pref;

        PiperFalso(Pref p) {
            pref = p;
        }

        public List<VozLocal> listar() {
            return List.of(new VozLocal("pt_BR-cadu-medium", "Cadu (medium)"), new VozLocal("pt_BR-faber-medium", "Faber (medium)"));
        }

        public Optional<VozLocal> atual() {
            return Optional.of(new VozLocal("pt_BR-cadu-medium", "Cadu (medium)"));
        }

        public VozLocal escolher(String ref) {
            for (VozLocal v : listar()) {
                if (v.id().toLowerCase().contains(ref.toLowerCase())) {
                    pref.gravar(v.id());
                    return v;
                }
            }
            throw new RegraDeNegocioException("Não tenho a voz \"" + ref + "\".");
        }
    }

    @Test
    void catalogoJuntaPiperEWindowsEEscolheQualquerUma() {
        Pref pref = new Pref();
        CatalogoCombinado c = new CatalogoCombinado(new PiperFalso(pref), windows(true, (x, a) -> LISTA), pref);

        assertEquals(4, c.listar().size());
        assertEquals("Cadu (medium)", c.atual().orElseThrow().nome());

        assertEquals("Maria (Windows, feminina)", c.escolher("maria").nome());
        assertEquals("windows:Microsoft Maria Desktop", pref.id);
        assertEquals("Maria (Windows, feminina)", c.atual().orElseThrow().nome());
        assertTrue(c.vozDoWindowsEscolhida().isPresent());

        assertEquals("Faber (medium)", c.escolher("faber").nome());
        assertTrue(c.vozDoWindowsEscolhida().isEmpty(), "escolher uma do Piper tira a do Windows");
    }

    @Test
    void vozDoWindowsQueSumiuVoltaParaOPiperEPedidoDesconhecidoListaAsOpcoes() {
        Pref pref = new Pref();
        pref.id = "windows:Microsoft Maria Desktop";
        CatalogoCombinado semMaria = new CatalogoCombinado(new PiperFalso(pref), windows(true, (x, a) -> "Microsoft David Desktop|en-US|Male"), pref);

        assertTrue(semMaria.vozDoWindowsEscolhida().isEmpty());
        assertEquals("Cadu (medium)", semMaria.atual().orElseThrow().nome());
        RegraDeNegocioException e = assertThrows(RegraDeNegocioException.class, () -> semMaria.escolher("zeca"));
        assertTrue(e.getMessage().contains("Cadu") && e.getMessage().contains("Faber"));
    }
}
