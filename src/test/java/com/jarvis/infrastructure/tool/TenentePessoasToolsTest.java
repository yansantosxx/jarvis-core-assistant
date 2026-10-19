package com.jarvis.infrastructure.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jarvis.domain.diario.DiarioDeConversas;
import com.jarvis.domain.pessoa.PessoaService;
import com.jarvis.domain.privacidade.PoliticaDePrivacidade;
import com.jarvis.infrastructure.persistence.json.JsonDiarioRepository;
import com.jarvis.infrastructure.persistence.json.JsonPessoaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TenentePessoasToolsTest {

    private static TenentePessoasTools ferramentas(Path pasta, boolean cerebroLocal) {
        PessoaService servico = new PessoaService(
                new JsonPessoaRepository(new ObjectMapper(), pasta.resolve("pessoas.json")), Clock.systemUTC(), "Yan", true);
        return new TenentePessoasTools(servico, () -> cerebroLocal,
                new DiarioDeConversas(new JsonDiarioRepository(new ObjectMapper(), pasta.resolve("diario.json")), Clock.systemUTC(), List::of));
    }

    @Test
    void cadastraObservaEConsultaUmaPessoa(@TempDir Path pasta) {
        TenentePessoasTools tools = ferramentas(pasta, true);

        String cadastro = tools.registrarPessoa("Maria", "irmã", "", "cuidadora", "faz mestrado");
        String costume = tools.registrarObservacaoSobrePessoa("Maria", "COSTUME", "liga aos domingos", "");
        String interacao = tools.registrarObservacaoSobrePessoa("Maria", "interação", "discutimos o horário da viagem", "tenso");
        String ficha = tools.consultarPessoas("Maria");

        assertEquals("Cadastrada: PES-001 | Maria | Família | Coadjuvante | Cuidador", cadastro);
        assertEquals("Anotado sobre Maria (costume).", costume);
        assertEquals("Anotado sobre Maria (interacao).", interacao);
        assertTrue(ficha.contains("Costumes: liga aos domingos"));
        assertTrue(ficha.contains("Interações: 1 (0 boas, 0 neutras, 1 tensas)"));
        assertTrue(tools.registrarPessoa("Maria", "", "", "", "").startsWith("Atualizada: PES-001"));
    }

    @Test
    void definirOArquetipoDoProprioUsuarioComEu(@TempDir Path pasta) {
        TenentePessoasTools tools = ferramentas(pasta, true);

        assertEquals("Atualizada: PES-000 | Yan | Você | Protagonista | Herói", tools.registrarPessoa("eu", "", "", "herói", ""));
        assertTrue(tools.consultarPessoas("").contains("PES-000 | Yan | Você | Protagonista | Herói"));
    }

    @Test
    void errosViramTextoParaOGeneralExplicar(@TempDir Path pasta) {
        TenentePessoasTools tools = ferramentas(pasta, true);
        tools.registrarPessoa("Ana", "amiga", "", "", "");

        assertTrue(tools.registrarObservacaoSobrePessoa("Ana", "COSTUME", "vai à igreja", "").contains("dados sensíveis"));
        assertTrue(tools.registrarObservacaoSobrePessoa("Ana", "OUTRO", "algo", "").contains("TRACO, COSTUME ou INTERACAO"));
        assertTrue(tools.consultarPessoas("Zé").contains("Não conheço ninguém"));
        assertTrue(tools.esquecerPessoa("PES-999").contains("Não conheço"));
        assertEquals("Ainda não conheço ninguém.", ferramentas(pasta.resolve("outra"), true).consultarPessoas(""));
    }

    @Test
    void consultaFicaBloqueadaComCerebroNaNuvem(@TempDir Path pasta) {
        TenentePessoasTools local = ferramentas(pasta, true);
        local.registrarPessoa("Maria", "irmã", "", "cuidadora", "");

        TenentePessoasTools nuvem = ferramentas(pasta, false);

        String resposta = nuvem.consultarPessoas("Maria");
        assertFalse(resposta.contains("Maria"));
        assertEquals(new PoliticaDePrivacidade() {
            @Override
            public boolean dadosDePessoasPodemIrParaOCerebro() {
                return false;
            }
        }.motivoDaRecusa(), resposta);
        assertEquals(resposta, nuvem.consultarPessoas(""));
    }

    @Test
    void esquecerRemoveEmDefinitivo(@TempDir Path pasta) {
        TenentePessoasTools tools = ferramentas(pasta, true);
        tools.registrarPessoa("Maria", "irmã", "", "", "");

        assertTrue(tools.esquecerPessoa("Maria").startsWith("Esquecida: PES-001"));
        assertEquals("Ainda não conheço ninguém.", tools.consultarPessoas(""));
    }
}
