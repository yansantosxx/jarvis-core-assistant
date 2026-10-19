package com.jarvis.domain.documento;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LeitorDeCamposTest {

    @Test
    void leItensComQuantidadeUnidadeEValor() {
        List<Proposta.Item> itens = LeitorDeCampos.itens("""
                Logotipo | 1 | 850,00
                Desenvolvimento | 40 horas | R$ 190,00
                Hospedagem | 1,5 | 1.000""");

        assertEquals(3, itens.size());
        assertEquals(85_000, itens.get(0).totalEmCentavos());
        assertEquals("horas", itens.get(1).unidade());
        assertEquals(760_000, itens.get(1).totalEmCentavos());
        assertEquals(new BigDecimal("1.5"), itens.get(2).quantidade());
        assertEquals(150_000, itens.get(2).totalEmCentavos());
    }

    @Test
    void itensSeparadosPorPontoEVirgulaEDoisCamposApenas() {
        List<Proposta.Item> itens = LeitorDeCampos.itens("Site | 5000; Domínio | 1 | 60,00");

        assertEquals(2, itens.size());
        assertEquals(500_000, itens.get(0).totalEmCentavos());
        assertEquals(6_000, itens.get(1).totalEmCentavos());
    }

    @Test
    void itemSemValorOuComQuantidadeRuimDaErroClaro() {
        assertTrue(assertThrows(IllegalArgumentException.class, () -> LeitorDeCampos.itens("Só a descrição")).getMessage().contains("sem valor"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> LeitorDeCampos.itens("A | muitos | 10")).getMessage().contains("Quantidade inválida"));
        assertThrows(IllegalArgumentException.class, () -> LeitorDeCampos.itens(" "));
    }

    @Test
    void leEtapasEListas() {
        List<Proposta.Etapa> etapas = LeitorDeCampos.etapas("Diagnóstico | 1 semana | Entrevistas; levantamento\nTestes | 2 dias | Homologação");
        assertEquals(2, etapas.size());
        assertEquals("1 semana", etapas.get(0).prazo());
        assertEquals("Entrevistas; levantamento", etapas.get(0).descricao());

        assertEquals(List.of("Primeiro; ainda o primeiro", "Segundo"), LeitorDeCampos.lista("- Primeiro; ainda o primeiro\n2. Segundo"));
        assertEquals(List.of("a", "b"), LeitorDeCampos.lista("a; b"));
        assertEquals(List.of(), LeitorDeCampos.lista(null));
    }

    @Test
    void descontoOpcional() {
        assertEquals(0, LeitorDeCampos.dinheiroOpcional(""));
        assertEquals(0, LeitorDeCampos.dinheiroOpcional("0"));
        assertEquals(0, LeitorDeCampos.dinheiroOpcional("sem"));
        assertEquals(100_000, LeitorDeCampos.dinheiroOpcional("1.000,00"));
    }

    @Test
    void propostaConfereOsTotaisERecusaDadosRuins() {
        Proposta.Parte cliente = new Proposta.Parte("Cliente", "", "", "");
        List<Proposta.Item> itens = LeitorDeCampos.itens("A | 2 | 100,00\nB | 1 | 50,50");

        Proposta p = new Proposta(Proposta.Tipo.ORCAMENTO, "ORC-1", LocalDate.of(2026, 10, 18), 10, null, cliente, "Teste", "", null, itens, 5_000, null, "", "", null);
        assertEquals(25_050, p.subtotalEmCentavos());
        assertEquals(20_050, p.totalEmCentavos());
        assertEquals(LocalDate.of(2026, 10, 28), p.validoAte());

        assertThrows(IllegalArgumentException.class, () -> new Proposta(Proposta.Tipo.ORCAMENTO, "x", LocalDate.now(), 10, null, cliente, "T", "", null, itens, 99_999, null, "", "", null));
        assertThrows(IllegalArgumentException.class, () -> new Proposta(Proposta.Tipo.ORCAMENTO, "x", LocalDate.now(), 10, null, new Proposta.Parte(" ", "", "", ""), "T", "", null, itens, 0, null, "", "", null));
        assertThrows(IllegalArgumentException.class, () -> new Proposta(Proposta.Tipo.ORCAMENTO, "x", LocalDate.now(), 0, null, cliente, "T", "", null, itens, 0, null, "", "", null));
    }
}
