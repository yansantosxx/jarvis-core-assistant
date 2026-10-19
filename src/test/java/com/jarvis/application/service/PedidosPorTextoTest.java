package com.jarvis.application.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PedidosPorTextoTest {

    @Test
    void aFraseDeBuscaFicaComAsPalavrasDoUsuario() {
        assertEquals(Optional.of("como perder gordura para secar"),
                PedidosPorTexto.consultaDaWeb("Jarvis, pesquisa na internet como perder gordura para secar"));
        assertEquals(Optional.of("como perder gordura para secar"),
                PedidosPorTexto.consultaDaWeb("pesquise no google como perder gordura para secar"));
        assertEquals(Optional.of("quantas calorias tem um pão de queijo?"),
                PedidosPorTexto.consultaDaWeb("busque sobre quantas calorias tem um pão de queijo?"));
        assertEquals(Optional.of("previsão do tempo em Campinas"),
                PedidosPorTexto.consultaDaWeb("pesquisa aí pra mim previsão do tempo em Campinas na internet"));
    }

    @Test
    void entendeAFraseComOGatilhoNoFim() {
        assertEquals(Optional.of("como funciona um motor elétrico"),
                PedidosPorTexto.consultaDaWeb("como funciona um motor elétrico, pesquisa isso"));
    }

    @Test
    void perguntaComLugarMasSemVerboTambemPesquisa() {
        assertEquals(Optional.of("como secar barriga rápido?"), PedidosPorTexto.consultaDaWeb("como secar barriga rápido na internet?"));
    }

    @Test
    void conversaComumNaoViraPesquisa() {
        assertTrue(PedidosPorTexto.consultaDaWeb("oi, tudo bem?").isEmpty());
        assertTrue(PedidosPorTexto.consultaDaWeb("a internet caiu ontem").isEmpty());
        assertTrue(PedidosPorTexto.consultaDaWeb("pesquisa").isEmpty());
        assertTrue(PedidosPorTexto.consultaDaWeb(null).isEmpty());
    }

    @Test
    void reconheceOEnsinoDeVozes() {
        assertTrue(PedidosPorTexto.essaEMinhaVoz("Jarvis, essa é a minha voz"));
        assertTrue(PedidosPorTexto.essaEMinhaVoz("aprende a minha voz"));
        assertFalse(PedidosPorTexto.essaEMinhaVoz("qual é a minha agenda"));
        assertEquals(Optional.of("Natalia"), PedidosPorTexto.essaVozEDe("Jarvis, essa voz é da Natalia"));
        assertEquals(Optional.of("Natalia"), PedidosPorTexto.essaVozEDe("guarda a voz da Natalia"));
        assertTrue(PedidosPorTexto.essaVozEDe("a voz da casa é boa").isEmpty());
        assertTrue(PedidosPorTexto.essaEMinhaVoz("Olá Jarvis, essa é minha voz, eu sou o Ian"));
    }

    @Test
    void pedidoDeMercadoComAnoViraPesquisaSoComAFraseDoAssunto() {
        Optional<String> q = PedidosPorTexto.consultaImplicita(
                "Olá Jarvis, essa é minha voz, eu sou o Ian, seu fundador, dono. Eu preciso que Você me ajude a listar as 5 melhores produtos de 2026 para se vender no mercado digital.");

        assertTrue(q.isPresent());
        assertTrue(q.get().contains("2026") && q.get().contains("mercado digital"), q.get());
        assertFalse(q.get().contains("fundador"), q.get());
        assertTrue(PedidosPorTexto.consultaImplicita("Quais são as tendências de decoração?").isPresent());
        assertTrue(PedidosPorTexto.consultaImplicita("Me explica o que é uma lista encadeada").isEmpty());
    }

    @Test
    void entendeAprovarOuCorrigirARespostaParaOTreino() {
        assertTrue(PedidosPorTexto.aprovaARespostaAnterior("Jarvis, essa resposta foi boa"));
        assertTrue(PedidosPorTexto.aprovaARespostaAnterior("guarda essa resposta como exemplo"));
        assertFalse(PedidosPorTexto.aprovaARespostaAnterior("a resposta da prova foi boa para mim, mas explique o capítulo cinco com calma e detalhes completos do tema"));
        assertEquals(Optional.of("O próximo jogo é no domingo às 16h."),
                PedidosPorTexto.respostaCertaDitada("Jarvis, a resposta certa seria: O próximo jogo é no domingo às 16h."));
        assertEquals(Optional.of("Anotado e confirmado em uma frase."), PedidosPorTexto.respostaCertaDitada("o certo era: Anotado e confirmado em uma frase."));
        assertTrue(PedidosPorTexto.respostaCertaDitada("o certo é estudar").isEmpty());
        assertEquals(Optional.of("391"), PedidosPorTexto.respostaCertaDitada("Errado, o certo é 391"));
        assertEquals(Optional.of("Brasília."), PedidosPorTexto.respostaCertaDitada("Jarvis, você errou. A resposta certa é Brasília."));
        assertEquals(Optional.of("orrohcac"), PedidosPorTexto.respostaCertaDitada("tá errado, o correto seria: orrohcac"));
        assertTrue(PedidosPorTexto.respostaCertaDitada("não, é melhor amanhã").isEmpty(), "\"não, é\" sozinho não é correção");
        assertTrue(PedidosPorTexto.respostaCertaDitada("o certo é que eu vou viajar amanhã").isEmpty());
    }

    @Test
    void ignoraASegundaTarefaDoPedido() {
        assertEquals(Optional.of("quando que é o próximo jogo do Santos Football Club no Campeonato Brasileiro"),
                PedidosPorTexto.consultaImplicita(
                        "Me fala quando que é o próximo jogo do Santos Football Club no Campeonato Brasileiro e também adicionar o calendário."));
    }

    @Test
    void perguntaSobreFatoQueMudaViraPesquisaSemOUsuarioPedir() {
        assertTrue(PedidosPorTexto.buscaPedida("Jarvis, qual a cotação do dólar hoje?", "").isPresent());
        assertTrue(PedidosPorTexto.buscaPedida("quem ganhou o jogo do Santos ontem", "").isPresent());
        assertTrue(PedidosPorTexto.buscaPedida("o que eu tenho na agenda amanhã?", "").isEmpty());
        assertTrue(PedidosPorTexto.buscaPedida("tudo bem com você?", "").isEmpty());
    }

    @Test
    void pesquisaIssoUsaAPerguntaAnterior() {
        String anterior = "Me fala quando que é o próximo jogo do Santos Football Club no Campeonato Brasileiro e também adicionar o calendário.";
        String pedido = "Eu quero que você faça uma pesquisa na internet, descobre isso e me responda, por favor.";

        assertTrue(PedidosPorTexto.usaAPerguntaAnterior(pedido));
        assertEquals(Optional.of("quando que é o próximo jogo do Santos Football Club no Campeonato Brasileiro"),
                PedidosPorTexto.buscaPedida(pedido, anterior));
        assertTrue(PedidosPorTexto.buscaPedida(pedido, "").isEmpty());
    }

    @Test
    void pedidoParaSeAtualizarPesquisaOsAcontecimentosDoMesAtual() {
        LocalDate hoje = LocalDate.of(2026, 10, 18);
        assertEquals(Optional.of("principais notícias e acontecimentos de outubro de 2026"),
                PedidosPorTexto.consultaImplicita("Atualmente, nós estamos em 2026. Faço uma pesquisa para você se interar sobre o ano que a gente está.", hoje));
        assertEquals(Optional.of("principais notícias e acontecimentos de outubro de 2026"),
                PedidosPorTexto.consultaImplicita("Quero que você seja autodidata e entenda o que está acontecendo neste ano.", hoje));
    }

    @Test
    void entendePerguntasSobreOAprendizado() {
        assertEquals(Optional.of(PedidosPorTexto.PedidoDeAnalise.GERAL), PedidosPorTexto.pedidoDeAnalise("Jarvis, quanto você aprendeu?"));
        assertEquals(Optional.of(PedidosPorTexto.PedidoDeAnalise.DIA), PedidosPorTexto.pedidoDeAnalise("como está o seu aprendizado hoje?"));
        assertEquals(Optional.of(PedidosPorTexto.PedidoDeAnalise.HORA), PedidosPorTexto.pedidoDeAnalise("me mostra o aprendizado hora a hora"));
        assertEquals(Optional.of(PedidosPorTexto.PedidoDeAnalise.DEZ_MINUTOS), PedidosPorTexto.pedidoDeAnalise("quanto você aprendeu nos últimos 10 minutos?"));
        assertEquals(Optional.of(PedidosPorTexto.PedidoDeAnalise.VALE_A_PENA), PedidosPorTexto.pedidoDeAnalise("vale a pena continuar o meu treinamento?"));
        assertTrue(PedidosPorTexto.pedidoDeAnalise("aprende a minha voz").isEmpty());
        assertTrue(PedidosPorTexto.pedidoDeAnalise("você aprendeu o meu nome?").isEmpty());
        assertTrue(PedidosPorTexto.pedidoDeAnalise("qual é a previsão do tempo").isEmpty());
    }

    @Test
    void reconhecePedidoDeTesteDeInteligencia() {
        assertTrue(PedidosPorTexto.pedidoDeTesteDeInteligencia("Faça o teste de inteligência"));
        assertTrue(PedidosPorTexto.pedidoDeTesteDeInteligencia("me avalie"));
        assertTrue(PedidosPorTexto.pedidoDeTesteDeInteligencia("meça a sua inteligência"));
        assertFalse(PedidosPorTexto.pedidoDeTesteDeInteligencia("Quanto você aprendeu hoje?"));
        assertFalse(PedidosPorTexto.pedidoDeTesteDeInteligencia("Marque um teste de vista amanhã"));
    }

    @Test
    void medirAprendizadoEMaisInteligenteHojeViramAnalise() {
        assertTrue(PedidosPorTexto.pedidoDeAnalise("Então, meça seu aprendizado, por favor.").isPresent());
        assertEquals(PedidosPorTexto.PedidoDeAnalise.DIA, PedidosPorTexto.pedidoDeAnalise("Jarvis, o quanto você está mais inteligente hoje?").orElseThrow());
        assertFalse(PedidosPorTexto.pedidoDeAnalise("Meça a temperatura da sala").isPresent());
    }

    @Test
    void reconhecePedidoParaCalar() {
        for (String f : new String[]{"cala a boca", "Cala a boca, Jarvis!", "silêncio", "para de falar", "Jarvis, chega", "pare de falar agora", "calado"}) {
            assertTrue(PedidosPorTexto.pedidoParaCalar(f), f);
        }
        for (String f : new String[]{"pare a escuta ambiente", "o silêncio da biblioteca é bom para estudar", "chega de saudade é uma música de quem?", "para quem é essa reunião"}) {
            assertFalse(PedidosPorTexto.pedidoParaCalar(f), f);
        }
    }

    @Test
    void soPerguntasDificeisLigamORaciocinio() {
        assertTrue(PedidosPorTexto.exigeRaciocinio("Quanto é 17 * 23?"));
        assertTrue(PedidosPorTexto.exigeRaciocinio("Compare o Ollama com o LM Studio"));
        assertTrue(PedidosPorTexto.exigeRaciocinio("Por que o céu é azul?"));
        assertFalse(PedidosPorTexto.exigeRaciocinio("Bom dia"));
        assertFalse(PedidosPorTexto.exigeRaciocinio("Quais compromissos eu tenho hoje?"));
    }

    @Test
    void reconhecePedidoSobreOUsuario() {
        for (String f : new String[]{"O que você sabe sobre mim?", "Jarvis, o que você sabe de mim", "quem sou eu?", "me diga o que você sabe sobre mim"}) {
            assertTrue(PedidosPorTexto.pedidoSobreMim(f), f);
        }
        assertFalse(PedidosPorTexto.pedidoSobreMim("o que você sabe sobre o Santos?"));
    }

    @Test
    void objetivoNoMundoViraPesquisaDeComoSeFaz() {
        assertEquals("como vender esse apartamento em Caldas Novas passo a passo",
                PedidosPorTexto.objetivo("Tenho um apartamento em Caldas Novas. Quero vender esse apartamento em Caldas Novas.").orElseThrow());
        assertTrue(PedidosPorTexto.objetivo("Eu preciso abrir uma empresa de eventos").isPresent());
        assertEquals("como vender o apartamento passo a passo",
                PedidosPorTexto.objetivo("Olá Jarvis, preciso vender o apartamento da minha avó, como podemos fazer?").orElseThrow());
        assertEquals("como ganhar dinheiro passo a passo",
                PedidosPorTexto.objetivo("Preciso ganhar dinheiro Jarvis, como é que a gente faz para ganhar dinheiro?").orElseThrow());
        assertFalse(PedidosPorTexto.objetivo("Quero criar um lembrete para amanhã").isPresent());
        assertFalse(PedidosPorTexto.objetivo("Quero criar uma demanda nova").isPresent());
        assertFalse(PedidosPorTexto.objetivo("Quero saber o placar do jogo").isPresent());
        assertFalse(PedidosPorTexto.objetivo("Quero vender").isPresent());
    }

    @Test
    void reconhecePedidoDeCapacidades() {
        for (String f : new String[]{"O que você pode fazer?", "Quais contas que você pode verificar?", "como você pode me ajudar", "o que você faz"}) {
            assertTrue(PedidosPorTexto.pedidoDeCapacidades(f), f);
        }
        assertFalse(PedidosPorTexto.pedidoDeCapacidades("o que você acha do Santos?"));
        assertFalse(PedidosPorTexto.pedidoDeCapacidades("Eu tenho um apartamento em Caldas Novas que pertence a minha avó e quero saber o que posso fazer"));
    }

    @Test
    void reconhecePedidoDePensarComCalma() {
        assertTrue(PedidosPorTexto.pedePensarComCalma("Jarvis, pensa com calma: vale mais a pena alugar ou financiar?"));
        assertTrue(PedidosPorTexto.pedePensarComCalma("analisa isso a fundo pra mim"));
        assertTrue(PedidosPorTexto.pedePensarComCalma("modo profundo: qual a melhor estratégia?"));
        assertTrue(PedidosPorTexto.pedePensarComCalma("Pense bem devagar antes de responder"));
        assertFalse(PedidosPorTexto.pedePensarComCalma("eu penso que vai chover"));
        assertFalse(PedidosPorTexto.pedePensarComCalma("calma, estou chegando"));
        assertFalse(PedidosPorTexto.pedePensarComCalma(null));
    }

    @Test
    void reconhecePedidoDeResumoDoDia() {
        assertTrue(PedidosPorTexto.pedeResumoDoDia("Jarvis, resumo do dia"));
        assertTrue(PedidosPorTexto.pedeResumoDoDia("como está meu dia?"));
        assertTrue(PedidosPorTexto.pedeResumoDoDia("me dá o resumo da manhã"));
        assertFalse(PedidosPorTexto.pedeResumoDoDia("faz um resumo desse texto"));
        assertFalse(PedidosPorTexto.pedeResumoDoDia("meu dia foi ótimo"));
    }
}
