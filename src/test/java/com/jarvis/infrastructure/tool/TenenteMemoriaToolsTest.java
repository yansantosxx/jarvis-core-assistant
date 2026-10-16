package com.jarvis.infrastructure.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.memoria.MemoriaService;
import com.jarvis.infrastructure.persistence.json.JsonMemoriaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TenenteMemoriaToolsTest {

    private static TenenteMemoriaTools ferramentas(Path pasta) {
        MemoriaService servico = new MemoriaService(
                new JsonMemoriaRepository(new ObjectMapper(), pasta.resolve("memoria.json")), Clock.systemUTC());
        return new TenenteMemoriaTools(servico);
    }

    @Test
    void guardaListaBuscaEEsquece(@TempDir Path pasta) {
        TenenteMemoriaTools tools = ferramentas(pasta);

        String guardado = tools.lembrarSobreUsuario("Prefere reuniões à tarde", "preferência");
        String repetido = tools.lembrarSobreUsuario("Prefere reuniões à tarde", "PREFERENCIA");

        assertTrue(guardado.startsWith("Guardado: MEM-001 | Preferências | Prefere reuniões à tarde"));
        assertTrue(repetido.startsWith("Já sabia disso: MEM-001"));
        assertTrue(tools.listarMemorias().contains("MEM-001"));
        assertTrue(tools.buscarNasMemorias("reuniões").contains("Prefere reuniões à tarde"));
        assertTrue(tools.esquecerMemoria("MEM-001").startsWith("Esquecido: MEM-001"));
        assertEquals("Ainda não guardei nada sobre o usuário.", tools.listarMemorias());
    }

    @Test
    void errosViramTextoParaOGeneralExplicar(@TempDir Path pasta) {
        TenenteMemoriaTools tools = ferramentas(pasta);

        String segredo = tools.lembrarSobreUsuario("minha senha é abc123", "FATO");
        String inexistente = tools.esquecerMemoria("MEM-999");

        assertTrue(segredo.startsWith("Não foi possível concluir:") && segredo.contains("senhas"));
        assertTrue(inexistente.contains("MEM-999"));
        assertEquals("Nenhuma memória combina com essa busca.", tools.buscarNasMemorias("nada"));
    }
}
