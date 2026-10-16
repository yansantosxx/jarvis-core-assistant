package com.jarvis.domain.pessoa;

import com.jarvis.domain.texto.Textos;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Os doze arquétipos (Jung, na leitura de Pearson e Mark) usados para descrever cada pessoa do
 * seu universo, inclusive você. É um modelo para raciocinar sobre motivações, não um diagnóstico:
 * o Jarvis sugere, você decide.
 */
public enum Arquetipo {
    INOCENTE("Inocente", "segurança, felicidade simples", "ingenuidade, negação dos problemas",
            "otimista confiante ingenuo puro simples esperanca bondade honesto"),
    SABIO("Sábio", "entender a verdade", "frieza, excesso de análise",
            "estuda analitico conselho conselheiro pesquisa ensina professor racional curioso leitor"),
    EXPLORADOR("Explorador", "liberdade e descoberta", "inquietação, não se fixa em nada",
            "viaja viagem aventura independente inquieto livre descobrir explorar mochila"),
    GOVERNANTE("Governante", "controle e ordem", "autoritarismo, medo de perder o controle",
            "manda controla organiza lidera lider autoridade decide comanda exigente rigido"),
    CRIADOR("Criador", "criar algo duradouro", "perfeccionismo, bloqueio criativo",
            "artista cria inventa musica desenha escreve projeto criativo imaginacao"),
    CUIDADOR("Cuidador", "proteger e servir", "sacrifício excessivo, culpa",
            "cuida ajuda protege acolhe generoso amparo atencioso doa sacrifica"),
    MAGO("Mago", "transformar a realidade", "manipulação, vender ilusões",
            "transforma visionario carismatico intuitivo inovador mudanca influencia"),
    HEROI("Herói", "provar valor pela coragem", "arrogância, precisar sempre vencer",
            "corajoso vence disciplina competitivo desafio determinado forca meta esforco treina"),
    FORA_DA_LEI("Fora da lei", "romper o que não funciona", "destrutividade, rebeldia sem causa",
            "rebelde contesta quebra regra transgressor ousado provoca contra sistema"),
    AMANTE("Amante", "intimidade e conexão", "ciúme, perder-se no outro",
            "afetuoso intenso romantico apaixonado sensivel carinhoso proximo paixao"),
    BOBO_DA_CORTE("Bobo da corte", "viver o momento e alegrar", "superficialidade, fugir do que é sério",
            "engracado piada piadista brincalhao palhaco alegre descontraido zoeira humor"),
    PESSOA_COMUM("Pessoa comum", "pertencer", "perder a própria voz para caber no grupo",
            "humilde leal simples pratico realista trabalhador discreto pertencer vizinho"),
    INDEFINIDO("Indefinido", "ainda não sei", "", "");

    private static final Map<String, Arquetipo> SINONIMOS = Map.ofEntries(
            Map.entry("inocente", INOCENTE), Map.entry("sabio", SABIO), Map.entry("sabia", SABIO),
            Map.entry("explorador", EXPLORADOR), Map.entry("exploradora", EXPLORADOR),
            Map.entry("governante", GOVERNANTE), Map.entry("rei", GOVERNANTE), Map.entry("rainha", GOVERNANTE),
            Map.entry("criador", CRIADOR), Map.entry("criadora", CRIADOR), Map.entry("artista", CRIADOR),
            Map.entry("cuidador", CUIDADOR), Map.entry("cuidadora", CUIDADOR), Map.entry("prestativo", CUIDADOR),
            Map.entry("mago", MAGO), Map.entry("maga", MAGO),
            Map.entry("heroi", HEROI), Map.entry("guerreiro", HEROI), Map.entry("guerreira", HEROI),
            Map.entry("fora da lei", FORA_DA_LEI), Map.entry("rebelde", FORA_DA_LEI),
            Map.entry("amante", AMANTE), Map.entry("romantico", AMANTE),
            Map.entry("bobo da corte", BOBO_DA_CORTE), Map.entry("bobo", BOBO_DA_CORTE), Map.entry("palhaco", BOBO_DA_CORTE),
            Map.entry("pessoa comum", PESSOA_COMUM), Map.entry("homem comum", PESSOA_COMUM),
            Map.entry("mulher comum", PESSOA_COMUM), Map.entry("comum", PESSOA_COMUM),
            Map.entry("indefinido", INDEFINIDO));

    private final String titulo;
    private final String desejo;
    private final String sombra;
    private final Set<String> palavras;

    Arquetipo(String titulo, String desejo, String sombra, String palavras) {
        this.titulo = titulo;
        this.desejo = desejo;
        this.sombra = sombra;
        this.palavras = new HashSet<>(Textos.palavras(palavras));
    }

    public String titulo() {
        return titulo;
    }

    /** O que esse arquétipo mais busca. */
    public String desejo() {
        return desejo;
    }

    /** O lado difícil quando o arquétipo está em desequilíbrio. */
    public String sombra() {
        return sombra;
    }

    /** Aceita nome com ou sem acento, no feminino e sinônimos. Desconhecido vira {@link #INDEFINIDO}. */
    public static Arquetipo de(String texto) {
        String chave = Textos.normalizar(texto);
        if (chave.isEmpty()) {
            return INDEFINIDO;
        }
        Arquetipo achado = SINONIMOS.get(chave);
        if (achado != null) {
            return achado;
        }
        for (Arquetipo arquetipo : values()) {
            if (Textos.normalizar(arquetipo.titulo).equals(chave) || arquetipo.name().toLowerCase().replace('_', ' ').equals(chave)) {
                return arquetipo;
            }
        }
        return INDEFINIDO;
    }

    /** Lista dos nomes que podem ser escolhidos (sem o indefinido), para perguntas e ferramentas. */
    public static String opcoes() {
        return Arrays.stream(values()).filter(a -> a != INDEFINIDO).map(Arquetipo::titulo)
                .reduce((a, b) -> a + ", " + b).orElse("");
    }

    /**
     * Sugere o arquétipo que mais combina com uma descrição (traços, costumes, universo). Só
     * sugere quando há pelo menos duas pistas e uma delas vence com folga; senão, vazio.
     */
    public static Optional<Arquetipo> sugerir(String descricao) {
        Set<String> palavrasDoTexto = Textos.palavras(descricao);
        Arquetipo melhor = null;
        int melhorPontos = 0;
        int segundoPontos = 0;
        for (Arquetipo arquetipo : values()) {
            int pontos = 0;
            for (String palavra : arquetipo.palavras) {
                if (palavrasDoTexto.contains(palavra)) {
                    pontos++;
                }
            }
            if (pontos > melhorPontos) {
                segundoPontos = melhorPontos;
                melhorPontos = pontos;
                melhor = arquetipo;
            } else if (pontos > segundoPontos) {
                segundoPontos = pontos;
            }
        }
        return melhorPontos >= 2 && melhorPontos > segundoPontos ? Optional.of(melhor) : Optional.empty();
    }
}
