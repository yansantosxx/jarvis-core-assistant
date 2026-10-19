package com.jarvis.docs;

import com.jarvis.domain.documento.Estilo;
import com.jarvis.domain.documento.LeitorDeCampos;
import com.jarvis.domain.documento.Proposta;
import com.jarvis.infrastructure.documento.ServicoDeDocumentos;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Gera uma proposta comercial e um orçamento de exemplo (dados fictícios) com o mesmo código que o Jarvis usa.
 * Uso: {@code java -cp target/classes:target/test-classes com.jarvis.docs.PropostaDeExemplo docs/exemplos}
 */
public final class PropostaDeExemplo {

    private PropostaDeExemplo() {
    }

    public static void main(String[] args) throws Exception {
        Path pasta = Path.of(args.length > 0 ? args[0] : "docs/exemplos");
        Files.createDirectories(pasta);
        Clock relogio = Clock.fixed(Instant.parse("2026-10-18T22:31:00-03:00"), ZoneId.of("America/Sao_Paulo"));
        ServicoDeDocumentos servico = new ServicoDeDocumentos(pasta, relogio);
        Proposta.Parte emissor = new Proposta.Parte("Estúdio Exemplo Tecnologia Ltda.", "CNPJ 00.000.000/0001-00",
                "contato@estudioexemplo.com.br  ·  (11) 90000-0000", "São Paulo, SP");

        Proposta proposta = new Proposta(Proposta.Tipo.PROPOSTA, servico.proximoNumero(Proposta.Tipo.PROPOSTA), servico.hoje(), 15, emissor,
                new Proposta.Parte("Clínica Vida & Movimento", "CNPJ 11.111.111/0001-11", "Marina Alves  ·  marina@vidaemovimento.com.br",
                        "Av. das Palmeiras, 1200, Campinas, SP"),
                "Atendimento automatizado no WhatsApp com inteligência artificial",
                "A Clínica Vida & Movimento recebe, hoje, mais de 300 mensagens por semana pedindo horários, valores e orientações, e boa parte "
                        + "chega fora do expediente. Propomos um assistente que responde na hora, agenda consultas direto na agenda da clínica e passa "
                        + "para a recepção só o que realmente precisa de uma pessoa, liberando o time para o atendimento presencial.",
                LeitorDeCampos.lista("""
                        Assistente no WhatsApp Business que responde dúvidas frequentes (convênios, endereço, preparo de exames, valores).
                        Agendamento, remarcação e cancelamento de consultas integrados à agenda atual da clínica.
                        Lembrete automático 24 horas antes da consulta, com confirmação por resposta.
                        Encaminhamento para a recepção, com o resumo da conversa, quando o paciente pedir ou o assunto for sensível.
                        Painel simples com volume de conversas, horários mais procurados e taxa de confirmação.
                        Treinamento de 2 horas com a equipe e manual de operação em PDF."""),
                LeitorDeCampos.itens("""
                        Diagnóstico do atendimento e desenho dos fluxos de conversa | 1 projeto | 2.400,00
                        Configuração do WhatsApp Business API e número oficial | 1 serviço | 1.200,00
                        Desenvolvimento do assistente e da base de respostas da clínica | 40 horas | 190,00
                        Integração com a agenda de consultas | 1 integração | 3.200,00
                        Painel de acompanhamento | 1 painel | 1.800,00
                        Treinamento da equipe e manual de operação | 1 turma | 900,00
                        Acompanhamento e ajustes nos primeiros 30 dias | 1 mês | 1.500,00"""),
                LeitorDeCampos.dinheiroOpcional("1.000,00"),
                LeitorDeCampos.etapas("""
                        Diagnóstico | 1 semana | Entrevistas com recepção e médicos; levantamento das 50 perguntas mais comuns.
                        Construção | 3 semanas | Fluxos de conversa, base de respostas, integração com a agenda e painel.
                        Testes | 1 semana | Homologação com a equipe, ajustes de tom e de segurança das respostas.
                        Entrada em produção | 1 semana | Treinamento, virada do número oficial e acompanhamento diário."""),
                "6 semanas após a assinatura e a entrada.",
                "40% na assinatura e 60% na entrega, por PIX ou boleto. Mensalidade de suporte opcional, a combinar.",
                LeitorDeCampos.lista("""
                        Os custos da API oficial do WhatsApp (conversas) e do provedor de IA são pagos diretamente pela clínica, conforme o uso.
                        O valor não inclui alterações de escopo; novas funções serão orçadas à parte.
                        Os dados dos pacientes ficam em servidor no Brasil e não são usados para treinar modelos de terceiros."""));
        String[] cores = {"azul-petróleo", "grafite", "roxo"};
        for (Estilo.Layout layout : Estilo.Layout.values()) {
            renomear(servico.salvar(proposta, new Estilo(layout, cores[layout.ordinal()], "")), "Proposta comercial - layout " + layout);
        }

        Proposta orcamento = new Proposta(Proposta.Tipo.ORCAMENTO, servico.proximoNumero(Proposta.Tipo.ORCAMENTO), LocalDate.of(2026, 10, 18), 7, emissor,
                new Proposta.Parte("Padaria Pão & Prosa", "", "Seu Carlos  ·  (19) 98888-7777", ""),
                "Identidade visual e cardápio digital",
                "", List.of(),
                LeitorDeCampos.itens("""
                        Logotipo com duas propostas e uma rodada de ajustes | 1 | 850,00
                        Cardápio digital com QR Code para as mesas | 1 | 600,00
                        Artes para redes sociais (modelos editáveis) | 6 artes | 70,00"""),
                0, List.of(), "10 dias úteis.", "50% na aprovação e 50% na entrega.", List.of());
        String[] coresDoOrcamento = {"azul-petróleo", "verde", "laranja"};
        for (Estilo.Layout layout : Estilo.Layout.values()) {
            renomear(servico.salvar(orcamento, new Estilo(layout, coresDoOrcamento[layout.ordinal()], "")), "Orçamento - layout " + layout);
        }
    }

    private static void renomear(Path arquivo, String nome) throws Exception {
        Path novo = arquivo.resolveSibling(nome + ".pdf");
        Files.move(arquivo, novo, StandardCopyOption.REPLACE_EXISTING);
        System.out.println(novo);
    }
}
