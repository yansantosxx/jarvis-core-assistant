package com.jarvis.infrastructure.general;

import com.jarvis.domain.general.GeneralJarvis;
import com.jarvis.domain.general.Grupo;
import com.jarvis.domain.general.MontadorDePrompt;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.time.Clock;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FabricaDeGeneraisLangChainTest {

    /** Ferramenta de mentira com um método @Tool (o AiServices real recusa objetos sem nenhum). */
    public static class FerramentaFalsa {
        @Tool("faz nada")
        public String nada() {
            return "";
        }
    }

    /** O modelo nunca é chamado nestes testes; só precisa existir para montar o General. */
    private static ChatModel modeloFalso() {
        return (ChatModel) Proxy.newProxyInstance(ChatModel.class.getClassLoader(), new Class<?>[]{ChatModel.class},
                (proxy, metodo, argumentos) -> null);
    }

    private final Object agenda = new FerramentaFalsa();
    private final Object github = new FerramentaFalsa();

    private FabricaDeGeneraisLangChain fabrica() {
        Map<Grupo, Object> ferramentas = new EnumMap<>(Grupo.class);
        ferramentas.put(Grupo.AGENDA, agenda);
        ferramentas.put(Grupo.GITHUB, github);
        return new FabricaDeGeneraisLangChain(modeloFalso(), MessageWindowChatMemory.withMaxMessages(10), ferramentas);
    }

    @Test
    void mesmaCombinacaoReaproveitaOGeneralEOutraCriaUmNovo() {
        FabricaDeGeneraisLangChain f = fabrica();

        GeneralJarvis a = f.para(EnumSet.of(Grupo.AGENDA));
        GeneralJarvis b = f.para(Set.of(Grupo.AGENDA));
        GeneralJarvis c = f.para(Set.of(Grupo.AGENDA, Grupo.GITHUB));
        GeneralJarvis vazio = f.para(Set.of());

        assertSame(a, b);
        assertTrue(a != c);
        assertTrue(a != vazio);
    }

    @Test
    void cadaGeneralRecebeSoAsFerramentasDosSeusGrupos() {
        FabricaDeGeneraisLangChain f = fabrica();

        assertEquals(List.of(github), f.ferramentasDe(Set.of(Grupo.GITHUB)));
        assertEquals(2, f.ferramentasDe(EnumSet.of(Grupo.AGENDA, Grupo.GITHUB)).size());
        assertEquals(0, f.ferramentasDe(Set.of()).size());
    }

    @Test
    void grupoSemTenenteFalhaCedoEComMensagemClara() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> fabrica().para(Set.of(Grupo.PESSOAS)));

        assertTrue(e.getMessage().contains("PESSOAS"));
    }

    @Test
    void promptsReaisExistemParaTodosOsGruposECabemNoOrcamento() {
        MontadorDePrompt m = new MontadorDePrompt(LeitorDePrompts::ler, Clock.systemUTC(), 14_000);

        String tudo = m.montar(EnumSet.allOf(Grupo.class), new MontadorDePrompt.Contexto(null, null, null, null, null));

        for (Grupo g : Grupo.values()) {
            assertTrue(LeitorDePrompts.ler("grupos/" + g.arquivo()).length() > 200, g.toString());
        }
        // teto de sanidade (todos os grupos nunca vão juntos); o orçamento que importa é o dos 3 maiores, logo abaixo
        assertTrue(tudo.length() < 18_500, "regras de todos os grupos juntas: " + tudo.length());
        // na prática o roteador entrega no máximo 3 grupos: os 3 maiores + base precisam deixar folga na janela de 8192 tokens
        int tresMaiores = Arrays.stream(Grupo.values())
                .mapToInt(g -> LeitorDePrompts.ler("grupos/" + g.arquivo()).length())
                .boxed().sorted(Comparator.reverseOrder()).limit(3).mapToInt(Integer::intValue).sum();
        assertTrue(tresMaiores + LeitorDePrompts.ler("base").length() < 7_800, "3 maiores + base: " + (tresMaiores + LeitorDePrompts.ler("base").length()));
        assertTrue(LeitorDePrompts.ler("base").contains("JARVIS"));
        assertTrue(LeitorDePrompts.ler("sem-ferramentas").contains("não tem ferramentas") || LeitorDePrompts.ler("sem-ferramentas").contains("não tem"));
    }

    @Test
    void grupoExternoUsaOProvedorMcpSoQuandoPedidoEFalhaClaroSemEle() {
        int[] consultas = {0};
        Map<Grupo, Object> ferramentas = new EnumMap<>(Grupo.class);
        ferramentas.put(Grupo.AGENDA, agenda);
        FabricaDeGeneraisLangChain f = new FabricaDeGeneraisLangChain(modeloFalso(), MessageWindowChatMemory.withMaxMessages(10), ferramentas,
                () -> {
                    consultas[0]++;
                    return request -> null;
                });

        f.para(Set.of(Grupo.AGENDA));
        assertEquals(0, consultas[0]); // as pontes só são ligadas quando o assunto pede
        f.para(Set.of(Grupo.AGENDA, Grupo.EXTERNO));
        assertEquals(1, consultas[0]);

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> fabrica().para(Set.of(Grupo.EXTERNO)));
        assertTrue(e.getMessage().contains("MCP"), e.getMessage());
    }
}
