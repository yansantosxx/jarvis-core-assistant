package com.jarvis.domain.general;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoteadorDeIntencaoTest {

    private final RoteadorDeIntencao roteador = new RoteadorDeIntencao(() -> List.of("Beatriz Souza", "Carlos", "Yo"));

    private Set<Grupo> rotear(String texto) {
        return roteador.rotear(texto);
    }

    @Test
    void cadaPedidoComumVaiParaOTenenteCerto() {
        assertEquals(Set.of(Grupo.AGENDA), rotear("O que tenho na agenda hoje?"));
        assertEquals(Set.of(Grupo.AGENDA), rotear("cancela o AGD-003"));
        assertEquals(Set.of(Grupo.AGENDA), rotear("Marca dentista amanhã às 15h"));
        assertEquals(Set.of(Grupo.DEMANDAS), rotear("quais demandas são prioridade alta?"));
        assertEquals(Set.of(Grupo.DEMANDAS), rotear("conclui a DEM-004"));
        assertEquals(Set.of(Grupo.GITHUB), rotear("cria um repositório no GitHub chamado casa"));
        assertEquals(Set.of(Grupo.MEMORIA), rotear("lembra que eu prefiro café sem açúcar"));
        assertEquals(Set.of(Grupo.MEMORIA), rotear("esquece a MEM-002"));
        assertEquals(Set.of(Grupo.CONHECIMENTO), rotear("o que diz meu documento sobre multa?"));
        assertEquals(Set.of(Grupo.CONHECIMENTO), rotear("anota: comprar tinta"));
        assertEquals(Set.of(Grupo.AMBIENTE), rotear("como está a rotina? mostra os ciclos"));
    }

    @Test
    void pessoasPorRelacaoPorArquetipoEPeloNomeDeQuemOJarvisConhece() {
        assertEquals(Set.of(Grupo.PESSOAS), rotear("minha irmã é muito controladora"));
        assertEquals(Set.of(Grupo.PESSOAS), rotear("qual o arquétipo do meu chefe?"));
        assertEquals(Set.of(Grupo.PESSOAS), rotear("devo convidar o Carlos pro churrasco?"));
        assertEquals(Set.of(Grupo.PESSOAS), rotear("a Beatriz ligou de novo"));
        assertEquals(Set.of(Grupo.PESSOAS), rotear("cadastra o PES-003"));
    }

    @Test
    void orcamentoEPropostaVaoParaOTenenteDeDocumentos() {
        assertTrue(rotear("faz um orçamento para a padaria, logotipo 850").contains(Grupo.DOCUMENTOS));
        assertTrue(rotear("monta uma proposta comercial de site para a clínica").contains(Grupo.DOCUMENTOS));
        assertTrue(rotear("gera o pdf do orçamento").contains(Grupo.DOCUMENTOS));
    }

    @Test
    void perguntaSobreAprendizadoVaiParaAAnalise() {
        assertTrue(rotear("como está o seu aprendizado hoje?").contains(Grupo.ANALISE));
        assertTrue(rotear("vale a pena continuar o treinamento?").contains(Grupo.ANALISE));
    }

    @Test
    void nomesCurtosDemaisNaoViramGatilho() {
        assertTrue(rotear("yo, tudo bem?").isEmpty());
    }

    @Test
    void escutaEVozesVaoParaOAmbiente() {
        assertEquals(Set.of(Grupo.AMBIENTE), rotear("ligue a escuta ambiente"));
        assertEquals(Set.of(Grupo.AMBIENTE), rotear("a voz a"));
        assertEquals(Set.of(Grupo.AMBIENTE, Grupo.PESSOAS), rotear("era a minha irmã"));
    }

    @Test
    void doisAssuntosNaMesmaFraseLevamOsDoisTenentes() {
        Set<Grupo> grupos = rotear("marca uma reunião com o Carlos amanhã");

        assertTrue(grupos.contains(Grupo.AGENDA), grupos.toString());
        assertTrue(grupos.contains(Grupo.PESSOAS), grupos.toString());
    }

    @Test
    void sinalFracoPerdeParaSinalForte() {
        assertEquals(Set.of(Grupo.DEMANDAS), rotear("quais demandas tenho pendentes hoje"));
    }

    @Test
    void nuncaPassaDeTresGrupos() {
        Set<Grupo> grupos = rotear("agenda demanda github memória documento pessoa escuta");

        assertEquals(RoteadorDeIntencao.MAXIMO_DE_GRUPOS, grupos.size());
    }

    @Test
    void conversaSemAssuntoNaoRecebeFerramentas() {
        assertTrue(rotear("Bom dia, como você está?").isEmpty());
        assertTrue(rotear("me conta uma piada").isEmpty());
        assertTrue(rotear("   ").isEmpty());
        assertTrue(rotear(null).isEmpty());
    }

    @Test
    void respostasCurtasContinuamComOsTenentesDaMensagemAnterior() {
        assertEquals(Set.of(Grupo.GITHUB), rotear("cria o repo casa-inteligente"));

        assertEquals(Set.of(Grupo.GITHUB), rotear("sim, privado"));
        assertEquals(Set.of(Grupo.GITHUB), rotear("pode"));
    }

    @Test
    void aContinuacaoTemLimiteEUmaFraseLongaSemAssuntoEncerra() {
        rotear("cria o repo casa");
        assertEquals(Set.of(Grupo.GITHUB), rotear("sim"));
        assertEquals(Set.of(Grupo.GITHUB), rotear("ok"));
        assertEquals(Set.of(Grupo.GITHUB), rotear("certo"));
        assertTrue(rotear("beleza").isEmpty());

        rotear("cria o repo casa");
        assertTrue(rotear("ontem o dia foi muito corrido e eu quase não parei para almoçar nada").isEmpty());
        assertTrue(rotear("sim").isEmpty());
    }

    @Test
    void falhaNaListaDeNomesAindaRoteiaPorPalavras() {
        RoteadorDeIntencao r = new RoteadorDeIntencao(() -> {
            throw new IllegalStateException("repositório fora do ar");
        });

        assertEquals(Set.of(Grupo.AGENDA), r.rotear("minha agenda de hoje"));
    }

    @Test
    void palavrasParecidasNaoConfundem() {
        assertTrue(rotear("a paixão pelo futebol é grande").isEmpty());
        assertTrue(rotear("estou em uma situação ruim").isEmpty());
    }

    @Test
    void contasEDatasVaoParaAsContas() {
        assertEquals(Set.of(Grupo.CONTAS), new RoteadorDeIntencao(List::of).rotear("quanto é 1250*12/7?"));
        assertEquals(Set.of(Grupo.CONTAS), new RoteadorDeIntencao(List::of).rotear("calcula 15% de 230"));
        assertEquals(Set.of(Grupo.CONTAS), new RoteadorDeIntencao(List::of).rotear("quantos dias faltam pro natal?"));
        assertEquals(Set.of(Grupo.CONTAS), new RoteadorDeIntencao(List::of).rotear("em que dia da semana cai 25/12?"));
        assertTrue(new RoteadorDeIntencao(List::of).rotear("10 mil a 1% ao mês de juros por 12 meses rende quanto").contains(Grupo.CONTAS));
        assertFalse(new RoteadorDeIntencao(List::of).rotear("me conta uma piada").contains(Grupo.CONTAS));
    }

    @Test
    void pedidosDeInverterOuContarLetrasVaoParaOTexto() {
        assertEquals(Set.of(Grupo.TEXTO), rotear("Escreva a palavra \"cachorro\" de trás para frente."));
        assertEquals(Set.of(Grupo.TEXTO), rotear("inverta a palavra banana"));
        assertEquals(Set.of(Grupo.TEXTO), rotear("soletra casa pra mim"));
        assertEquals(Set.of(Grupo.TEXTO), rotear("arara é palíndromo?"));
        assertTrue(rotear("quantas letras tem a palavra morango").contains(Grupo.TEXTO));
        // roteador novo: neste, a frase curta herdaria o grupo da mensagem anterior
        assertFalse(new RoteadorDeIntencao(List::of).rotear("qual é a capital da França").contains(Grupo.TEXTO));
    }

    @Test
    void pedidosDeRodarCodigoVaoParaASandbox() {
        assertEquals(Set.of(Grupo.SANDBOX), rotear("roda um python que soma de 1 a 100"));
        assertEquals(Set.of(Grupo.SANDBOX), rotear("executa esse script na sandbox"));
        assertEquals(Set.of(Grupo.SANDBOX), rotear("você consegue rodar código?"));
        assertTrue(rotear("qual é o clima de hoje").isEmpty() || !rotear("qual é o clima de hoje").contains(Grupo.SANDBOX));
    }

    @Test
    void lembretesHabitosArquivosEFinancasTemSeusTenentes() {
        assertEquals(Set.of(Grupo.LEMBRETES), rotear("me lembra de tomar o remédio às 15h"));
        assertEquals(Set.of(Grupo.LEMBRETES), rotear("cancela o LEM-002"));
        assertEquals(Set.of(Grupo.LEMBRETES), rotear("quais são os meus hábitos?"));
        assertEquals(Set.of(Grupo.ARQUIVOS), rotear("organiza a pasta de downloads por tipo"));
        assertEquals(Set.of(Grupo.ARQUIVOS), rotear("move o arquivo contrato.txt para a pasta casa"));
        assertEquals(Set.of(Grupo.FINANCAS), rotear("gastei 35,90 no mercado"));
        assertEquals(Set.of(Grupo.FINANCAS), rotear("quanto eu gastei esse mês?"));
        assertEquals(Set.of(Grupo.FINANCAS), rotear("remove o FIN-0003"));
    }

    @Test
    void palavrasDasPontesMcpLevamAoGrupoExterno() {
        RoteadorDeIntencao comPonte = new RoteadorDeIntencao(() -> List.of(), () -> List.of("clima", "Cotação"));

        assertEquals(Set.of(Grupo.EXTERNO), comPonte.rotear("como está o clima em Recife?"));
        assertEquals(Set.of(Grupo.EXTERNO), comPonte.rotear("qual a cotacao do dolar"));
        assertEquals(Set.of(Grupo.WEB), roteador.rotear("como está o clima em Recife?")); // sem ponte, vai para a pesquisa na web
    }

    @Test
    void fatosPessoaisDoUsuarioVaoParaAMemoria() {
        assertEquals(Set.of(Grupo.MEMORIA), rotear("eu moro no Brasil e tenho 30 anos"));
        assertEquals(Set.of(Grupo.MEMORIA), rotear("nasci em Recife"));
    }

    @Test
    void pedidosDePesquisaVaoParaOTenenteWeb() {
        assertEquals(Set.of(Grupo.WEB), rotear("pesquisa no google a previsão do tempo em Campinas"));
        assertEquals(Set.of(Grupo.WEB), rotear("quantas calorias tem um pão de queijo?"));
        assertEquals(Set.of(Grupo.WEB), rotear("busque notícias sobre o dólar"));
        assertEquals(Set.of(Grupo.WEB), rotear("procura na internet uma receita de bolo"));
    }

    @Test
    void gostoPessoalComAnoteEMemoriaENaoNota() {
        assertEquals(Set.of(Grupo.MEMORIA), rotear("Anote que eu gosto de café sem açúcar"));
        assertEquals(Set.of(Grupo.CONHECIMENTO), rotear("anota: comprar tinta"));
    }
}
