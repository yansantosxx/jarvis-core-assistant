package com.jarvis.application.service;

import com.jarvis.domain.ambiente.EscutaAmbienteService;
import com.jarvis.domain.conhecimento.ConhecimentoService;
import com.jarvis.domain.backup.ControleDeBackup;
import com.jarvis.domain.diario.DiarioDeConversas;
import com.jarvis.domain.habito.HabitosDeUso;
import com.jarvis.domain.lembrete.FonteDeAvisos;
import com.jarvis.domain.impedimento.ExplicadorDeFalhas;
import com.jarvis.domain.impedimento.RegistroDeImpedimentos;
import com.jarvis.domain.general.FabricaDeGenerais;
import com.jarvis.domain.general.Grupo;
import com.jarvis.domain.general.MontadorDePrompt;
import com.jarvis.domain.general.RoteadorDeIntencao;
import com.jarvis.domain.memoria.MemoriaService;
import com.jarvis.domain.voice.PronunciaDoNome;
import com.jarvis.domain.voice.AtenuadorDeVolume;
import com.jarvis.domain.voice.CatalogoDeVozes;
import com.jarvis.domain.voice.AudioPlayer;
import com.jarvis.domain.voice.MicrophoneRecorder;
import com.jarvis.domain.voice.SpeechToText;
import com.jarvis.domain.voice.TextToSpeech;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Casos de uso do Jarvis, chamados pela interface: conversar com o General, gravar e transcrever
 * a voz do usuário e falar uma resposta. Todos os métodos BLOQUEIAM (rede, microfone, áudio);
 * a interface é responsável por chamá-los fora da thread do JavaFX.
 */
@Service
public class JarvisApplicationService {

    private static final Logger log = LoggerFactory.getLogger(JarvisApplicationService.class);

    private final FabricaDeGenerais generais;
    private final RoteadorDeIntencao roteador;
    private final MontadorDePrompt montador;
    private Avaliador avaliador;
    private final MemoriaService memoria;
    private final ConhecimentoService conhecimento;
    private final LimitesDoPrompt limites;
    private final ContextoPessoalService contextoPessoal;
    private final EscutaAmbienteService escutaAmbiente;
    private final ComandosRapidos comandosRapidos;
    private final DiarioDeConversas diario;
    private final RegistroDeImpedimentos impedimentos;
    private final CatalogoDeVozes vozes;
    private final MicrophoneRecorder microfone;
    private final SpeechToText transcritor;
    private final TextToSpeech sintetizador;
    private final AudioPlayer reprodutor;
    private volatile int geracaoDeFala;
    private final AtenuadorDeVolume atenuador;
    private final HabitosDeUso habitos;
    private final FonteDeAvisos avisos;
    private final com.jarvis.infrastructure.web.ServicoDeWeb web;
    private final com.jarvis.infrastructure.web.PesquisadorPersistente pesquisador;
    private final com.jarvis.domain.agente.Coordenador coordenador;
    private final ExemplosDeTreino exemplos;
    /** O último par pergunta/resposta (e os assuntos) que o usuário pode aprovar ou corrigir para o treino. */
    private volatile UltimoTurno ultimoTurno;
    private com.jarvis.domain.aprendizado.Aprendizado aprendizado = com.jarvis.domain.aprendizado.Aprendizado.NENHUM;
    private PainelDeAprendizado painel;
    private com.jarvis.domain.documento.RascunhoDoDocumento rascunhoDeDocumento;

    /** Liga o registro do aprendizado e o painel que o analisa (opcionais: sem eles o Jarvis funciona igual, só não mede). */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void conectarAprendizado(com.jarvis.domain.aprendizado.RegistroDeAprendizado registro, PainelDeAprendizado painel) {
        this.aprendizado = registro;
        this.painel = painel;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void conectarAvaliador(Avaliador avaliador) {
        this.avaliador = avaliador;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void conectarDocumentos(com.jarvis.domain.documento.RascunhoDoDocumento rascunho) {
        this.rascunhoDeDocumento = rascunho;
    }

    private record UltimoTurno(String pergunta, String resposta, java.util.List<String> grupos) {
    }
    /** A última pergunta de assunto próprio: "pesquisa isso" depois dela pesquisa essa pergunta. */
    private volatile String perguntaAnterior = "";
    /** Quem quer saber em que passo o Jarvis está (a interface mostra "pesquisando na web..."). */
    private volatile java.util.function.Consumer<String> ouvinteDeProgresso = m -> { };

    public JarvisApplicationService(FabricaDeGenerais generais, RoteadorDeIntencao roteador, MontadorDePrompt montador,
                                    MemoriaService memoria,
                                    ConhecimentoService conhecimento, LimitesDoPrompt limites,
                                    ContextoPessoalService contextoPessoal, EscutaAmbienteService escutaAmbiente,
                                    MicrophoneRecorder microfone, SpeechToText transcritor,
                                    TextToSpeech sintetizador, AudioPlayer reprodutor,
                                    AtenuadorDeVolume atenuador, DiarioDeConversas diario, ControleDeBackup backup,
                                    RegistroDeImpedimentos impedimentos, CatalogoDeVozes vozes,
                                    HabitosDeUso habitos, FonteDeAvisos avisos,
                                    com.jarvis.infrastructure.web.ServicoDeWeb web,
                                    com.jarvis.domain.agente.Coordenador coordenador, ExemplosDeTreino exemplos) {
        this.exemplos = exemplos;
        this.web = web;
        this.coordenador = coordenador;
        this.pesquisador = new com.jarvis.infrastructure.web.PesquisadorPersistente(web);
        this.habitos = habitos;
        this.avisos = avisos;
        this.impedimentos = impedimentos;
        this.vozes = vozes;
        this.generais = generais;
        this.roteador = roteador;
        this.montador = montador;
        this.memoria = memoria;
        this.conhecimento = conhecimento;
        this.limites = limites;
        this.contextoPessoal = contextoPessoal;
        this.escutaAmbiente = escutaAmbiente;
        this.comandosRapidos = new ComandosRapidos(escutaAmbiente, backup, () -> impedimentos.resumo(8), vozes);
        this.diario = diario;
        this.microfone = microfone;
        this.transcritor = transcritor;
        this.sintetizador = sintetizador;
        this.reprodutor = reprodutor;
        this.atenuador = atenuador;
    }

    /** Envia a mensagem ao General Jarvis (que aciona os Tenentes se precisar) e devolve a resposta. */
    private static final java.util.regex.Pattern RUIDO_DO_WHISPER = java.util.regex.Pattern.compile("\\[[^\\]]*]|\\([^)]*\\)|[♪♫*]+");

    public String conversar(String mensagem) {
        if (mensagem == null || mensagem.isBlank()) {
            throw new IllegalArgumentException("Digite ou diga alguma coisa.");
        }
        log.debug("Mensagem para o General: {} caracteres", mensagem.length());
        String pergunta = mensagem.trim();
        // o Whisper escreve ruído como "[Som de futebol]" ou "(música)": isso não é pedido e não vai ao modelo
        String semRuido = RUIDO_DO_WHISPER.matcher(pergunta).replaceAll(" ").replaceAll("\\s+", " ").strip();
        if (!semRuido.matches("(?s).*\\p{L}.*")) {
            return "Só ouvi barulho, não entendi um pedido. Pode repetir?";
        }
        pergunta = semRuido;
        if (PedidosPorTexto.pedidoDeCapacidades(pergunta)) {
            return CAPACIDADES;
        }
        if (PedidosPorTexto.pedidoSobreMim(pergunta)) {
            return oQueSeiSobreOUsuario();
        }
        // "cala a boca", "silêncio", "para de falar": corta a voz na hora, sem modelo
        if (PedidosPorTexto.pedidoParaCalar(pergunta)) {
            interromperFala();
            return "Calado.";
        }
        // comandos de controle do próprio Jarvis (ex.: ligar a escuta ambiente) não passam pelo modelo: são instantâneos e não erram
        Optional<String> resposta = comandosRapidos.interpretar(pergunta);
        if (resposta.isPresent()) {
            return resposta.get();
        }
        // aprovar ou corrigir a última resposta para o treino futuro: não passa pelo modelo e só guarda se você mandar
        Optional<String> treino = tratarExemploDeTreino(pergunta);
        if (treino.isPresent()) {
            return treino.get();
        }
        // "faça o teste de inteligência": perguntas fixas direto ao modelo, sem mexer na conversa nem nas suas memórias
        if (avaliador != null && PedidosPorTexto.pedidoDeTesteDeInteligencia(pergunta)) {
            try {
                return avaliador.executarERelatar(this::progresso);
            } catch (RuntimeException e) {
                log.warn("O teste de inteligência falhou", e);
                return "Não consegui rodar o teste: " + com.jarvis.domain.impedimento.ExplicadorDeFalhas.explicar(e).texto();
            }
        }
        // "quanto você aprendeu?" / "vale a pena continuar o treinamento?": os números vêm do registro, sem passar pelo modelo
        Optional<String> analise = tratarAnalise(pergunta);
        if (analise.isPresent()) {
            return analise.get();
        }
        // quem fez o chamado por voz (se foi por voz): o dono, ou uma voz desconhecida que pode se apresentar
        Optional<com.jarvis.domain.ambiente.EscutaAmbienteService.QuemChamou> quem =
                escutaAmbiente.consumirQuemChamou(java.time.Duration.ofSeconds(30));
        if (quem.isPresent()) {
            try {
                boolean juntoComUmPedido = pergunta.split("\\s+").length > 12;   // "essa é a minha voz, ... me ajude a listar...": ensina e também responde
                if (PedidosPorTexto.essaEMinhaVoz(pergunta)) {
                    String confirmacao = escutaAmbiente.ensinarMinhaVoz(quem.get());
                    aprendizado.ocorreu(com.jarvis.domain.aprendizado.Evento.VOZ_APRENDIDA);
                    return juntoComUmPedido ? confirmacao + "\n\n" + conversar(pergunta) : confirmacao;
                }
                Optional<String> deQuem = PedidosPorTexto.essaVozEDe(pergunta);
                if (deQuem.isPresent()) {
                    String confirmacao = escutaAmbiente.ensinarVozDe(quem.get(), deQuem.get());
                    aprendizado.ocorreu(com.jarvis.domain.aprendizado.Evento.VOZ_APRENDIDA);
                    return juntoComUmPedido ? confirmacao + "\n\n" + conversar(pergunta) : confirmacao;
                }
            } catch (com.jarvis.domain.RegraDeNegocioException e) {
                return e.getMessage();
            }
        }
        // "eu sou o Ian": é o dono se apresentando. Guarda o nome (memória e ficha) e aprende a voz, em vez de tratá-lo como visita
        Optional<String> nomeDoDono = ApresentacaoPorVoz.nomeDoDono(pergunta);
        if (nomeDoDono.isPresent() && pergunta.split("\\s+").length <= 12) {
            Optional<String> atual = contextoPessoal.nomeDoDono();
            boolean mesmoNome = atual.map(n -> ApresentacaoPorVoz.mesmoNome(n, nomeDoDono.get())).orElse(false);
            boolean vozDoDono = quem.isEmpty() || quem.get().falante() == com.jarvis.domain.ambiente.Falante.USUARIO;
            if (atual.isEmpty() || mesmoNome || vozDoDono) {
                return registrarDono(nomeDoDono.get(), quem);
            }
        }
        Optional<String> nomeConhecido = quem.flatMap(q -> q.nome() != null ? Optional.of(q.nome())
                : q.rotulo() == null ? Optional.<String>empty() : escutaAmbiente.nomeDaVoz(q.rotulo()));
        if (quem.isPresent() && quem.get().falante() != com.jarvis.domain.ambiente.Falante.USUARIO && nomeConhecido.isEmpty()) {
            Optional<String> apresentacao = ApresentacaoPorVoz.nomeDe(pergunta);
            if (apresentacao.isPresent()) {
                try {
                    escutaAmbiente.ensinarVozDe(quem.get(), apresentacao.get());
                    aprendizado.ocorreu(com.jarvis.domain.aprendizado.Evento.VOZ_APRENDIDA);
                    return "Prazer, " + apresentacao.get() + "! Guardei a sua voz e vou reconhecer você sempre, inclusive depois de reabrir o Jarvis. Em que posso ajudar?";
                } catch (RuntimeException e) {
                    log.warn("Não consegui registrar a voz apresentada: {}", e.getMessage());
                }
            }
        }
        String anotado = anotarAutomaticamente(pergunta, quem, nomeConhecido);
        Previa previa = pesquisaPrevia(pergunta);
        String paraOModelo = pergunta + notaParaOModelo(quem, nomeConhecido, anotado, ehONomeDoDono(nomeConhecido)) + previa.instrucao();
        com.jarvis.domain.general.TurnoDeConversa.reiniciar();
        try {
            // 1) quais Tenentes esta mensagem pede (sem modelo); 2) só o contexto que eles usam; 3) um General equipado só com eles
            Set<Grupo> grupos = comDocumentoEmAndamento(roteador.rotear(pergunta));
            boolean plano = false;
            // só Pessoas, Memória ou Conhecimento (ex.: "a minha avó" é uma pessoa cadastrada) não é pedido de ferramenta: o objetivo manda
            if (!previa.ativa() && java.util.EnumSet.of(Grupo.PESSOAS, Grupo.MEMORIA, Grupo.CONHECIMENTO).containsAll(grupos)) {
                Optional<String> alvo = PedidosPorTexto.objetivo(pergunta);
                if (alvo.isPresent()) {
                    // um objetivo no mundo ("quero vender o apartamento"): pesquisa como se faz, anota a meta e marca o primeiro passo
                    previa = pesquisaDeObjetivo(alvo.get());
                    plano = true;
                    java.util.EnumSet<Grupo> doPlano = java.util.EnumSet.of(Grupo.MEMORIA, Grupo.LEMBRETES);
                    if (grupos.contains(Grupo.PESSOAS)) {
                        doPlano.add(Grupo.PESSOAS);
                    }
                    grupos = doPlano;
                    paraOModelo = pergunta + notaParaOModelo(quem, nomeConhecido, anotado, ehONomeDoDono(nomeConhecido)) + previa.instrucao();
                }
            }
            boolean conversaLivre = grupos.isEmpty();
            boolean precisaDePessoas = true; // as pessoas da vida do usuário entram em toda conversa: importam para a rotina e para todo o resto
            ContextoPessoalService.ContextoPessoal pessoal = precisaDePessoas ? contextoPessoal.montar() : null;
            String documentos = conversaLivre || grupos.contains(Grupo.CONHECIMENTO) ? contextoDosDocumentos(pergunta) : null;
            MontadorDePrompt.Contexto contextoDoPrompt = new MontadorDePrompt.Contexto(
                    memoria.perfil(limites.caracteresDoPerfil()), documentos,
                    pessoal == null ? null : pessoal.pessoas(), pessoal == null ? null : pessoal.rotinas(),
                    pessoal == null ? null : pessoal.perguntas(),
                    conversaLivre || grupos.contains(Grupo.LEMBRETES) ? habitos.resumo() : null);
            String sistema = montador.montar(grupos, contextoDoPrompt);
            boolean pensarFundo = (conversaLivre || grupos.equals(Set.of(Grupo.CONHECIMENTO))) && PedidosPorTexto.exigeRaciocinio(pergunta);
            if (pensarFundo && sistema.contains("/no_think")) {
                // pergunta difícil (conta, comparação, análise): deixa o qwen3 raciocinar antes de responder; o resto segue rápido
                sistema = sistema.replace("/no_think", "/think");
                log.debug("Raciocínio ligado para esta pergunta");
            }
            log.debug("Grupos de ferramentas: {}; instruções: {} caracteres", grupos, sistema.length());
            String texto;
            progresso(pensarFundo ? "Pensando fundo..." : "Pensando...");
            if (coordenador != null && !plano && com.jarvis.domain.agente.Coordenador.precisaDeVarios(grupos, previa.ativa() && !previa.dossie().isBlank())) {
                // o pedido toca em mais de um assunto (ex.: achar o jogo na web e marcar na agenda): agentes especialistas, coordenados
                progresso("Agentes trabalhando...");
                com.jarvis.domain.agente.Coordenador.Resultado r = coordenador.coordenar(pergunta, grupos,
                        previa.dossie().isBlank() ? null : previa.dossie(),
                        g -> montador.montar(g, contextoDoPrompt));
                log.info("Agentes acionados: {}", r.relatorios().stream().map(x -> x.agente().rotulo() + (x.falhou() ? "(falhou)" : "")).toList());
                texto = r.texto();
            } else {
                texto = generais.para(grupos).conversar(paraOModelo, sistema);
            }
            texto = semPensamento(texto);
            if (pareceNarracaoDeFerramenta(texto)) {
                // o modelo pequeno anunciou a ferramenta ("posso chamar a função...") em vez de usá-la: manda executar, uma vez só
                log.warn("O modelo narrou a ferramenta em vez de executar: {}", texto);
                com.jarvis.domain.general.TurnoDeConversa.reiniciar();
                texto = generais.para(grupos).conversar(paraOModelo
                        + "\n(Execute agora a ferramenta necessária, sem pedir permissão e sem descrever o que vai fazer; depois responda com o resultado.)", sistema);
                if (pareceNarracaoDeFerramenta(texto)) {
                    String motivo = "o modelo local só descreveu a ferramenta em vez de executá-la";
                    String passo = "Peça de forma mais direta (por exemplo: \"anote que eu sou o criador do Jarvis\"). Se repetir, o modelo local é pequeno para esse pedido.";
                    impedimentos.registrar("cérebro", pergunta, motivo, passo);
                    return "Não consegui fazer isso sozinho: " + motivo + ". " + passo;
                }
            }
            if (previa.ativa()) {
                texto = finalizarRespostaDaWeb(texto, previa, paraOModelo, grupos, sistema);
            }
            if (pareceChamadaDeFerramentaEscritaComoTexto(texto)) {
                // uma segunda chance: conversa livre (pergunta de conhecimento) pede só texto; pedido de ação pede para executar de verdade
                log.warn("O modelo escreveu uma chamada de ferramenta como texto; tentando de novo uma vez: {}", texto);
                com.jarvis.domain.general.TurnoDeConversa.reiniciar();
                texto = generais.para(grupos).conversar(paraOModelo + (conversaLivre
                        ? "\n(Responda agora em português, em texto corrido e sem JSON, explicando a pergunta com o que você sabe; não chame ferramenta. Se não tiver certeza de algum ponto, diga isso.)"
                        : "\n(Execute a ferramenta de verdade, sem escrever o comando como texto; depois responda com o resultado em português.)"), sistema);
            }
            if (pareceChamadaDeFerramentaEscritaComoTexto(texto)) {
                // modelo pequeno às vezes ESCREVE a chamada ({"name": ...}) em vez de executá-la: nada foi feito, e dizer isso é o honesto
                log.warn("O modelo escreveu uma chamada de ferramenta como texto: {}", texto);
                String motivo = "o modelo local escreveu o comando como texto em vez de executá-lo";
                String passo = "Tente de novo em uma frase curta e direta (por exemplo: \"a voz a era minha namorada\"). Se repetir, o modelo local é pequeno para esse pedido.";
                impedimentos.registrar("cérebro", pergunta, motivo, passo);
                return "Não consegui fazer isso: " + motivo + ", então nada foi feito. " + passo;
            }
            lembrarPergunta(pergunta);
            aprendizado.ocorreu(com.jarvis.domain.aprendizado.Evento.CONVERSA);
            ultimoTurno = new UltimoTurno(pergunta, texto, grupos.stream().map(Enum::name).sorted().toList());
            diario.registrarMensagemDoUsuario(pergunta); // palavras-chave em disco; nunca falha
            registrarHabito(grupos);
            if (rascunhoDeDocumento != null && rascunhoDeDocumento.ativo() && !texto.contains("cancelar documento")) {
                // há um orçamento ou proposta em andamento: a frase seguinte do usuário vai para ele, então ele precisa saber disso
                texto = texto + "\n\nDocumento em andamento: responda à pergunta acima, diga \"pular\" para o que não quiser ou \"cancelar documento\" para sair.";
            }
            return texto;
        } catch (RuntimeException e) {
            // se o modelo falhou, o usuário não fica com a música baixa e ouve o que houve e o que fazer, não um erro cru
            atenuador.restaurar();
            log.warn("A conversa falhou", e);
            ExplicadorDeFalhas.Explicacao explicacao = ExplicadorDeFalhas.explicar(e);
            impedimentos.registrar("cérebro", pergunta, explicacao.motivo(), explicacao.proximoPasso());
            return explicacao.texto();
        } finally {
            com.jarvis.domain.general.TurnoDeConversa.encerrar();
        }
    }

    private static final java.util.regex.Pattern NARRACAO = java.util.regex.Pattern.compile(
            "(?iu)\\b(?:posso|vou|preciso|devo|poderia|irei)\\s+(?:chamar|usar|executar|acionar|utilizar)\\s+(?:a\\s+|uma\\s+)?(?:fun[çc][ãa]o|ferramenta)\\b");

    /** O modelo diz que "pode chamar a função X" em vez de chamá-la. */
    static boolean pareceNarracaoDeFerramenta(String resposta) {
        return resposta != null && NARRACAO.matcher(resposta).find();
    }

    /** O que o Jarvis faz DE VERDADE (cada linha tem uma ferramenta por trás); nada de extrato de banco nem venda de imóvel. */
    static final String CAPACIDADES = """
            Isto eu faço de verdade, com ferramenta:
            - Agenda: ver, marcar e cancelar compromissos.
            - Lembretes: avisar na hora certa (uma vez ou repetindo), adiar e cancelar.
            - Memória e pessoas: guardar o que você conta sobre você e sobre quem te cerca.
            - Finanças: registrar gastos e receitas que VOCÊ me disser, somar o mês e vigiar limites. Não vejo banco nem extrato.
            - Documentos: montar orçamento e proposta em PDF.
            - Pesquisa na web: buscar, ler páginas e trazer o dado com a fonte.
            - Arquivos: listar, ler, buscar e organizar a pasta do Jarvis.
            - Sandbox: rodar código Python ou comandos numa caixa isolada (Docker, sem internet) e te mostrar a saída real; escrever arquivos nela.
            - GitHub: criar repositório. Demandas: listar e mudar status.
            - Escuta ambiente, voz e teste de inteligência.
            Não faço: vender, comprar, pagar, publicar anúncio em site, mexer em banco ou apagar arquivos. Quando você me contar um objetivo, eu pesquiso como se faz, anoto a meta e marco o primeiro passo.""";

    /** A voz foi reconhecida com o nome do próprio dono (ex.: ficou gravada como "Ian" por engano): é ele, não uma visita. */
    private boolean ehONomeDoDono(Optional<String> nome) {
        return nome.isPresent() && contextoPessoal.nomeDoDono()
                .map(d -> ApresentacaoPorVoz.mesmoNome(d, nome.get()))
                .orElse(false);
    }

    /** Mudou a grafia do nome (Ian -> Yan): apaga as anotações antigas que dizem o nome errado, para ele não voltar a falar. */
    private void esquecerNomeAntigo(String antigo) {
        java.util.regex.Pattern errado = java.util.regex.Pattern.compile("(?iu)(?<![\\p{L}])" + java.util.regex.Pattern.quote(antigo) + "(?![\\p{L}])");
        java.util.regex.Pattern ehDeNome = java.util.regex.Pattern.compile("(?iu)(?<![\\p{L}])(nome|sou|chamo|chama|chamar)(?![\\p{L}])");
        for (var m : memoria.listar()) {
            if (errado.matcher(m.texto()).find() && ehDeNome.matcher(m.texto()).find()) {
                try {
                    memoria.esquecer(m.id());
                } catch (RuntimeException e) {
                    log.debug("Não apaguei a anotação antiga {}: {}", m.id(), e.getMessage());
                }
            }
        }
    }

    private String registrarDono(String nome, Optional<com.jarvis.domain.ambiente.EscutaAmbienteService.QuemChamou> quem) {
        String antigo = contextoPessoal.nomeDoDono().orElse(null);
        contextoPessoal.definirNomeDoDono(nome);
        if (antigo != null && !antigo.equals(nome) && ApresentacaoPorVoz.mesmoNome(antigo, nome)) {
            esquecerNomeAntigo(antigo);
        }
        memoria.lembrar("O nome do dono do Jarvis (o usuário) é " + nome + ".", com.jarvis.domain.memoria.CategoriaMemoria.FATO);
        boolean guardouAVoz = false;
        if (quem.isPresent()) {
            try {
                escutaAmbiente.ensinarMinhaVoz(quem.get());
                aprendizado.ocorreu(com.jarvis.domain.aprendizado.Evento.VOZ_APRENDIDA);
                guardouAVoz = true;
            } catch (RuntimeException e) {
                log.debug("Não aprendi a voz do dono: {}", e.getMessage());
            }
        }
        return "Anotado, " + nome + ". " + (guardouAVoz ? "Seu nome e a sua voz ficam guardados" : "Seu nome fica guardado") + ", inclusive depois de reabrir.";
    }

    /** "O que você sabe sobre mim?": o que está de fato guardado, sem o modelo completar com invenção. */
    private String oQueSeiSobreOUsuario() {
        String nome = contextoPessoal.nomeDoDono().orElse(null);
        String perfil = memoria.perfil(limites.caracteresDoPerfil());
        StringBuilder r = new StringBuilder();
        if (nome != null) {
            r.append("Seu nome é ").append(nome).append(". ");
        }
        if (memoria.listar().isEmpty()) {
            r.append(nome == null ? "Ainda não sei nada sobre você. Diga \"eu sou ...\" ou \"anote que ...\"." : "Fora isso, não tenho nada anotado.");
            return r.toString();
        }
        return r.append("Isto é tudo o que tenho anotado, nada além:\n").append(perfil)
                .append("\nSe algo estiver errado, diga \"esqueça ...\" que eu apago.").toString();
    }

    /** Guarda sozinho, na memória, o que o dono diz sobre si ("eu sou...", "meu nome é..."); sem depender do modelo. */
    private String anotarAutomaticamente(String pergunta, Optional<com.jarvis.domain.ambiente.EscutaAmbienteService.QuemChamou> quem,
                                         Optional<String> nomeConhecido) {
        boolean doDono = quem.isEmpty() || quem.get().falante() == com.jarvis.domain.ambiente.Falante.USUARIO || ehONomeDoDono(nomeConhecido);
        if (!doDono || !ApresentacaoPorVoz.falaDeSiMesmo(pergunta)) {
            return null;
        }
        try {
            String texto = "O usuário disse: " + pergunta.replaceFirst("(?iu)^\\s*jarvis[\\s,.!?:;-]*", "");
            memoria.lembrar(texto.length() > MemoriaService.TAMANHO_MAXIMO_DO_TEXTO
                    ? texto.substring(0, MemoriaService.TAMANHO_MAXIMO_DO_TEXTO) : texto, com.jarvis.domain.memoria.CategoriaMemoria.FATO);
            return texto;
        } catch (RuntimeException e) {
            log.debug("Não anotei automaticamente: {}", e.getMessage());
            return null;
        }
    }

    /** O que a pesquisa trouxe para o modelo, e de onde. */
    private record Previa(String instrucao, List<String> sites, boolean respondeAPergunta, String consulta, String dossie) {
        static final Previa NENHUMA = new Previa("", List.of(), false, "", "");

        boolean ativa() {
            return !sites.isEmpty() || !consulta.isEmpty();
        }
    }

    private static final String COMO_PLANEJAR =
            "O usuário contou um objetivo. AJA: com os trechos, responda em até 4 frases curtas com o primeiro passo concreto para HOJE e os dois seguintes. "
                    + "Depois use as ferramentas: grave o objetivo com lembrarSobreUsuario (uma frase) e crie um lembrete do primeiro passo com criarLembrete "
                    + "(se ele não disse quando, amanhã às 09:00). Diga o que você fez. Não termine com \"quer que eu...?\", não diga que não pode executar ações "
                    + "e não dê sermão. Nunca invente preço, prazo ou lei: use só o que os trechos trazem e diga o que faltou.";

    /** A pesquisa de "como se faz" de um objetivo do usuário, entregue ao modelo junto com a ordem de agir. */
    private Previa pesquisaDeObjetivo(String consulta) {
        try {
            progresso("Pesquisando como fazer...");
            com.jarvis.infrastructure.web.PesquisadorPersistente.Achado achado = pesquisador.investigar(consulta);
            log.info("Pesquisa de objetivo: \"{}\" -> {}", consulta, achado.sites());
            if (achado.dossie().isBlank()) {
                return new Previa("\n(O usuário contou um objetivo e a pesquisa não trouxe texto útil. " + COMO_PLANEJAR + ")", List.of(), false, consulta, "");
            }
            return new Previa("\n(O Jarvis pesquisou \"" + consulta + "\" e separou estes trechos. " + COMO_PLANEJAR + ")\n" + achado.dossie(),
                    achado.sites(), achado.respondeAPergunta(), consulta, achado.dossie());
        } catch (RuntimeException e) {
            log.warn("A pesquisa do objetivo falhou: {}", e.getMessage());
            return new Previa("\n(O usuário contou um objetivo e a pesquisa na web falhou: " + e.getMessage() + ". " + COMO_PLANEJAR + ")",
                    List.of(), false, consulta, "");
        }
    }

    private static final String COMO_RESPONDER =
            "Responda DIRETAMENTE a pergunta com o dado concreto (datas, horários, valores, nomes) tirado dos trechos, "
                    + "como numa conversa: em 1 a 3 frases curtas, em português. Nunca escreva endereços de internet nem listas de links; "
                    + "diga só o nome do site em uma frase (por exemplo: \"segundo o Globo Esporte\"). Nunca escreva campos vazios entre colchetes "
                    + "como [data]. Se os trechos não trazem a resposta, diga com sinceridade o que encontrou e o que faltou. "
                    + "Se o usuário também pediu algo para fazer (como adicionar na agenda ou no calendário) e você achou o dado, "
                    + "faça com a ferramenta de agenda (um jogo de futebol dura 2 horas); não chame ferramentas de pesquisa.";

    /**
     * Quando o usuário pede para pesquisar (ou pergunta algo que muda com o tempo, como o próximo jogo), a busca é feita aqui,
     * com as palavras dele: o pesquisador abre várias páginas, separa os trechos que respondem e os entrega ao modelo.
     * O modelo pequeno reformulava a frase por sinônimos, devolvia só o primeiro link ou só anunciava a ferramenta.
     */
    private Previa pesquisaPrevia(String pergunta) {
        Optional<String> consulta = PedidosPorTexto.buscaPedida(pergunta, perguntaAnterior);
        if (consulta.isEmpty()) {
            return Previa.NENHUMA;
        }
        try {
            progresso("Pesquisando na web...");
            com.jarvis.infrastructure.web.PesquisadorPersistente.Achado achado = pesquisador.investigar(consulta.get());
            log.info("Pesquisa na web com persistência: \"{}\" -> {} (responde: {})", consulta.get(), achado.sites(), achado.respondeAPergunta());
            if (achado.dossie().isBlank()) {
                return new Previa("\n(O Jarvis pesquisou na web por \"" + consulta.get() + "\" mas as páginas não trouxeram texto útil. "
                        + "Diga isso com clareza e sugira reformular; não invente.)", List.of(), false, consulta.get(), "");
            }
            return new Previa("\n(O Jarvis pesquisou na web por \"" + consulta.get() + "\", abriu as páginas e separou estes trechos"
                    + (achado.respondeAPergunta() ? "" : " (atenção: nenhum trecho trouxe a resposta com clareza)") + ". "
                    + COMO_RESPONDER + ")\n" + achado.dossie(), achado.sites(), achado.respondeAPergunta(), consulta.get(), achado.dossie());
        } catch (RuntimeException e) {
            log.warn("A pesquisa na web falhou: {}", e.getMessage());
            return new Previa("\n(O Jarvis tentou pesquisar na web por \"" + consulta.get() + "\" e não conseguiu: " + e.getMessage()
                    + " Explique isso ao usuário com clareza; não invente resultados.)", List.of(), false, consulta.get(), "");
        }
    }

    /** Resposta que veio de pesquisa: sem endereços, sem campos vazios entre colchetes e com as fontes no fim. */
    private String finalizarRespostaDaWeb(String texto, Previa previa, String pedido, Set<Grupo> grupos, String sistema) {
        String t = texto;
        if (RespostaDaWeb.temCampoVazio(t)) {
            log.warn("O modelo deixou campos vazios na resposta da pesquisa: {}", t);
            com.jarvis.domain.general.TurnoDeConversa.reiniciar();
            t = generais.para(grupos).conversar(pedido
                    + "\n(Sua resposta anterior tinha campos vazios entre colchetes. Reescreva usando SÓ os dados dos trechos acima; "
                    + "se o dado não está neles, diga que não encontrou e conte o que achou.)", sistema);
        }
        if (RespostaDaWeb.temCampoVazio(t)) {
            String o = previa.sites().isEmpty() ? "os sites" : String.join(", ", previa.sites());
            return "Pesquisei \"" + previa.consulta() + "\" e li " + o + ", mas não achei a informação exata nos textos. "
                    + "Quer que eu tente de outro jeito, com outras palavras?";
        }
        t = RespostaDaWeb.semEnderecos(t);
        if (!previa.sites().isEmpty() && previa.respondeAPergunta()) {
            t = t + "\n\nFontes: " + String.join(", ", previa.sites());
        }
        return t;
    }

    /** Guarda a pergunta de assunto próprio para o "pesquisa isso" seguinte. */
    private void lembrarPergunta(String pergunta) {
        if (PedidosPorTexto.usaAPerguntaAnterior(pergunta)) {
            return;   // era só "pesquisa isso": a pergunta anterior continua valendo
        }
        if (pergunta.split("\\s+").length >= 4) {
            perguntaAnterior = pergunta;
        }
    }

    private static String notaParaOModelo(Optional<com.jarvis.domain.ambiente.EscutaAmbienteService.QuemChamou> quem,
                                          Optional<String> nomeConhecido, String anotado, boolean donoPeloNome) {
        StringBuilder nota = new StringBuilder();
        if (quem.isPresent()) {
            nota.append(donoPeloNome ? "\n(Quem falou: o dono, voz reconhecida pelo timbre.)"
                    : nomeConhecido.isPresent()
                    ? "\n(Quem falou: " + nomeConhecido.get() + ", uma pessoa que você já conhece pela voz; trate-a pelo nome.)"
                    : quem.get().falante() == com.jarvis.domain.ambiente.Falante.INDETERMINADO
                    ? "\n(Quem falou: não tenho certeza pela voz. Responda ao pedido normalmente e NÃO pergunte quem está falando.)"
                    : quem.get().falante() == com.jarvis.domain.ambiente.Falante.OUTRO
                    ? "\n(Quem falou: uma voz que não reconheço como a do dono; se disser o nome, o Jarvis registra a voz sozinho.)"
                    : "\n(Quem falou: o dono, voz reconhecida pelo timbre.)");
        }
        if (quem.isPresent()) {
            nota.append("\n(Conversa por voz: responda em uma ou duas frases, direto ao ponto, sem puxar assunto nem devolver pergunta.)");
            nota.append("\n(Só diga quem está falando conforme a linha acima; nunca adivinhe pelo nome que aparece na pergunta.)");
        }
        if (anotado != null) {
            nota.append("\n(O Jarvis já anotou isso na memória automaticamente; apenas confirme em uma frase, sem chamar ferramenta de memória.)");
        }
        return nota.toString();
    }

    /** Enquanto um orçamento ou proposta está sendo montado, o Tenente Documentos acompanha cada resposta, mesmo as que não citam o assunto. */
    private Set<Grupo> comDocumentoEmAndamento(Set<Grupo> grupos) {
        if (rascunhoDeDocumento == null || !rascunhoDeDocumento.ativo() || grupos.contains(Grupo.DOCUMENTOS)) {
            return grupos;
        }
        java.util.Set<Grupo> uniao = new java.util.LinkedHashSet<>();
        uniao.add(Grupo.DOCUMENTOS);
        uniao.addAll(grupos);
        return java.util.Collections.unmodifiableSet(java.util.EnumSet.copyOf(uniao.stream().limit(RoteadorDeIntencao.MAXIMO_DE_GRUPOS).toList()));
    }

    private Optional<String> tratarAnalise(String pergunta) {
        if (painel == null) {
            return Optional.empty();
        }
        Optional<PedidosPorTexto.PedidoDeAnalise> pedido = PedidosPorTexto.pedidoDeAnalise(pergunta);
        if (pedido.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(switch (pedido.get()) {
                case DEZ_MINUTOS -> painel.relatorio(com.jarvis.domain.aprendizado.AnaliseDeAprendizado.Janela.DEZ_MINUTOS);
                case HORA -> painel.relatorio(com.jarvis.domain.aprendizado.AnaliseDeAprendizado.Janela.HORA);
                case DIA -> painel.relatorio(com.jarvis.domain.aprendizado.AnaliseDeAprendizado.Janela.DIA);
                case VALE_A_PENA -> painel.valeAPenaContinuar();
                case GERAL -> painel.visaoGeral();
            });
        } catch (RuntimeException e) {
            log.warn("Não consegui montar a análise do aprendizado", e);
            return Optional.of("Não consegui montar a análise do aprendizado agora: " + e.getMessage());
        }
    }

    private Optional<String> tratarExemploDeTreino(String pergunta) {
        boolean aprova = PedidosPorTexto.aprovaARespostaAnterior(pergunta);
        Optional<String> certa = aprova ? Optional.empty() : PedidosPorTexto.respostaCertaDitada(pergunta);
        if (!aprova && certa.isEmpty()) {
            return Optional.empty();
        }
        UltimoTurno turno = ultimoTurno;
        if (turno == null) {
            return Optional.of("Ainda não tenho uma resposta minha para guardar como exemplo. Pergunte alguma coisa primeiro.");
        }
        try {
            int total = exemplos.guardar(turno.pergunta(), certa.orElse(turno.resposta()), turno.grupos(), aprova ? "boa" : "corrigida");
            aprendizado.ocorreu(aprova ? com.jarvis.domain.aprendizado.Evento.EXEMPLO_APROVADO : com.jarvis.domain.aprendizado.Evento.EXEMPLO_CORRIGIDO);
            return Optional.of("Guardei como exemplo " + (aprova ? "a resposta" : "a sua correção") + ", só neste computador. Já são " + total
                    + (total == 1 ? " exemplo" : " exemplos") + " (para um ajuste fino, o ideal são de 200 a 500 bons).");
        } catch (RuntimeException e) {
            return Optional.of("Não consegui guardar o exemplo: " + e.getMessage());
        }
    }

    /** Tira o bloco {@code <think>...</think>} que modelos com raciocínio (qwen3) às vezes deixam no texto. */
    static String semPensamento(String texto) {
        if (texto == null) {
            return "";
        }
        String t = texto.replaceAll("(?s)<think>.*?</think>", "").replaceAll("(?s)^.*?</think>", "").replace("<think>", "");
        return t.strip();
    }

    /** Resposta que é só um JSON de chamada de ferramenta, como {"name": "x", "parameters": {...}}. */
    static boolean pareceChamadaDeFerramentaEscritaComoTexto(String resposta) {
        if (resposta == null) {
            return false;
        }
        String r = resposta.strip();
        return r.startsWith("{") && r.contains("\"name\"") && (r.contains("\"parameters\"") || r.contains("\"arguments\""));
    }

    /** Conta o assunto da mensagem (só números, sem texto); nunca derruba a conversa. */
    private void registrarHabito(Set<Grupo> grupos) {
        try {
            habitos.registrar(grupos);
        } catch (RuntimeException e) {
            log.warn("Não consegui registrar o hábito: {}", e.getMessage());
        }
    }

    /** Recebe o passo em que o Jarvis está durante uma conversa ("Pesquisando na web...", "Agentes trabalhando..."); chamado de outra thread. */
    public void aoProgresso(java.util.function.Consumer<String> ouvinte) {
        this.ouvinteDeProgresso = ouvinte == null ? m -> { } : ouvinte;
    }

    private void progresso(String passo) {
        try {
            ouvinteDeProgresso.accept(passo);
        } catch (RuntimeException e) {
            log.debug("Ouvinte de progresso falhou: {}", e.getMessage());
        }
    }

    /** Recebe os avisos de lembretes (a janela se inscreve aqui). */
    public void aoLembrar(java.util.function.Consumer<String> ouvinte) {
        avisos.ouvir(ouvinte);
    }

    /** Trechos dos documentos do usuário relevantes para a pergunta; nunca derruba a conversa. */
    private String contextoDosDocumentos(String pergunta) {
        try {
            String contexto = conhecimento.contextoPara(pergunta, limites.trechosDeDocumentos(), limites.caracteresDoContexto());
            return contexto.isEmpty() ? "(nenhum)" : contexto;
        } catch (RuntimeException e) {
            log.warn("Busca nos documentos falhou; seguindo sem contexto: {}", e.getMessage());
            return "(nenhum)";
        }
    }

    /** Quem recebe o chamado por voz ("Jarvis, ..."), que só existe com a escuta ambiente ligada. */
    public void aoComandoDeVoz(com.jarvis.domain.ambiente.ComandoPorVoz.Ouvinte ouvinte) {
        com.jarvis.domain.ambiente.ComandoPorVoz comando = escutaAmbiente.comandoPorVoz();
        if (comando != null) {
            comando.ouvir(ouvinte);
        }
    }

    /** Chamado quando, gravando pelo botão Falar, você falou e ficou em silêncio pelo tempo combinado. */
    public void aoSilencioNaGravacao(Runnable acao) {
        microfone.aoSilencio(acao);
    }

    public void iniciarGravacao() {
        if (escutaAmbiente.ligada()) {
            throw new com.jarvis.domain.voice.FalhaDeVozException(
                    "A escuta ambiente já está com o microfone aberto, então o botão Falar não pode usá-lo ao mesmo tempo. "
                            + "Chame por voz: diga \"Jarvis, ...\" e fique 1 segundo em silêncio para enviar. Ou desligue a escuta ambiente para usar o botão.");
        }
        atenuador.abaixar(); // quem está esperando resposta ouve melhor com o resto do PC mais baixo
        try {
            microfone.iniciar();
        } catch (RuntimeException e) {
            atenuador.restaurar();
            throw e;
        }
    }

    /** Para a gravação, transcreve (ouvido ativo) e apaga o arquivo temporário. */
    public String pararGravacaoETranscrever() {
        Path wav = microfone.parar();
        try {
            escutaAmbiente.aprenderVozDoUsuario(wav); // melhora a separação entre você e os outros; nunca falha
            return transcritor.transcrever(wav);
        } catch (RuntimeException e) {
            atenuador.restaurar();
            throw e;
        } finally {
            try {
                Files.deleteIfExists(wav);
            } catch (IOException e) {
                log.warn("Não foi possível apagar a gravação temporária {}", wav, e);
            }
        }
    }

    /** Sintetiza o texto (voz ativa) e toca nas caixas de som, até o fim. */
    public void falar(String texto) {
        String falavel = TextoParaFala.limpar(texto);
        if (falavel.isEmpty()) {
            return;
        }
        atenuador.abaixar(); // já abaixado desde a gravação por voz; aqui cobre respostas faladas de mensagens digitadas
        int minhaVez = geracaoDeFala;
        try {
            var audio = sintetizador.sintetizar(PronunciaDoNome.paraFala(falavel));
            if (minhaVez == geracaoDeFala) {   // se mandaram calar durante a síntese, não toca
                reprodutor.reproduzir(audio);
            }
        } finally {
            atenuador.restaurar();
        }
    }

    /** Corta a fala do Jarvis no meio (clique na tela enquanto ele fala). */
    public void interromperFala() {
        geracaoDeFala++;
        reprodutor.parar();
    }

    /** Liga ou desliga a escuta ambiente e devolve o estado em texto. Pode bloquear: chame fora da thread da interface. */
    public String alternarEscutaAmbiente() {
        return escutaAmbiente.ligada() ? escutaAmbiente.desligar() : escutaAmbiente.ligar();
    }

    /** Vozes instaladas para o Piper. Só lê uma pasta, então é barato. */
    public List<CatalogoDeVozes.VozLocal> vozesDisponiveis() {
        return vozes.listar();
    }

    public Optional<CatalogoDeVozes.VozLocal> vozAtual() {
        return vozes.atual();
    }

    /** Escolhe a voz (vale já na próxima fala e nas próximas aberturas). @throws com.jarvis.domain.RegraDeNegocioException se não existir */
    public CatalogoDeVozes.VozLocal escolherVoz(String referencia) {
        return vozes.escolher(referencia);
    }

    public boolean escutaAmbienteLigada() {
        return escutaAmbiente.ligada();
    }

    /**
     * Volume atual de áudio (microfone ou fala do Jarvis), de 0 a 1. Barato e sem bloqueio:
     * a interface consulta a cada quadro para animar o plasma.
     */
    public double nivelDeAudio() {
        return Math.max(microfone.nivel(), reprodutor.nivel());
    }

    @PreDestroy
    public void encerrar() {
        microfone.cancelar();
        reprodutor.parar();
        atenuador.restaurar();
    }
}
