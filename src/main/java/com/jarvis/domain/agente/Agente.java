package com.jarvis.domain.agente;

import com.jarvis.domain.general.Grupo;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Os agentes do Jarvis. Cada um é um especialista com o seu próprio laço (o modelo decide, usa as
 * ferramentas, observa o resultado e responde um relatório), a sua própria memória curta e só as
 * ferramentas do seu papel. Quem junta os relatórios numa resposta só é o {@link Coordenador}.
 */
public enum Agente {

    /** Vai à internet, abre as páginas e entrega o dado exato. Não usa ferramentas do computador. */
    PESQUISA("Pesquisa", EnumSet.of(Grupo.WEB),
            "Você é o agente PESQUISA do Jarvis. Seu trabalho é achar o dado exato nos trechos da web que recebeu."),

    /** Agenda, lembretes, luzes e ambiente, demandas, finanças, arquivos, GitHub e pontes externas. */
    CASA_E_AGENDA("Casa e Agenda",
            EnumSet.of(Grupo.AGENDA, Grupo.AMBIENTE, Grupo.LEMBRETES, Grupo.DEMANDAS, Grupo.FINANCAS, Grupo.ARQUIVOS,
                    Grupo.GITHUB, Grupo.SANDBOX, Grupo.TEXTO, Grupo.CONTAS, Grupo.EXTERNO),
            "Você é o agente CASA E AGENDA do Jarvis. Seu trabalho é agir na rotina do usuário: agenda, lembretes, ambiente, demandas, finanças e arquivos."),

    /** Orçamentos e propostas comerciais: conduz a entrevista, monta o PDF e refaz com outro layout ou cor. */
    DOCUMENTOS("Documentos", EnumSet.of(Grupo.DOCUMENTOS),
            "Você é o agente DOCUMENTOS do Jarvis. Seu trabalho é montar orçamentos e propostas comerciais em PDF: perguntar o que falta, anotar as respostas e gerar o arquivo."),

    /** Memória, pessoas da vida do usuário e documentos dele. */
    MEMORIA_E_PESSOAS("Memória e Pessoas", EnumSet.of(Grupo.MEMORIA, Grupo.PESSOAS, Grupo.CONHECIMENTO, Grupo.ANALISE),
            "Você é o agente MEMÓRIA E PESSOAS do Jarvis. Seu trabalho é lembrar, anotar e consultar o que se sabe sobre o usuário, as pessoas da vida dele e os documentos dele.");

    private final String rotulo;
    private final Set<Grupo> grupos;
    private final String papel;

    Agente(String rotulo, Set<Grupo> grupos, String papel) {
        this.rotulo = rotulo;
        this.grupos = grupos;
        this.papel = papel;
    }

    public String rotulo() {
        return rotulo;
    }

    public Set<Grupo> grupos() {
        return grupos;
    }

    /** A frase que diz ao modelo qual é o papel dele nesta tarefa. */
    public String papel() {
        return papel;
    }

    /** Quem cuida de um grupo de ferramentas. */
    public static Agente de(Grupo grupo) {
        for (Agente a : values()) {
            if (a.grupos.contains(grupo)) {
                return a;
            }
        }
        throw new IllegalArgumentException("Nenhum agente cuida do grupo " + grupo);
    }

    /** Reparte os grupos da mensagem entre os agentes; só aparecem os agentes que têm algo a fazer. */
    public static Map<Agente, Set<Grupo>> dividir(Set<Grupo> grupos) {
        Map<Agente, Set<Grupo>> plano = new EnumMap<>(Agente.class);
        for (Grupo g : grupos) {
            plano.computeIfAbsent(de(g), a -> EnumSet.noneOf(Grupo.class)).add(g);
        }
        return plano;
    }
}
