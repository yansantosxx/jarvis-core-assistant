package com.jarvis.application.service;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApresentacaoPorVozTest {

    @Test
    void entendeAsFormasComunsDeSeApresentar() {
        assertEquals(Optional.of("Natalia"), ApresentacaoPorVoz.nomeDe("É a sua Natalia."));
        assertEquals(Optional.of("Natalia"), ApresentacaoPorVoz.nomeDe("Jarvis, sou a Natalia"));
        assertEquals(Optional.of("Yan"), ApresentacaoPorVoz.nomeDe("Meu nome é Yan"));
        assertEquals(Optional.of("Ana"), ApresentacaoPorVoz.nomeDe("Aqui é a Ana!"));
    }

    @Test
    void naoConfundeFraseComumComNome() {
        assertTrue(ApresentacaoPorVoz.nomeDe("Jarvis, é urgente").isEmpty());
        assertTrue(ApresentacaoPorVoz.nomeDe("Sou o Criador").isEmpty());
        assertTrue(ApresentacaoPorVoz.nomeDe("Que horas são?").isEmpty());
        assertTrue(ApresentacaoPorVoz.nomeDe("Jarvis, quero saber se é Natalia que vai no mercado amanhã cedo para comprar pão").isEmpty());
    }

    @Test
    void reconheceQuandoOUsuarioFalaDeSiMesmo() {
        assertTrue(ApresentacaoPorVoz.falaDeSiMesmo("Jarvis, eu que te criei, eu sou o criador do Jarvis."));
        assertTrue(ApresentacaoPorVoz.falaDeSiMesmo("Meu nome é Yan"));
        assertTrue(ApresentacaoPorVoz.falaDeSiMesmo("eu moro em Campinas"));
        assertFalse(ApresentacaoPorVoz.falaDeSiMesmo("quanto gastei esse mês?"));
    }

    @Test
    void detectaOModeloAnunciandoAFerramentaEmVezDeUsala() {
        assertTrue(JarvisApplicationService.pareceNarracaoDeFerramenta(
                "Posso chamar a função \"consultarRotinas\" para ver se há alguma informação sobre você."));
        assertTrue(JarvisApplicationService.pareceNarracaoDeFerramenta("Vou usar a ferramenta de memória."));
        assertFalse(JarvisApplicationService.pareceNarracaoDeFerramenta("Anotei que você é o criador do Jarvis."));
        assertFalse(JarvisApplicationService.pareceNarracaoDeFerramenta(null));
    }

    @Test
    void reconheceOdonoSeApresentandoEmPrimeiraPessoa() {
        assertEquals(Optional.of("Ian"), ApresentacaoPorVoz.nomeDoDono("Eu sou o Ian."));
        assertEquals(Optional.of("Yan"), ApresentacaoPorVoz.nomeDoDono("Jarvis, meu nome é Yan"));
        assertEquals(Optional.of("Yan"), ApresentacaoPorVoz.nomeDoDono("Pode me chamar de Yan"));
        assertEquals(Optional.empty(), ApresentacaoPorVoz.nomeDoDono("É a Natalia"));
        assertEquals(Optional.empty(), ApresentacaoPorVoz.nomeDoDono("Eu sou o criador do Jarvis"));
    }

    @Test
    void ianEYanSaoOMesmoNome() {
        assertTrue(ApresentacaoPorVoz.mesmoNome("Ian", "Yan"));
        assertTrue(ApresentacaoPorVoz.mesmoNome("Yan", "yann"));
        assertFalse(ApresentacaoPorVoz.mesmoNome("Ian", "Natalia"));
    }
}
