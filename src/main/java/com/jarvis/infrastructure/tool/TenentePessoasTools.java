package com.jarvis.infrastructure.tool;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.diario.DiarioDeConversas;
import com.jarvis.domain.pessoa.Arquetipo;
import com.jarvis.domain.pessoa.Papel;
import com.jarvis.domain.pessoa.Pessoa;
import com.jarvis.domain.pessoa.PessoaNaoEncontradaException;
import com.jarvis.domain.pessoa.PessoaService;
import com.jarvis.domain.pessoa.Relacao;
import com.jarvis.domain.pessoa.Tom;
import com.jarvis.domain.privacidade.PoliticaDePrivacidade;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

import static com.jarvis.infrastructure.tool.ToolSupport.executar;

/**
 * Tenente Pessoas: o universo ao redor do usuário. Guarda quem são as pessoas, o arquétipo de cada
 * uma (e o do próprio usuário, o protagonista), seus costumes e como têm sido as interações.
 */
@Component
public class TenentePessoasTools {

    private final PessoaService pessoas;
    private final PoliticaDePrivacidade privacidade;
    private final DiarioDeConversas diario;

    public TenentePessoasTools(PessoaService pessoas, PoliticaDePrivacidade privacidade, DiarioDeConversas diario) {
        this.diario = diario;
        this.pessoas = pessoas;
        this.privacidade = privacidade;
    }

    @Tool("Cadastra ou atualiza uma pessoa do universo do usuário: relação, papel, arquétipo e o que a pessoa vive. "
            + "Campos em branco não mudam o que já existe. Para o próprio usuário use o nome 'eu' (define o arquétipo dele). "
            + "Papel: principal (muito importante na vida dele), coadjuvante (convive e influencia a rotina) ou figurante "
            + "(de passagem, como o porteiro ou a moça da padaria; use um nome descritivo, ex.: 'porteiro do prédio'). "
            + "Use quando o usuário falar de alguém ou responder uma pergunta sobre alguém.")
    public String registrarPessoa(
            @P("Nome da pessoa, ou 'eu' para o próprio usuário") String nome,
            @P("Relação: família, parceiro, amigo, colega, chefe, cliente, vizinho, conhecido; ou vazio") String relacao,
            @P("Papel: principal, coadjuvante ou figurante; ou vazio") String papel,
            @P("Arquétipo: inocente, sábio, explorador, governante, criador, cuidador, mago, herói, fora da lei, amante, bobo da corte, pessoa comum; ou vazio") String arquetipo,
            @P("O que a pessoa vive e quer hoje, em uma frase; ou vazio") String universo) {
        return executar("registrarPessoa", () -> {
            PessoaService.Resultado r = pessoas.registrar(nome, Relacao.de(relacao), Arquetipo.de(arquetipo), universo, Papel.de(papel));
            return (r.nova() ? "Cadastrada: " : "Atualizada: ") + resumo(r.pessoa());
        });
    }

    @Tool("Anota uma observação sobre uma pessoa: um traço (como ela é), um costume (hábito aprendido) ou uma interação "
            + "(algo que aconteceu entre ela e o usuário, com o clima). Cria a pessoa se ainda não existir. "
            + "Pode anotar qualquer assunto que o usuário pedir, inclusive saúde e relacionamentos: é uma casa privada e local.")
    public String registrarObservacaoSobrePessoa(
            @P("Nome da pessoa, ou 'eu' para o próprio usuário (traço ou costume dele)") String nome,
            @P("TRACO, COSTUME ou INTERACAO") String tipo,
            @P("Frase curta e objetiva. Ex.: 'costuma ligar domingo à noite' ou 'discutiram sobre o horário da viagem'") String texto,
            @P("Só para INTERACAO: positivo, neutro ou tenso") String clima) {
        return executar("registrarObservacaoSobrePessoa", () -> {
            String t = tipo == null ? "" : tipo.strip().toUpperCase().replace("Ç", "C").replace("Ã", "A");
            Pessoa p = switch (t) {
                case "TRACO" -> pessoas.registrarTraco(nome, texto);
                case "COSTUME" -> pessoas.registrarCostume(nome, texto);
                case "INTERACAO" -> pessoas.registrarInteracao(nome, texto, Tom.de(clima), "conversa");
                default -> throw new RegraDeNegocioException("O tipo deve ser TRACO, COSTUME ou INTERACAO.");
            };
            return "Anotado sobre " + p.nome() + " (" + t.toLowerCase() + ").";
        });
    }

    @Tool("Consulta as pessoas do universo do usuário. Com um nome, devolve a ficha completa (arquétipo, universo, costumes, "
            + "dinâmica das interações). Sem nome, lista todas. Use antes de aconselhar o usuário sobre uma decisão que envolva alguém.")
    public String consultarPessoas(@P("Nome ou id da pessoa; vazio para listar todas") String nome) {
        return executar("consultarPessoas", () -> {
            if (!privacidade.dadosDePessoasPodemIrParaOCerebro()) {
                return privacidade.motivoDaRecusa();
            }
            if (nome == null || nome.isBlank()) {
                List<Pessoa> todas = pessoas.listar();
                return todas.isEmpty() ? "Ainda não conheço ninguém."
                        : todas.stream().map(TenentePessoasTools::resumo).collect(Collectors.joining("\n"));
            }
            Pessoa p = pessoas.buscar(nome).orElseThrow(() -> new PessoaNaoEncontradaException(nome));
            return pessoas.ficha(p);
        });
    }

    @Tool("Mostra os assuntos (palavras-chave) das conversas recentes do usuário com o Jarvis e das captadas pelo microfone, "
            + "por pessoa. Use quando ele perguntar sobre o que andou falando ou sobre o que alguém costuma conversar.")
    public String consultarAssuntosRecentes(@P("Quantos dias olhar para trás (use 7 se ele não disser)") int dias) {
        return executar("consultarAssuntosRecentes", () -> {
            if (!privacidade.dadosDePessoasPodemIrParaOCerebro()) {
                return privacidade.motivoDaRecusa();
            }
            return diario.resumo(dias <= 0 ? 7 : dias);
        });
    }

    @Tool("Esquece uma pessoa e tudo o que foi anotado sobre ela, pelo nome ou id (ex.: PES-003).")
    public String esquecerPessoa(@P("Nome ou id da pessoa") String nome) {
        return executar("esquecerPessoa", () -> "Esquecida: " + resumo(pessoas.esquecer(nome)));
    }

    private static String resumo(Pessoa p) {
        return "%s | %s | %s | %s | %s".formatted(p.id(), p.nome(), p.relacao().titulo(), p.papel().titulo(), p.arquetipo().titulo());
    }
}
