package com.jarvis.domain.ambiente;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VozesConhecidasTest {

    private final Map<String, VozesConhecidas.Voz> disco = new HashMap<>();
    private final VozesConhecidas.Repositorio repo = new VozesConhecidas.Repositorio() {
        public Map<String, VozesConhecidas.Voz> carregar() {
            return new HashMap<>(disco);
        }

        public void salvar(Map<String, VozesConhecidas.Voz> vozes) {
            disco.clear();
            disco.putAll(vozes);
        }
    };

    private static Caracteristicas voz(double f0, double zcr) {
        return new Caracteristicas(f0, zcr, 0.1, 0.8);
    }

    @Test
    void reconheceAPessoaPelaVozEDistingueDeOutras() {
        VozesConhecidas v = new VozesConhecidas(repo);
        v.memorizar("Natalia", 215, 0.12);
        v.memorizar("Pedro", 130, 0.09);

        assertEquals("Natalia", v.reconhecer(voz(220, 0.125)).orElseThrow());
        assertEquals("Pedro", v.reconhecer(voz(128, 0.095)).orElseThrow());
        assertTrue(v.reconhecer(voz(170, 0.11)).isEmpty(), "voz entre as duas não é de ninguém");
        assertTrue(v.reconhecer(new Caracteristicas(215, 0.12, 0.1, 0.1)).isEmpty(), "pouca voz de verdade não conta");
    }

    @Test
    void sobreviveAReabrirOAplicativo() {
        new VozesConhecidas(repo).memorizar("Natalia", 215, 0.12);

        VozesConhecidas depois = new VozesConhecidas(repo);

        assertTrue(depois.conhece("Natalia"));
        assertEquals("Natalia", depois.reconhecer(voz(214, 0.12)).orElseThrow());
        assertEquals(1, depois.quantas());
    }

    @Test
    void cadaFalaAfinaAVozGuardada() {
        VozesConhecidas v = new VozesConhecidas(repo);
        v.memorizar("Natalia", 200, 0.10);
        v.memorizar("Natalia", 220, 0.14);

        VozesConhecidas.Voz salva = disco.get("Natalia");

        assertEquals(2, salva.amostras());
        assertEquals(210, salva.f0(), 0.001);
        assertFalse(v.conhece("Ninguém"));
    }

    @Test
    void ignoraNomeVazioETemLimiteDePessoas() {
        VozesConhecidas v = new VozesConhecidas(repo);
        v.memorizar(" ", 200, 0.1);
        v.memorizar("Ana", 0, 0.1);
        for (int i = 0; i < 40; i++) {
            v.memorizar("Pessoa" + i, 100 + i * 5, 0.1);
        }

        assertEquals(30, v.quantas());
    }
}
