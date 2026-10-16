package com.jarvis.infrastructure.mcp;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PonteMcpTest {

    @Test
    void semServidoresNaoEstaConfiguradaENaoTemGatilhos() {
        PonteMcp ponte = new PonteMcp(List.of());

        assertFalse(ponte.configurada());
        assertTrue(ponte.palavrasGatilho().isEmpty());
    }

    @Test
    void servidoresDesativadosSaoIgnorados() {
        PonteMcp ponte = new PonteMcp(List.of(
                new PonteMcp.Servidor("a", List.of("x"), "", List.of("clima"), true),
                new PonteMcp.Servidor("b", List.of("y"), "", List.of("bolsa"), false)));

        assertTrue(ponte.configurada());
        assertEquals(List.of("clima"), ponte.palavrasGatilho());
    }

    @Test
    void servidorQueNaoSobeNuncaDerrubaAConversa() {
        PonteMcp ponte = new PonteMcp(List.of(
                new PonteMcp.Servidor("quebrado", List.of("programa-que-nao-existe-jarvis-xyz"), "", List.of("teste"), true)));

        assertNotNull(ponte.provedor()); // um provedor, mesmo que sem ferramentas
        ponte.close();
        ponte.close(); // fechar duas vezes não quebra
    }

    @Test
    void chamarAcheOMetodoCertoPeloNomeEPeloTipoDoArgumento() throws Exception {
        List<String> lista = new ArrayList<>();

        PonteMcp.chamar(lista, "add", "um");
        Object tamanho = PonteMcp.chamar(lista, "size");
        Object valor = PonteMcp.chamar(String.class, "valueOf", 42);

        assertEquals(1, tamanho);
        assertEquals("42", valor);
        assertThrows(NoSuchMethodException.class, () -> PonteMcp.chamar(lista, "voar"));
    }
}
