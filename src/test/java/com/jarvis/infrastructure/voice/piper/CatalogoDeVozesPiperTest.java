package com.jarvis.infrastructure.voice.piper;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.voice.CatalogoDeVozes;
import com.jarvis.domain.voice.PreferenciaDeVoz;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogoDeVozesPiperTest {

    private static final class PreferenciaEmMemoria implements PreferenciaDeVoz {
        String id;

        public Optional<String> ler() {
            return Optional.ofNullable(id);
        }

        public void gravar(String idDaVoz) {
            id = idDaVoz;
        }
    }

    private final PreferenciaEmMemoria preferencia = new PreferenciaEmMemoria();

    private static void voz(Path pasta, String id, boolean comJson) throws IOException {
        Files.createDirectories(pasta);
        Files.writeString(pasta.resolve(id + ".onnx"), "modelo");
        if (comJson) {
            Files.writeString(pasta.resolve(id + ".onnx.json"), "{}");
        }
    }

    private CatalogoDeVozesPiper catalogo(Path pasta) {
        return new CatalogoDeVozesPiper(pasta, pasta.resolve("pt_BR-faber-medium.onnx"), preferencia);
    }

    @Test
    void listaSoAsVozesCompletasComNomeLegivelEmOrdem(@TempDir Path pasta) throws Exception {
        voz(pasta, "pt_BR-faber-medium", true);
        voz(pasta, "pt_BR-cadu-medium", true);
        voz(pasta, "pt_BR-edresson-low", true);
        voz(pasta, "pt_BR-jeff-medium", false); // sem o .onnx.json: incompleta
        Files.writeString(pasta.resolve("leiame.txt"), "x");

        List<CatalogoDeVozes.VozLocal> vozes = catalogo(pasta).listar();

        assertEquals(List.of("Cadu (medium)", "Edresson (low)", "Faber (medium)"), vozes.stream().map(CatalogoDeVozes.VozLocal::nome).toList());
        assertEquals("pt_BR-cadu-medium", vozes.get(0).id());
    }

    @Test
    void semEscolhaVaiParaAPadraoEEscolherGuardaNoDisco(@TempDir Path pasta) throws Exception {
        voz(pasta, "pt_BR-faber-medium", true);
        voz(pasta, "pt_BR-cadu-medium", true);
        CatalogoDeVozesPiper c = catalogo(pasta);
        assertEquals(pasta.resolve("pt_BR-faber-medium.onnx"), c.modeloAtual());
        assertEquals("Faber (medium)", c.atual().orElseThrow().nome());

        CatalogoDeVozes.VozLocal escolhida = c.escolher("cadu");

        assertEquals("pt_BR-cadu-medium", escolhida.id());
        assertEquals("pt_BR-cadu-medium", preferencia.id);
        assertEquals(pasta.resolve("pt_BR-cadu-medium.onnx"), c.modeloAtual());
        assertEquals("Cadu (medium)", c.atual().orElseThrow().nome());
    }

    @Test
    void aceitaIdNomeComAcentoECaixaDiferentes(@TempDir Path pasta) throws Exception {
        voz(pasta, "pt_BR-faber-medium", true);
        voz(pasta, "pt_BR-cadu-medium", true);
        CatalogoDeVozesPiper c = catalogo(pasta);

        assertEquals("pt_BR-cadu-medium", c.escolher("pt_BR-cadu-medium").id());
        assertEquals("pt_BR-faber-medium", c.escolher("FABER").id());
        assertEquals("pt_BR-cadu-medium", c.escolher("Cadu (medium)").id());
    }

    @Test
    void vozInexistenteListaAsQueExistem(@TempDir Path pasta) throws Exception {
        voz(pasta, "pt_BR-faber-medium", true);
        voz(pasta, "pt_BR-cadu-medium", true);

        RegraDeNegocioException e = assertThrows(RegraDeNegocioException.class, () -> catalogo(pasta).escolher("morgan"));

        assertTrue(e.getMessage().contains("Tenho: Cadu (medium), Faber (medium)"), e.getMessage());
        assertThrows(RegraDeNegocioException.class, () -> catalogo(pasta).escolher("  "));
        assertEquals(null, preferencia.id);
    }

    @Test
    void escolhaApagadaDoDiscoVoltaParaAPadrao(@TempDir Path pasta) throws Exception {
        voz(pasta, "pt_BR-faber-medium", true);
        preferencia.id = "pt_BR-cadu-medium"; // o arquivo foi removido depois

        assertEquals(pasta.resolve("pt_BR-faber-medium.onnx"), catalogo(pasta).modeloAtual());
    }

    @Test
    void semNenhumaVozExplicaComoInstalar(@TempDir Path pasta) {
        RegraDeNegocioException e = assertThrows(RegraDeNegocioException.class, () -> catalogo(pasta.resolve("nao-existe")).escolher("cadu"));

        assertTrue(e.getMessage().contains("instalar-local.ps1"));
        assertTrue(catalogo(pasta.resolve("nao-existe")).listar().isEmpty());
        assertFalse(catalogo(pasta.resolve("nao-existe")).atual().isPresent());
    }

    @Test
    void vozesDeOutroIdiomaMostramOIdioma() {
        assertEquals("en_US Lessac (medium)", CatalogoDeVozesPiper.nomeDe("en_US-lessac-medium"));
        assertEquals("Faber (medium)", CatalogoDeVozesPiper.nomeDe("pt_BR-faber-medium"));
    }
}
