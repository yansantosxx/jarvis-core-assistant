package com.jarvis.domain.diario;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.jarvis.infrastructure.persistence.json.JsonDiarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiarioDeConversasTest {

    private static final Instant AGORA = Instant.parse("2026-10-16T22:00:00Z");
    private final Clock relogio = Clock.fixed(AGORA, ZoneOffset.UTC);

    private static ObjectMapper mapper() {
        return new ObjectMapper().registerModule(new JavaTimeModule());
    }

    private DiarioDeConversas diario(Path arquivo) {
        return new DiarioDeConversas(new JsonDiarioRepository(mapper(), arquivo), relogio, () -> List.of("Beatriz Souza", "Carlos"));
    }

    @Test
    void mensagemViraPalavrasChaveEPessoasCitadasEFicaEmDisco(@TempDir Path pasta) {
        Path arquivo = pasta.resolve("diario.json");
        diario(arquivo).registrarMensagemDoUsuario("O Carlos vai viajar para Curitiba na sexta, preciso comprar passagem");

        // outra instância lendo do disco: sobreviveu ao "fechar o Jarvis"
        List<Anotacao> lidas = diario(arquivo).recentes(Duration.ofDays(1));

        assertEquals(1, lidas.size());
        assertEquals("voce", lidas.get(0).origem());
        assertEquals(List.of("Carlos"), lidas.get(0).pessoas());
        assertTrue(lidas.get(0).palavras().contains("curitiba"), lidas.get(0).palavras().toString());
        assertTrue(lidas.get(0).palavras().size() <= DiarioDeConversas.MAXIMO_DE_PALAVRAS);
    }

    @Test
    void frasesNaoSaoGuardadasESegredosSaoDescartados(@TempDir Path pasta) throws Exception {
        Path arquivo = pasta.resolve("diario.json");
        DiarioDeConversas d = diario(arquivo);
        d.registrarMensagemDoUsuario("minha senha do banco é abc12345 e o cpf é 123.456.789-09");
        d.registrarMensagemDoUsuario("   ");
        d.registrarMensagemDoUsuario(null);
        d.registrarMensagemDoUsuario("vamos organizar a garagem no sábado de manhã");

        String conteudo = Files.readString(arquivo);

        assertEquals(1, d.recentes(Duration.ofDays(1)).size());
        assertFalse(conteudo.contains("abc12345"));
        assertFalse(conteudo.contains("vamos organizar a garagem"), "a frase inteira não pode ir para o disco");
        assertTrue(conteudo.contains("garagem"));
    }

    @Test
    void conversasDoAmbienteEntramComQuemEstavaPresente(@TempDir Path pasta) {
        DiarioDeConversas d = diario(pasta.resolve("diario.json"));

        d.registrarAmbiente("voz a", AGORA.minusSeconds(600), List.of("futebol", "viagem", "domingo"));
        d.registrarAmbiente("Beatriz", AGORA, List.of("viagem", "hotel"));
        d.registrarAmbiente("Beatriz", AGORA, List.of());

        String resumo = d.resumo(7);

        assertEquals(2, d.recentes(Duration.ofDays(1)).size());
        assertTrue(resumo.contains("viagem (2)"), resumo);
        assertTrue(resumo.contains("Beatriz: "), resumo);
        assertTrue(resumo.contains("voz a: "), resumo);
    }

    @Test
    void periodoSemAnotacoesDizIssoEJanelaRespeitaOsDias(@TempDir Path pasta) {
        DiarioDeConversas d = diario(pasta.resolve("diario.json"));
        d.registrarAmbiente("Carlos", AGORA.minus(Duration.ofDays(10)), List.of("churrasco"));

        assertTrue(d.resumo(7).contains("não tem anotações"));
        assertTrue(d.resumo(30).contains("churrasco"));
    }

    @Test
    void passaDoLimiteApagaAsMaisAntigasEExpiraAsVelhas(@TempDir Path pasta) {
        DiarioDeConversas d = diario(pasta.resolve("diario.json"));
        d.registrarAmbiente("velho", AGORA.minus(Duration.ofDays(DiarioDeConversas.DIAS_GUARDADOS + 5)), List.of("antigo"));
        for (int i = 0; i < DiarioDeConversas.MAXIMO_DE_ANOTACOES + 10; i++) {
            d.registrarAmbiente("p" + i, AGORA, List.of("assunto" + i));
        }

        List<Anotacao> todas = d.recentes(Duration.ofDays(DiarioDeConversas.DIAS_GUARDADOS));

        assertEquals(DiarioDeConversas.MAXIMO_DE_ANOTACOES, todas.size());
        assertFalse(todas.stream().anyMatch(a -> a.pessoas().contains("velho")));
        assertEquals(List.of("p" + (DiarioDeConversas.MAXIMO_DE_ANOTACOES + 9)), todas.get(todas.size() - 1).pessoas());
    }

    @Test
    void falhaAoGravarNaoDerrubaQuemChama() {
        DiarioRepository quebrado = new DiarioRepository() {
            public List<Anotacao> listar() {
                return List.of();
            }

            public void salvar(List<Anotacao> a) {
                throw new IllegalStateException("disco cheio");
            }
        };
        DiarioDeConversas d = new DiarioDeConversas(quebrado, relogio, () -> List.of());

        d.registrarMensagemDoUsuario("conversa sobre jardinagem");
        d.registrarAmbiente("voz a", AGORA, List.of("jardim"));
    }
}
