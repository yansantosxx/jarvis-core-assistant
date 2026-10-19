package com.jarvis.domain.pessoa;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.memoria.FiltroDeSegredos;
import com.jarvis.domain.texto.Textos;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * As pessoas do universo do usuário: quem são, que arquétipo têm, que costumes foram observados
 * e como têm sido as interações com o usuário (o protagonista). Tudo é determinístico: o modelo
 * de linguagem observa e registra; as contas (tendência, atraso, perguntas) são feitas aqui.
 */
public class PessoaService {

    private com.jarvis.domain.aprendizado.Aprendizado aprendizado = com.jarvis.domain.aprendizado.Aprendizado.NENHUM;

    public void usarAprendizado(com.jarvis.domain.aprendizado.Aprendizado aprendizado) {
        this.aprendizado = aprendizado;
    }


    public static final String ID_PROTAGONISTA = "PES-000";
    public static final int QUANTIDADE_MAXIMA = 200;
    public static final int MAXIMO_DE_TRACOS = 12;
    public static final int MAXIMO_DE_COSTUMES = 20;
    public static final int MAXIMO_DE_INTERACOES = 40;
    public static final int TAMANHO_MAXIMO_DO_TEXTO = 200;
    public static final int MAXIMO_DE_FIGURANTES = 100;
    /** Um figurante que aparece tantas vezes, em pelo menos dois dias, vira coadjuvante. */
    public static final int INTERACOES_PARA_VIRAR_COADJUVANTE = 3;
    /** Um coadjuvante com tantas interações merece a pergunta "é um personagem principal?". */
    public static final int INTERACOES_PARA_PERGUNTAR_SE_E_PRINCIPAL = 10;
    private static final Set<String> APELIDOS_DO_USUARIO = Set.of("eu", "mim", "eu mesmo", "eu mesma", "usuario", "voce");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");

    /** Resultado de {@link #registrar}: a pessoa e se ela é nova. */
    public record Resultado(Pessoa pessoa, boolean nova) {
    }

    /**
     * Retrato da relação do usuário com uma pessoa, calculado só a partir das interações.
     *
     * @param tendencia     "melhorando", "esfriando", "estável" ou "sem dados suficientes"
     * @param horarioTipico quando costuma aparecer ("em dias úteis, entre 18h e 21h"), ou {@code null} sem dados
     */
    public record Dinamica(int total, int positivas, int neutras, int tensas, Long diasDesdeAUltima,
                           Double intervaloMedioEmDias, String tendencia, boolean atrasada, String horarioTipico) {
    }

    private final PessoaRepository repository;
    private final Clock clock;
    private volatile String nomeDoUsuario;
    private final boolean bloquearDadosSensiveis;

    public PessoaService(PessoaRepository repository, Clock clock, String nomeDoUsuario, boolean bloquearDadosSensiveis) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.nomeDoUsuario = nomeDoUsuario == null || nomeDoUsuario.isBlank() ? "Você" : nomeDoUsuario.strip();
        this.bloquearDadosSensiveis = bloquearDadosSensiveis;
    }

    private static String chaveDeNome(String nome) {
        return Textos.normalizar(nome).replace('y', 'i').replaceAll("(.)\\1+", "$1").replaceAll("[^a-z]", "");
    }

    /** O nome do dono, se já foi dito; "Você" (o padrão) quer dizer que ainda não sei. */
    public Optional<String> nomeDoProtagonista() {
        return "Você".equals(nomeDoUsuario) ? Optional.empty() : Optional.of(nomeDoUsuario);
    }

    /**
     * Grava o nome do dono na ficha do protagonista (vale depois de reabrir) e apaga a ficha vazia (sem relação, traços nem costumes) que
     * foi criada por engano com esse mesmo nome, quando a voz dele foi confundida com a de outra pessoa.
     */
    public synchronized Pessoa definirNomeDoProtagonista(String nome) {
        String limpo = nome == null ? "" : nome.strip();
        if (limpo.isEmpty()) {
            throw new RegraDeNegocioException("Qual é o seu nome?");
        }
        List<Pessoa> todas = repository.listarTodas();
        Pessoa atual = protagonistaDe(todas);
        for (Pessoa p : todas) {
            if (!p.protagonista() && chaveDeNome(p.nome()).equals(chaveDeNome(limpo)) && p.relacao() == Relacao.INDEFINIDA
                    && p.tracos().isEmpty() && p.costumes().isEmpty()) {
                repository.remover(p.id());
            }
        }
        this.nomeDoUsuario = limpo;
        Pessoa renomeada = new Pessoa(atual.id(), limpo, atual.relacao(), atual.papel(), atual.arquetipo(), atual.universo(),
                atual.tracos(), atual.costumes(), atual.interacoes(), atual.criadaEm());
        repository.salvar(renomeada);
        return renomeada;
    }

    // --- Cadastro -------------------------------------------------------------------------

    /**
     * Cria a pessoa ou atualiza o que foi informado (relação, arquétipo e universo só mudam se
     * vierem preenchidos). "eu" ou o seu nome atualizam o protagonista.
     */
    public Resultado registrar(String nome, Relacao relacao, Arquetipo arquetipo, String universo) {
        return registrar(nome, relacao, arquetipo, universo, null);
    }

    /**
     * Como {@link #registrar(String, Relacao, Arquetipo, String)}, com o papel na história do usuário.
     * Pessoa nova sem papel informado entra como coadjuvante; pessoa que já existe só muda de papel
     * se um for informado.
     */
    public synchronized Resultado registrar(String nome, Relacao relacao, Arquetipo arquetipo, String universo, Papel papel) {
        List<Pessoa> todas = repository.listarTodas();
        Optional<Pessoa> existente = localizar(todas, nome);
        boolean ehProtagonista = existente.map(Pessoa::protagonista).orElse(ehApelidoDoUsuario(nome));
        String universoLimpo = universo == null || universo.isBlank() ? null : limpar(universo, ehProtagonista);
        Pessoa base;
        boolean nova = existente.isEmpty() && !ehProtagonista;
        if (ehProtagonista) {
            base = existente.orElseGet(this::novaProtagonista);
        } else if (existente.isPresent()) {
            base = existente.get();
        } else {
            base = criar(todas, nomeValido(nome), papel == null || papel == Papel.PROTAGONISTA ? Papel.COADJUVANTE : papel);
        }
        Pessoa atualizada = base;
        if (papel != null && papel != Papel.PROTAGONISTA && !base.protagonista()) {
            atualizada = atualizada.comPapel(papel);
        }
        if (relacao != null && relacao != Relacao.INDEFINIDA && relacao != Relacao.PROTAGONISTA && !base.protagonista()) {
            atualizada = atualizada.comRelacao(relacao);
        }
        if (arquetipo != null && arquetipo != Arquetipo.INDEFINIDO) {
            atualizada = atualizada.comArquetipo(arquetipo);
        }
        if (universoLimpo != null) {
            atualizada = atualizada.comUniverso(universoLimpo);
        }
        repository.salvar(atualizada);
        if (nova) {
            aprendizado.ocorreu(com.jarvis.domain.aprendizado.Evento.PESSOA_NOVA);
        }
        return new Resultado(atualizada, nova);
    }

    /** Define o arquétipo do próprio usuário (o protagonista). */
    public synchronized Pessoa definirMeuArquetipo(Arquetipo arquetipo) {
        if (arquetipo == null || arquetipo == Arquetipo.INDEFINIDO) {
            throw new RegraDeNegocioException("Escolha um destes arquétipos: " + Arquetipo.opcoes() + ".");
        }
        Pessoa atualizada = protagonista().comArquetipo(arquetipo);
        repository.salvar(atualizada);
        return atualizada;
    }

    /** Anota como a pessoa é. Cria a pessoa (relação a descobrir) se ainda não existir. */
    public synchronized Pessoa registrarTraco(String nome, String traco) {
        Pessoa pessoa = obterOuCriar(nome);
        Pessoa atualizada = promoverSeMerecer(pessoa.comTraco(limpar(traco, pessoa.protagonista()), MAXIMO_DE_TRACOS));
        repository.salvar(atualizada);
        aprendizado.ocorreu(com.jarvis.domain.aprendizado.Evento.PESSOA_DETALHE);
        return atualizada;
    }

    /** Anota um costume aprendido. Cria a pessoa (relação a descobrir) se ainda não existir. */
    public synchronized Pessoa registrarCostume(String nome, String costume) {
        Pessoa pessoa = obterOuCriar(nome);
        Pessoa atualizada = promoverSeMerecer(pessoa.comCostume(limpar(costume, pessoa.protagonista()), MAXIMO_DE_COSTUMES));
        repository.salvar(atualizada);
        aprendizado.ocorreu(com.jarvis.domain.aprendizado.Evento.PESSOA_DETALHE);
        return atualizada;
    }

    public Pessoa registrarInteracao(String nome, String resumo, Tom tom, String origem) {
        return registrarInteracao(nome, resumo, tom, origem, Instant.now(clock));
    }

    /** Anota um momento com a pessoa. Cria a pessoa (relação a descobrir) se ainda não existir. */
    public synchronized Pessoa registrarInteracao(String nome, String resumo, Tom tom, String origem, Instant quando) {
        Pessoa pessoa = obterOuCriar(nome);
        if (pessoa.protagonista()) {
            throw new RegraDeNegocioException("Uma interação acontece entre você e outra pessoa. Diga com quem foi.");
        }
        Interacao interacao = new Interacao(quando, limpar(resumo, false), tom == null ? Tom.NEUTRO : tom,
                origem == null || origem.isBlank() ? "conversa" : origem);
        Pessoa atualizada = promoverSeMerecer(pessoa.comInteracao(interacao, MAXIMO_DE_INTERACOES));
        repository.salvar(atualizada);
        aprendizado.ocorreu(com.jarvis.domain.aprendizado.Evento.PESSOA_DETALHE);
        return atualizada;
    }

    /**
     * Figurante vira coadjuvante ao aparecer três vezes em pelo menos dois dias diferentes, ou ao
     * acumular três detalhes (traços e costumes). Nunca rebaixa ninguém.
     */
    private Pessoa promoverSeMerecer(Pessoa p) {
        if (p.papel() != Papel.FIGURANTE) {
            return p;
        }
        if (p.tracos().size() + p.costumes().size() >= INTERACOES_PARA_VIRAR_COADJUVANTE) {
            return p.comPapel(Papel.COADJUVANTE);
        }
        if (p.interacoes().size() < INTERACOES_PARA_VIRAR_COADJUVANTE) {
            return p;
        }
        long dias = p.interacoes().stream().map(i -> i.quando().atZone(zona()).toLocalDate()).distinct().count();
        return dias >= 2 ? p.comPapel(Papel.COADJUVANTE) : p;
    }

    public synchronized Pessoa esquecer(String referencia) {
        Pessoa pessoa = localizar(repository.listarTodas(), referencia)
                .orElseThrow(() -> new PessoaNaoEncontradaException(referencia));
        if (pessoa.protagonista()) {
            throw new RegraDeNegocioException("Não removo o protagonista (você). Se quiser, esqueça os detalhes um a um.");
        }
        return repository.remover(pessoa.id()).orElse(pessoa);
    }

    // --- Consulta -------------------------------------------------------------------------

    /** O usuário como protagonista; é criado na primeira vez. */
    public synchronized Pessoa protagonista() {
        return repository.listarTodas().stream().filter(Pessoa::protagonista).findFirst().orElseGet(() -> {
            Pessoa nova = novaProtagonista();
            repository.salvar(nova);
            return nova;
        });
    }

    public Optional<Pessoa> buscar(String referencia) {
        return localizar(repository.listarTodas(), referencia);
    }

    /** Todas as pessoas (o protagonista primeiro), as mais recentes depois. */
    public List<Pessoa> listar() {
        return repository.listarTodas().stream()
                .sorted(Comparator.comparing((Pessoa p) -> !p.protagonista())
                        .thenComparing(PessoaService::ultimoContato, Comparator.reverseOrder())
                        .thenComparing(Pessoa::id))
                .toList();
    }

    public Dinamica dinamica(Pessoa pessoa) {
        Instant agora = Instant.now(clock);
        List<Interacao> ordenadas = pessoa.interacoes().stream().sorted(Comparator.comparing(Interacao::quando)).toList();
        int positivas = 0;
        int neutras = 0;
        int tensas = 0;
        for (Interacao i : ordenadas) {
            switch (i.tom()) {
                case POSITIVO -> positivas++;
                case NEUTRO -> neutras++;
                case TENSO -> tensas++;
            }
        }
        Long dias = ordenadas.isEmpty() ? null : Math.max(0, Duration.between(ordenadas.get(ordenadas.size() - 1).quando(), agora).toDays());
        Double intervalo = null;
        if (ordenadas.size() >= 3) {
            long total = Duration.between(ordenadas.get(0).quando(), ordenadas.get(ordenadas.size() - 1).quando()).toDays();
            intervalo = (double) total / (ordenadas.size() - 1);
        }
        boolean atrasada = dias != null && ordenadas.size() >= 3 && intervalo != null
                && dias > Math.max(21, 2.5 * intervalo);
        return new Dinamica(ordenadas.size(), positivas, neutras, tensas, dias, intervalo, tendencia(ordenadas), atrasada,
                horarioTipico(ordenadas));
    }

    /** Evidência mínima para o Jarvis afirmar um hábito: pouca coisa não é rotina, é coincidência. */
    public static final int REGISTROS_PARA_AFIRMAR_HABITO = 6;
    public static final int DIAS_DIFERENTES_PARA_AFIRMAR_HABITO = 4;
    public static final int DIAS_DE_HISTORICO_PARA_AFIRMAR_HABITO = 14;

    /**
     * Faixa de 3 horas e tipo de dia em que a pessoa mais aparece. Só afirma com muita certeza: 6 ou mais registros, em 4 ou mais
     * dias diferentes, ao longo de 14 dias ou mais, com 80% no mesmo tipo de dia e 60% na mesma faixa. Sem isso devolve {@code null}
     * (o Jarvis não fala de hábito). Quando afirma, diz em quantos registros se baseia.
     */
    private String horarioTipico(List<Interacao> interacoes) {
        if (interacoes.size() < REGISTROS_PARA_AFIRMAR_HABITO) {
            return null;
        }
        java.util.Set<java.time.LocalDate> diasVistos = new java.util.HashSet<>();
        Instant primeira = interacoes.get(0).quando();
        Instant ultima = primeira;
        for (Interacao i : interacoes) {
            diasVistos.add(i.quando().atZone(zona()).toLocalDate());
            primeira = i.quando().isBefore(primeira) ? i.quando() : primeira;
            ultima = i.quando().isAfter(ultima) ? i.quando() : ultima;
        }
        if (diasVistos.size() < DIAS_DIFERENTES_PARA_AFIRMAR_HABITO
                || Duration.between(primeira, ultima).toDays() < DIAS_DE_HISTORICO_PARA_AFIRMAR_HABITO) {
            return null;
        }
        int[] porFaixa = new int[8];
        int diasUteis = 0;
        for (Interacao i : interacoes) {
            ZonedDateTime t = i.quando().atZone(zona());
            porFaixa[t.getHour() / 3]++;
            if (t.getDayOfWeek().getValue() <= 5) {
                diasUteis++;
            }
        }
        int melhor = 0;
        for (int f = 1; f < 8; f++) {
            if (porFaixa[f] > porFaixa[melhor]) {
                melhor = f;
            }
        }
        double total = interacoes.size();
        String dia = diasUteis / total >= 0.8 ? "em dias úteis" : (total - diasUteis) / total >= 0.8 ? "nos fins de semana" : "";
        String faixa = porFaixa[melhor] / total >= 0.6 ? "por volta das " + (melhor * 3) + "h às " + (melhor * 3 + 3) + "h" : "";
        String texto = (dia + (dia.isEmpty() || faixa.isEmpty() ? "" : ", ") + faixa).strip();
        return texto.isEmpty() ? null : texto + " (visto em " + interacoes.size() + " registros, em " + diasVistos.size() + " dias diferentes)";
    }

    private static String tendencia(List<Interacao> ordenadas) {
        if (ordenadas.size() < 6) {
            return "sem dados suficientes";
        }
        int meio = ordenadas.size() - 5;
        double antes = parteTensa(ordenadas.subList(Math.max(0, meio - 5), meio));
        double agora = parteTensa(ordenadas.subList(meio, ordenadas.size()));
        if (agora - antes >= 0.3) {
            return "esfriando";
        }
        if (antes - agora >= 0.3) {
            return "melhorando";
        }
        return "estável";
    }

    private static double parteTensa(List<Interacao> lista) {
        return lista.isEmpty() ? 0 : (double) lista.stream().filter(i -> i.tom() == Tom.TENSO).count() / lista.size();
    }

    /** Ficha completa de uma pessoa, em texto. */
    public String ficha(Pessoa p) {
        StringBuilder t = new StringBuilder();
        t.append(p.id()).append(" | ").append(p.nome()).append(" | ").append(p.relacao().titulo())
                .append(" | ").append(p.papel().titulo())
                .append(" | Arquétipo: ").append(descreverArquetipo(p.arquetipo())).append('\n');
        if (!p.universo().isBlank()) {
            t.append("Universo: ").append(p.universo()).append('\n');
        }
        if (!p.tracos().isEmpty()) {
            t.append("Traços: ").append(String.join("; ", p.tracos())).append('\n');
        }
        if (!p.costumes().isEmpty()) {
            t.append("Costumes: ").append(String.join("; ", p.costumes())).append('\n');
        }
        if (!p.protagonista()) {
            Dinamica d = dinamica(p);
            t.append("Interações: ").append(d.total()).append(" (").append(d.positivas()).append(" boas, ")
                    .append(d.neutras()).append(" neutras, ").append(d.tensas()).append(" tensas). Tendência: ")
                    .append(d.tendencia()).append('.');
            if (d.diasDesdeAUltima() != null) {
                t.append(" Último contato ").append(quandoFoi(d.diasDesdeAUltima())).append('.');
            }
            if (d.horarioTipico() != null) {
                t.append(" Costuma aparecer ").append(d.horarioTipico()).append('.');
            }
            if (d.intervaloMedioEmDias() != null) {
                t.append(" Costumam se falar a cada ").append(Math.round(d.intervaloMedioEmDias())).append(" dias.");
            }
            if (d.atrasada()) {
                t.append(" Está mais tempo sem contato do que o normal.");
            }
            t.append('\n');
            List<Interacao> recentes = p.interacoes().stream().sorted(Comparator.comparing(Interacao::quando).reversed()).limit(3).toList();
            for (Interacao i : recentes) {
                t.append("- ").append(DIA.format(i.quando().atZone(zona()))).append(" (").append(i.tom().adjetivo())
                        .append(", ").append(i.origem()).append("): ").append(i.resumo()).append('\n');
            }
        }
        return t.toString().stripTrailing();
    }

    /**
     * Visão geral para o prompt do General: o protagonista e as pessoas mais ativas, em poucas
     * linhas, cortada em {@code limiteDeCaracteres}.
     */
    public String panorama(int limiteDeCaracteres) {
        List<Pessoa> todas = listar();
        if (todas.isEmpty() || (todas.size() == 1 && todas.get(0).protagonista() && semDetalhes(todas.get(0)))) {
            return "Ainda não conheço as pessoas ao redor do usuário nem o arquétipo dele.";
        }
        StringBuilder t = new StringBuilder();
        int omitidas = 0;
        List<Pessoa> figurantes = new ArrayList<>();
        for (Pessoa p : todas) {
            if (p.papel() == Papel.FIGURANTE) {
                figurantes.add(p);
                continue;
            }
            String linha = linhaDoPanorama(p);
            if (t.length() + linha.length() > limiteDeCaracteres) {
                omitidas++;
                continue;
            }
            t.append(linha);
        }
        if (!figurantes.isEmpty()) {
            String linha = linhaDosFigurantes(figurantes);
            if (t.length() + linha.length() <= limiteDeCaracteres) {
                t.append(linha);
            } else {
                omitidas += figurantes.size();
            }
        }
        if (omitidas > 0) {
            t.append("(+").append(omitidas).append(" pessoas omitidas; use consultarPessoas)\n");
        }
        return t.toString().stripTrailing();
    }

    /** Figurantes em uma linha só: quem são e quando costumam aparecer (isso mostra a rotina). */
    private String linhaDosFigurantes(List<Pessoa> figurantes) {
        List<String> itens = figurantes.stream()
                .sorted(Comparator.comparingInt((Pessoa p) -> p.interacoes().size()).reversed().thenComparing(Pessoa::id))
                .limit(8)
                .map(p -> {
                    String horario = dinamica(p).horarioTipico();
                    return horario == null ? p.nome() : p.nome() + " (" + horario + ")";
                })
                .toList();
        return "- Figurantes (pessoas de passagem): " + String.join("; ", itens)
                + (figurantes.size() > 8 ? "; e mais " + (figurantes.size() - 8) : "") + ".\n";
    }

    private static boolean semDetalhes(Pessoa p) {
        return p.arquetipo() == Arquetipo.INDEFINIDO && p.universo().isBlank() && p.tracos().isEmpty() && p.costumes().isEmpty();
    }

    private String linhaDoPanorama(Pessoa p) {
        StringBuilder l = new StringBuilder("- ");
        if (p.protagonista()) {
            l.append("O usuário (").append(p.nome()).append(", o protagonista)");
        } else {
            l.append(p.nome()).append(" (").append(p.relacao().titulo())
                    .append(p.papel() == Papel.PRINCIPAL ? ", personagem principal" : "").append(')');
        }
        if (p.arquetipo() != Arquetipo.INDEFINIDO) {
            l.append(", arquétipo ").append(p.arquetipo().titulo());
        }
        l.append(':');
        if (!p.universo().isBlank()) {
            l.append(" universo: ").append(p.universo()).append('.');
        }
        if (!p.tracos().isEmpty()) {
            l.append(" traços: ").append(String.join(", ", ultimos(p.tracos(), 3))).append('.');
        }
        if (!p.costumes().isEmpty()) {
            l.append(" costumes: ").append(String.join("; ", ultimos(p.costumes(), 3))).append('.');
        }
        if (!p.protagonista()) {
            Dinamica d = dinamica(p);
            if (d.horarioTipico() != null) {
                l.append(" costuma aparecer ").append(d.horarioTipico()).append('.');
            }
            if (d.diasDesdeAUltima() != null) {
                l.append(" último contato ").append(quandoFoi(d.diasDesdeAUltima()));
                if (d.tensas() > 0 && !"sem dados suficientes".equals(d.tendencia())) {
                    l.append(", relação ").append(d.tendencia());
                }
                l.append('.');
            }
        }
        return l.append('\n').toString();
    }

    // --- Perguntas ------------------------------------------------------------------------

    /** Tudo o que o Jarvis ainda não sabe e faria diferença saber. Quem filtra é o {@link Indagador}. */
    public List<Pergunta> perguntas() {
        List<Pergunta> perguntas = new ArrayList<>();
        for (Pessoa p : listar()) {
            if (p.protagonista()) {
                if (p.arquetipo() == Arquetipo.INDEFINIDO) {
                    perguntas.add(new Pergunta("protagonista:arquetipo", 0,
                            "Qual destes arquétipos mais parece você hoje: " + Arquetipo.opcoes()
                                    + "? Vale escolher o principal e, se quiser, o que aparece quando você está sob pressão."));
                }
                continue;
            }
            if (p.papel() == Papel.FIGURANTE) {
                continue; // figurante não recebe perguntas; se aparecer mais, vira coadjuvante e passa a receber
            }
            Dinamica d = dinamica(p);
            if (p.papel() == Papel.COADJUVANTE && d.total() >= INTERACOES_PARA_PERGUNTAR_SE_E_PRINCIPAL) {
                perguntas.add(new Pergunta("pessoa:" + p.id() + ":papel", 4,
                        p.nome() + " aparece muito na sua vida (" + d.total() + " interações registradas). É um personagem principal para você?"));
            }
            if (p.relacao() == Relacao.INDEFINIDA) {
                perguntas.add(new Pergunta("pessoa:" + p.id() + ":relacao", 1,
                        "Quem é " + p.nome() + " para você (família, amizade, trabalho...)?"));
            }
            List<Interacao> ultimas = p.interacoes().stream().sorted(Comparator.comparing(Interacao::quando).reversed()).limit(5).toList();
            long tensasRecentes = ultimas.stream().filter(i -> i.tom() == Tom.TENSO).count();
            if (tensasRecentes >= 2 && p.costumes().isEmpty()) {
                perguntas.add(new Pergunta("pessoa:" + p.id() + ":tensao", 2,
                        "As últimas conversas com " + p.nome() + " ficaram tensas. O que costuma acontecer antes: um horário, um assunto, um cansaço?"));
            }
            if (d.atrasada() && (p.relacao() == Relacao.FAMILIA || p.relacao() == Relacao.PARCEIRO || p.relacao() == Relacao.AMIGO)) {
                perguntas.add(new Pergunta("pessoa:" + p.id() + ":atraso", 3,
                        "Faz " + d.diasDesdeAUltima() + " dias que você não fala com " + p.nome()
                                + ", mais do que o normal entre vocês. Quer que eu lembre você de procurar?"));
            }
            if (p.arquetipo() == Arquetipo.INDEFINIDO && (d.total() >= 2 || !p.tracos().isEmpty() || !p.costumes().isEmpty())) {
                String descricao = String.join(" ", p.tracos()) + " " + String.join(" ", p.costumes()) + " " + p.universo();
                Optional<Arquetipo> sugerido = Arquetipo.sugerir(descricao);
                perguntas.add(sugerido
                        .map(a -> new Pergunta("pessoa:" + p.id() + ":arquetipo", 4, "Pelo que você me contou, " + p.nome()
                                + " parece o arquétipo " + a.titulo() + " (busca " + a.desejo() + "). Faz sentido?"))
                        .orElseGet(() -> new Pergunta("pessoa:" + p.id() + ":arquetipo", 4,
                                "Como você descreveria " + p.nome() + " em poucas palavras? Com isso eu tento achar o arquétipo.")));
            }
            if (p.universo().isBlank() && d.total() >= 1) {
                perguntas.add(new Pergunta("pessoa:" + p.id() + ":universo", 5,
                        "O que " + p.nome() + " está vivendo agora (trabalho, família, metas)? Isso me ajuda a entender como reage a você."));
            }
        }
        return perguntas;
    }

    // --- Apoio ----------------------------------------------------------------------------

    private Pessoa obterOuCriar(String nome) {
        List<Pessoa> todas = repository.listarTodas();
        Optional<Pessoa> existente = localizar(todas, nome);
        if (existente.isPresent()) {
            return existente.get();
        }
        if (ehApelidoDoUsuario(nome)) {
            return protagonistaDe(todas);
        }
        Pessoa nova = criar(todas, nomeValido(nome), Papel.FIGURANTE);
        repository.salvar(nova);
        return nova;
    }

    private Pessoa protagonistaDe(List<Pessoa> todas) {
        return todas.stream().filter(Pessoa::protagonista).findFirst().orElseGet(() -> {
            Pessoa nova = novaProtagonista();
            repository.salvar(nova);
            return nova;
        });
    }

    private Pessoa novaProtagonista() {
        return new Pessoa(ID_PROTAGONISTA, nomeDoUsuario, Relacao.PROTAGONISTA, Papel.PROTAGONISTA, Arquetipo.INDEFINIDO, "",
                List.of(), List.of(), List.of(), Instant.now(clock));
    }

    private Pessoa criar(List<Pessoa> todas, String nome, Papel papel) {
        List<Pessoa> restantes = new ArrayList<>(todas);
        if (papel == Papel.FIGURANTE) {
            // figurantes se renovam sozinhos: ao passar do limite, sai o que não aparece há mais tempo
            List<Pessoa> figurantes = todas.stream().filter(p -> p.papel() == Papel.FIGURANTE)
                    .sorted(Comparator.comparing(PessoaService::ultimoContato)).toList();
            if (figurantes.size() >= MAXIMO_DE_FIGURANTES) {
                repository.remover(figurantes.get(0).id());
                restantes.remove(figurantes.get(0));
            }
        }
        if (restantes.size() >= QUANTIDADE_MAXIMA) {
            throw new RegraDeNegocioException("Já conheço " + QUANTIDADE_MAXIMA + " pessoas. Peça para esquecer alguma antes.");
        }
        return new Pessoa(proximoId(todas), nome, Relacao.INDEFINIDA, papel, Arquetipo.INDEFINIDO, "",
                List.of(), List.of(), List.of(), Instant.now(clock));
    }

    private boolean ehApelidoDoUsuario(String nome) {
        String chave = Textos.normalizar(nome);
        return APELIDOS_DO_USUARIO.contains(chave) || chave.equals(Textos.normalizar(nomeDoUsuario));
    }

    private static String nomeValido(String nome) {
        String limpo = nome == null ? "" : nome.strip().replaceAll("\\s+", " ");
        if (limpo.length() < 2 || limpo.length() > 60) {
            throw new RegraDeNegocioException("Preciso do nome da pessoa (entre 2 e 60 caracteres).");
        }
        if (FiltroDeSegredos.contemSegredo(limpo)) {
            throw new RegraDeNegocioException("Isso parece um dado sensível, não um nome.");
        }
        return limpo;
    }

    /** Valida e normaliza um texto livre sobre alguém. {@code proprioUsuario} dispensa só o filtro de dados sensíveis. */
    private String limpar(String texto, boolean proprioUsuario) {
        String limpo = texto == null ? "" : texto.strip().replaceAll("\\s+", " ");
        if (limpo.length() < 3) {
            throw new RegraDeNegocioException("O texto está vazio ou curto demais.");
        }
        if (limpo.length() > TAMANHO_MAXIMO_DO_TEXTO) {
            throw new RegraDeNegocioException("Texto longo demais (máximo " + TAMANHO_MAXIMO_DO_TEXTO + " caracteres). Resuma.");
        }
        if (FiltroDeSegredos.contemSegredo(limpo)) {
            throw new RegraDeNegocioException("Não guardo senhas, chaves, CPF nem números de cartão.");
        }
        if (bloquearDadosSensiveis && !proprioUsuario) {
            Optional<String> sensivel = FiltroDeDadosSensiveis.encontrar(limpo);
            if (sensivel.isPresent()) {
                throw new RegraDeNegocioException("Não anoto dados sensíveis de terceiros (saúde, vida sexual, religião, política, origem étnica...). "
                        + "Registro como a pessoa age com você, não isso sobre ela. Termo encontrado: \"" + sensivel.get() + "\".");
            }
        }
        return limpo;
    }

    private Optional<Pessoa> localizar(List<Pessoa> todas, String referencia) {
        String chave = Textos.normalizar(referencia);
        if (chave.isEmpty()) {
            return Optional.empty();
        }
        for (Pessoa p : todas) {
            if (p.id().equalsIgnoreCase(referencia.strip())) {
                return Optional.of(p);
            }
        }
        if (ehApelidoDoUsuario(referencia)) {
            return todas.stream().filter(Pessoa::protagonista).findFirst();
        }
        List<Pessoa> iguais = todas.stream().filter(p -> !p.protagonista() && Textos.normalizar(p.nome()).equals(chave)).toList();
        if (iguais.size() == 1) {
            return Optional.of(iguais.get(0));
        }
        List<String> palavrasDaReferencia = List.of(chave.split(" "));
        List<Pessoa> parecidas = iguais.isEmpty() ? todas.stream().filter(p -> !p.protagonista()).filter(p -> {
            List<String> palavrasDoNome = List.of(Textos.normalizar(p.nome()).split(" "));
            return palavrasDoNome.containsAll(palavrasDaReferencia) || palavrasDaReferencia.containsAll(palavrasDoNome);
        }).toList() : iguais;
        if (parecidas.size() > 1) {
            throw new RegraDeNegocioException("Conheço mais de uma pessoa para \"" + referencia + "\": "
                    + parecidas.stream().map(p -> p.id() + " (" + p.nome() + ")").collect(Collectors.joining(", "))
                    + ". Diga o nome completo ou o id.");
        }
        return parecidas.stream().findFirst();
    }

    private static Instant ultimoContato(Pessoa p) {
        return p.interacoes().stream().map(Interacao::quando).max(Comparator.naturalOrder()).orElse(p.criadaEm());
    }

    private static String proximoId(List<Pessoa> existentes) {
        int maior = 0;
        for (Pessoa p : existentes) {
            if (p.id().startsWith("PES-")) {
                try {
                    maior = Math.max(maior, Integer.parseInt(p.id().substring(4)));
                } catch (NumberFormatException ignorado) {
                    // id fora do padrão: não conta
                }
            }
        }
        return "PES-%03d".formatted(maior + 1);
    }

    private static List<String> ultimos(List<String> lista, int quantos) {
        return lista.subList(Math.max(0, lista.size() - quantos), lista.size());
    }

    private static String descreverArquetipo(Arquetipo a) {
        return a == Arquetipo.INDEFINIDO ? "ainda não definido"
                : a.titulo() + " (busca " + a.desejo() + "; sombra: " + a.sombra() + ")";
    }

    private static String quandoFoi(long dias) {
        return dias == 0 ? "hoje" : dias == 1 ? "ontem" : "há " + dias + " dias";
    }

    private ZoneId zona() {
        return clock.getZone();
    }
}
