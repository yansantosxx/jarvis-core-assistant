package com.jarvis.domain.ambiente;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.diario.DiarioDeConversas;
import com.jarvis.domain.memoria.FiltroDeSegredos;
import com.jarvis.domain.pessoa.FiltroDeDadosSensiveis;
import com.jarvis.domain.pessoa.Pergunta;
import com.jarvis.domain.pessoa.PessoaService;
import com.jarvis.domain.pessoa.Tom;
import com.jarvis.domain.texto.Textos;
import com.jarvis.domain.voice.AudioFala;
import com.jarvis.domain.voice.FalhaDeVozException;
import com.jarvis.domain.voice.LeitorDeAudio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

/**
 * Escuta ambiente: com o microfone aberto, separa a sua fala da de outras pessoas, entende em que
 * horários cada um aparece (os "ciclos") e pergunta a você quem eram as vozes desconhecidas.
 *
 * <p>Privacidade por construção:
 * <ul>
 *   <li>só funciona com o ouvido LOCAL (o áudio de terceiros nunca vai para a nuvem) e se você permitiu na configuração;</li>
 *   <li>só transcreve o que parece ser de outra pessoa com segurança; na dúvida, apenas conta o tempo;</li>
 *   <li>do que os outros dizem guarda apenas palavras-chave, nunca frases nem áudio: em memória por até 6 horas e, quando a
 *       conversa acaba (ou a escuta desliga), no diário em disco ({@link DiarioDeConversas});</li>
 *   <li>trechos com senhas, chaves ou cartões são descartados; assuntos sensíveis (saúde, religião...) nem viram palavra-chave quando o filtro está ligado;</li>
 *   <li>as vozes de quem o usuário apresentou ("era a Natalia") ficam em disco como dois números (tom e brilho) por pessoa,
 *       em {@link VozesConhecidas}, para reconhecê-las de novo; áudio nunca é guardado. Vozes sem nome valem só até fechar o app.</li>
 * </ul>
 */
public class EscutaAmbienteService {

    private static final Logger log = LoggerFactory.getLogger(EscutaAmbienteService.class);

    static final Duration INTERVALO_ENTRE_FALAS_DA_MESMA_CONVERSA = Duration.ofSeconds(120);
    static final Duration ESPERA_PARA_PERGUNTAR = Duration.ofMinutes(3);
    static final Duration VALIDADE = Duration.ofHours(6);
    static final double SEGUNDOS_MINIMOS_PARA_PERGUNTAR = 20;
    private static final int MAXIMO_DE_PALAVRAS_POR_CONVERSA = 30;
    private static final int PALAVRAS_NO_RESUMO = 5;
    private static final Set<String> IGNORAR = Set.of("ignorar", "tv", "televisao", "radio", "ruido", "ninguem", "musica", "video");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private static final class Conversa {
        final String rotulo;
        final Instant inicio;
        Instant fim;
        double segundos;
        final Map<String, Integer> palavras = new HashMap<>();
        String nome;
        boolean registrada;
        boolean arquivada; // já foi para o diário em disco

        Conversa(String rotulo, Instant inicio, Instant fim) {
            this.rotulo = rotulo;
            this.inicio = inicio;
            this.fim = fim;
        }
    }

    private final CapturaContinua captura;
    private final TranscritorDeTrecho transcritor;
    private final LeitorDeAudio leitor;
    private final PerfilDeVoz perfil;
    private final PerfilDeVozRepository perfilRepository;
    private final CiclosDeRotina ciclos;
    private final CiclosRepository ciclosRepository;
    private final PessoaService pessoas;
    private final BooleanSupplier ouvidoLocal;
    private final boolean permitida;
    private final boolean filtrarSensiveis;
    private final Executor executor;
    private final Clock clock;
    private final DiarioDeConversas diario;
    private final AgrupadorDeVozes agrupador = new AgrupadorDeVozes();

    private final List<Conversa> conversas = new ArrayList<>();
    private final Set<String> rotulosIgnorados = new HashSet<>();
    private final Map<String, String> nomesPorRotulo = new HashMap<>();
    private final Set<String> rotulosVistos = new LinkedHashSet<>();
    private volatile boolean ligada;
    private volatile ComandoPorVoz comandoPorVoz;
    private volatile QuemChamou ultimoChamado;
    private volatile VozesConhecidas vozesConhecidas;

    public EscutaAmbienteService(CapturaContinua captura, TranscritorDeTrecho transcritor, LeitorDeAudio leitor,
                                 PerfilDeVoz perfil, PerfilDeVozRepository perfilRepository,
                                 CiclosDeRotina ciclos, CiclosRepository ciclosRepository, PessoaService pessoas,
                                 BooleanSupplier ouvidoLocal, boolean permitida, boolean filtrarSensiveis,
                                 Executor executor, Clock clock) {
        this(captura, transcritor, leitor, perfil, perfilRepository, ciclos, ciclosRepository, pessoas, ouvidoLocal,
                permitida, filtrarSensiveis, executor, clock, null);
    }

    /** @param diario onde as palavras-chave das conversas ficam guardadas em disco; {@code null} = só em memória */
    public EscutaAmbienteService(CapturaContinua captura, TranscritorDeTrecho transcritor, LeitorDeAudio leitor,
                                 PerfilDeVoz perfil, PerfilDeVozRepository perfilRepository,
                                 CiclosDeRotina ciclos, CiclosRepository ciclosRepository, PessoaService pessoas,
                                 BooleanSupplier ouvidoLocal, boolean permitida, boolean filtrarSensiveis,
                                 Executor executor, Clock clock, DiarioDeConversas diario) {
        this.diario = diario;
        this.captura = captura;
        this.transcritor = transcritor;
        this.leitor = leitor;
        this.perfil = perfil;
        this.perfilRepository = perfilRepository;
        this.ciclos = ciclos;
        this.ciclosRepository = ciclosRepository;
        this.pessoas = pessoas;
        this.ouvidoLocal = ouvidoLocal;
        this.permitida = permitida;
        this.filtrarSensiveis = filtrarSensiveis;
        this.executor = executor;
        this.clock = clock;
    }

    /** Liga a memória em disco das vozes de quem já foi apresentado: reconhece a pessoa de novo mesmo depois de reabrir o app. */
    public void usarVozesConhecidas(VozesConhecidas vozes) {
        this.vozesConhecidas = vozes;
    }

    /** Só para testes: as vozes conhecidas ligadas a este serviço. */
    VozesConhecidas vozesConhecidasParaTeste() {
        return vozesConhecidas;
    }

    /** O nome associado a uma voz desta sessão (apresentada agora ou reconhecida do disco), se houver. */
    public synchronized Optional<String> nomeDaVoz(String rotulo) {
        return Optional.ofNullable(rotulo == null ? null : nomesPorRotulo.get(rotuloNormalizado(rotulo)));
    }

    /** Liga o chamado por voz ("Jarvis, ..."): falas do usuário que começam com o nome viram pedidos. */
    public void usarComandoPorVoz(ComandoPorVoz comando) {
        this.comandoPorVoz = comando;
    }

    // --- Ligar e desligar -----------------------------------------------------------------

    /** Abre o microfone para a escuta ambiente. @throws RegraDeNegocioException se não for permitido agora */
    public synchronized String ligar() {
        if (ligada) {
            return status();
        }
        if (!permitida) {
            throw new RegraDeNegocioException("A escuta ambiente está bloqueada na configuração (jarvis.ambiente.permitida=false).");
        }
        if (!ouvidoLocal.getAsBoolean()) {
            throw new RegraDeNegocioException("A escuta ambiente só funciona com o ouvido local (Whisper local): "
                    + "o áudio de outras pessoas não pode ir para a nuvem. Acenda o Whisper local no painel.");
        }
        captura.iniciar(this::receber);
        ligada = true;
        return status();
    }

    public synchronized String desligar() {
        arquivarPendentes(); // as palavras-chave não identificadas vão para o diário antes de a sessão acabar
        if (!ligada) {
            return "A escuta ambiente já estava desligada.";
        }
        ligada = false;
        captura.parar();
        return "Escuta ambiente desligada.";
    }

    /** O chamado por voz ligado a esta escuta, se houver. */
    public ComandoPorVoz comandoPorVoz() {
        return comandoPorVoz;
    }

    public boolean ligada() {
        return ligada;
    }

    public String status() {
        String estado = ligada ? "ligada" : "desligada";
        String calibragem = perfil.calibrado()
                ? "Conheço o tom da sua voz (" + perfil.amostras() + " falas)."
                : "Ainda aprendendo o tom da sua voz: faltam " + Math.max(0, PerfilDeVoz.AMOSTRAS_PARA_CALIBRAR - perfil.amostras())
                + " falas suas com o Jarvis para eu separar você dos outros.";
        int desconhecidas;
        synchronized (this) {
            desconhecidas = vozesDesconhecidas().size();
        }
        return "Escuta ambiente " + estado + ". " + calibragem
                + (desconhecidas > 0 ? " Vozes ainda sem nome: " + desconhecidas + "." : "");
    }

    // --- Aprender a sua voz ---------------------------------------------------------------

    /**
     * Chamado a cada fala gravada pelo botão Falar (ou clique na tela). Descobre QUEM falou pelo tom e pelo
     * timbre: uma pessoa que você apresentou (a Natália), o dono ou uma voz desconhecida. Só a fala do dono
     * afina o perfil dele; antes, qualquer fala entrava nele e a voz da Natália o contaminava. Nunca falha a conversa.
     */
    public void aprenderVozDoUsuario(Path wav) {
        if (!permitida) {
            return;
        }
        try {
            AudioFala audio = leitor.ler(wav);
            Optional<Caracteristicas> medido = AnalisadorDeVoz.analisar(audio.pcm(), audio.taxaDeAmostragemHz());
            if (medido.isEmpty()) {
                return;
            }
            Caracteristicas c = medido.get();
            boolean calibrado = perfil.calibrado();
            Falante falante = calibrado ? ClassificadorDeFalante.classificar(c, perfil) : Falante.USUARIO;
            VozesConhecidas conhecidas = vozesConhecidas;
            Optional<VozesConhecidas.Parecido> pessoa = conhecidas == null ? Optional.empty() : conhecidas.parecido(c);
            boolean ehPessoaConhecida = pessoa.isPresent() && (!calibrado || falante != Falante.USUARIO
                    || pessoa.get().distancia() < ClassificadorDeFalante.distancia(c, perfil) / ClassificadorDeFalante.LIMITE_USUARIO);
            Instant agora = Instant.now(clock);
            if (ehPessoaConhecida) {
                String nome = pessoa.get().nome();
                String rotulo = agrupador.rotuloPara(c);
                synchronized (this) {
                    nomesPorRotulo.put(rotulo, nome);
                }
                conhecidas.memorizar(nome, c.f0(), c.zcr(), c.timbre());
                ultimoChamado = new QuemChamou(Falante.OUTRO, rotulo, agora, c, nome);
                log.info("Reconheci {} pela voz ao falar com o Jarvis.", nome);
            } else if (falante == Falante.USUARIO) {
                if (perfil.aprender(c)) {
                    perfilRepository.salvar(perfil.exportar());
                }
                ultimoChamado = new QuemChamou(Falante.USUARIO, null, agora, c, null);
            } else {
                ultimoChamado = new QuemChamou(falante, agrupador.rotuloPara(c), agora, c, null);
            }
        } catch (RuntimeException e) {
            log.warn("Não consegui identificar a voz desta vez: {}", e.getMessage());
        }
    }

    // --- Processamento de cada fala captada -----------------------------------------------

    private void receber(Trecho trecho) {
        try {
            executor.execute(() -> {
                try {
                    processar(trecho);
                } catch (RuntimeException e) {
                    log.warn("Falha ao processar uma fala da escuta ambiente: {}", e.getMessage());
                }
            });
        } catch (RejectedExecutionException e) {
            log.debug("Fila da escuta ambiente cheia; fala descartada.");
        }
    }

    /** Analisa, classifica e (se for de outra pessoa) transcreve e resume um trecho. Público para testes. */
    public void processar(Trecho trecho) {
        if (!ligada) {
            return;
        }
        if (!ouvidoLocal.getAsBoolean()) {
            log.warn("O ouvido deixou de ser local; desligando a escuta ambiente para não enviar áudio de terceiros à nuvem.");
            desligar();
            return;
        }
        Optional<Caracteristicas> c = AnalisadorDeVoz.analisar(trecho.pcm(), trecho.taxaHz());
        if (c.isEmpty()) {
            return;
        }
        Falante falante = ClassificadorDeFalante.classificar(c.get(), perfil);
        // Alguém que o usuário já apresentou (a namorada, por exemplo) pode ter voz parecida com a dele: vale a mais parecida
        VozesConhecidas conhecidas = vozesConhecidas;
        Optional<VozesConhecidas.Parecido> pessoa = conhecidas == null ? Optional.empty() : conhecidas.parecido(c.get());
        boolean ehPessoaConhecida = false;
        if (pessoa.isPresent()) {
            ehPessoaConhecida = falante != Falante.USUARIO
                    || pessoa.get().distancia() < ClassificadorDeFalante.distancia(c.get(), perfil) / ClassificadorDeFalante.LIMITE_USUARIO;
        }
        ciclos.registrar(trecho.inicio(), ehPessoaConhecida ? Falante.OUTRO : falante, trecho.segundos());
        ciclosRepository.salvar(ciclos.exportar());
        if (!ehPessoaConhecida && falante != Falante.OUTRO) {
            // sua voz (ou a que não deu para distinguir): vê se é o chamado "Jarvis, ..."; o texto não é guardado
            boolean chamou = ouvirChamado(trecho, falante, null, c.get());
            if (chamou && falante == Falante.USUARIO && perfil.aprender(c.get())) {
                perfilRepository.salvar(perfil.exportar()); // só um chamado com a SUA voz (com certeza) afina o seu perfil
            }
            return;
        }
        String rotulo = agrupador.rotuloPara(c.get());
        if (ehPessoaConhecida) {
            String nome = pessoa.get().nome();
            synchronized (this) {
                if (!nome.equals(nomesPorRotulo.get(rotulo))) {
                    nomesPorRotulo.put(rotulo, nome); // "voz a" é a Natalia: as conversas dela entram sozinhas
                    log.info("Reconheci {} pela voz ({}).", nome, rotulo);
                }
            }
            conhecidas.memorizar(nome, c.get().f0(), c.get().zcr(), c.get().timbre()); // cada fala afina a voz guardada
        }
        synchronized (this) {
            rotulosVistos.add(rotulo);
            if (rotulosIgnorados.contains(rotulo)) {
                return;
            }
        }
        ComandoPorVoz comando = comandoPorVoz;
        if (comando != null) {
            comando.transcricaoIniciada(); // o prazo do pedido não vence enquanto esta fala é transcrita
        }
        String texto;
        try {
            texto = transcritor.transcrever(trecho);
        } catch (FalhaDeVozException e) {
            log.warn("Não consegui transcrever uma fala da escuta ambiente: {}", e.getMessage());
            texto = "";
        }
        Instant fim = trecho.inicio().plusMillis((long) (trecho.segundos() * 1000));
        try {
            // mesmo que o perfil tenha errado e achado que era "outra pessoa", dizer "Jarvis, ..." é chamar o Jarvis
            if (comando != null && comando.aoTexto(texto, fim)) {
                ultimoChamado = new QuemChamou(Falante.OUTRO, rotulo, Instant.now(clock), c.get());
                log.info("Pedido por voz de uma voz que não é a sua ({}).", rotulo);
                return;
            }
        } finally {
            if (comando != null) {
                comando.transcricaoTerminada();
            }
        }
        guardarPalavras(rotulo, trecho.inicio(), fim, trecho.segundos(), texto);
    }

    /** "Jarvis, essa é a minha voz": a fala do último chamado ensina o seu perfil, com peso de várias falas. */
    public synchronized String ensinarMinhaVoz(QuemChamou quem) {
        if (quem == null || quem.medidas() == null) {
            throw new RegraDeNegocioException("Não tenho a sua última fala para aprender. Diga \"Jarvis, essa é a minha voz\" por voz, com a escuta ambiente ligada.");
        }
        boolean ensinou = false;
        if (perfil.calibrado() && ClassificadorDeFalante.distancia(quem.medidas(), perfil) >= ClassificadorDeFalante.LIMITE_OUTRO) {
            perfil.reiniciar(); // você disse que ESTA é a sua voz e ela não bate com o perfil: o perfil estava contaminado por outras vozes
        }
        for (int i = 0; i < 3; i++) {
            ensinou |= perfil.aprender(quem.medidas());
        }
        if (!ensinou) {
            throw new RegraDeNegocioException("Aquela fala tinha pouca voz para eu aprender. Fale uma frase mais longa e peça de novo.");
        }
        perfilRepository.salvar(perfil.exportar());
        return "Certo, aprendi o tom da sua voz (" + perfil.amostras() + " falas guardadas).";
    }

    /** "Jarvis, essa voz é da Natalia": a fala do último chamado vira a voz dessa pessoa, mesmo que antes fosse confundida com a sua. */
    public synchronized String ensinarVozDe(QuemChamou quem, String nome) {
        VozesConhecidas conhecidas = vozesConhecidas;
        if (quem == null || quem.medidas() == null || conhecidas == null) {
            throw new RegraDeNegocioException("Não tenho a última fala para aprender a voz de " + nome + ".");
        }
        String limpo = nome == null ? "" : nome.strip();
        if (limpo.isEmpty()) {
            throw new RegraDeNegocioException("De quem é a voz? Diga o nome.");
        }
        Caracteristicas m = quem.medidas();
        for (int i = 0; i < 3; i++) {
            conhecidas.memorizar(limpo, m.f0(), m.zcr(), m.timbre());
        }
        if (quem.rotulo() != null) {
            nomesPorRotulo.put(rotuloNormalizado(quem.rotulo()), limpo);
        }
        try {
            pessoas.registrar(limpo, null, null, null, null);
        } catch (RegraDeNegocioException e) {
            log.debug("Não cadastrei {} como pessoa: {}", limpo, e.getMessage());
        }
        return "Certo, essa é a voz de " + limpo + ". Vou reconhecê-la daqui para frente.";
    }

    /** Quem fez o último chamado "Jarvis, ..." (voz reconhecida como a do usuário ou uma voz desconhecida). */
    public record QuemChamou(Falante falante, String rotulo, Instant quando, Caracteristicas medidas, String nome) {

        public QuemChamou(Falante falante, String rotulo, Instant quando, Caracteristicas medidas) {
            this(falante, rotulo, quando, medidas, null);
        }
    }

    /** Devolve (uma vez só) quem fez o último chamado por voz, se foi há menos de {@code validade}. */
    public Optional<QuemChamou> consumirQuemChamou(Duration validade) {
        QuemChamou q = ultimoChamado;
        ultimoChamado = null;
        if (q == null || Duration.between(q.quando(), Instant.now(clock)).compareTo(validade) > 0) {
            return Optional.empty();
        }
        return Optional.of(q);
    }

    private boolean ouvirChamado(Trecho trecho, Falante falante, String rotulo, Caracteristicas medidas) {
        ComandoPorVoz comando = comandoPorVoz;
        if (comando == null) {
            return false;
        }
        comando.transcricaoIniciada();
        try {
            String texto = transcritor.transcrever(trecho);
            Instant fim = trecho.inicio().plusMillis((long) (trecho.segundos() * 1000));
            if (comando.aoTexto(texto, fim)) {
                ultimoChamado = new QuemChamou(falante, rotulo, Instant.now(clock), medidas);
                log.info("Pedido por voz: janela de fala aberta ou ampliada.");
                return true;
            }
        } catch (FalhaDeVozException e) {
            log.warn("Não consegui transcrever sua fala para ver se era um chamado: {}", e.getMessage());
        } finally {
            comando.transcricaoTerminada();
        }
        return false;
    }

    private synchronized void guardarPalavras(String rotulo, Instant inicio, Instant fim, double segundos, String texto) {
        fecharConversasAntigas();
        Conversa conversa = conversas.stream()
                .filter(x -> x.rotulo.equals(rotulo) && !x.registrada
                        && Duration.between(x.fim, inicio).compareTo(INTERVALO_ENTRE_FALAS_DA_MESMA_CONVERSA) <= 0)
                .findFirst().orElse(null);
        if (conversa == null) {
            conversa = new Conversa(rotulo, inicio, fim);
            conversa.nome = nomesPorRotulo.get(rotulo);
            conversas.add(conversa);
        }
        conversa.fim = fim;
        conversa.segundos += segundos;
        if (texto != null && !FiltroDeSegredos.contemSegredo(texto)) {
            for (String trecho : texto.split("[.,;:!?\\n]+")) {
                // com o filtro ligado, frase com assunto sensível (saúde, religião...) é descartada inteira
                if (filtrarSensiveis && FiltroDeDadosSensiveis.contem(trecho)) {
                    continue;
                }
                for (String palavra : Textos.listaDePalavras(trecho)) {
                    if (palavra.length() >= 4 && !palavra.matches(".*\\d.*")
                            && (conversa.palavras.size() < MAXIMO_DE_PALAVRAS_POR_CONVERSA || conversa.palavras.containsKey(palavra))) {
                        conversa.palavras.merge(palavra, 1, Integer::sum);
                    }
                }
            }
        }
        // o texto original não é mantido em lugar nenhum: só as palavras-chave acima
    }

    // --- Quem era? ------------------------------------------------------------------------

    /**
     * Associa uma voz ("voz A") a uma pessoa, registrando as conversas dela como interações, ou a
     * ignora ("tv", "ignorar"). Vale para esta execução do Jarvis.
     */
    public synchronized String identificarVoz(String rotulo, String nome) {
        String chave = rotuloNormalizado(rotulo);
        if (!rotulosVistos.contains(chave)) {
            String conhecidas = rotulosVistos.isEmpty() ? "nenhuma voz foi captada ainda" : "vozes captadas: " + String.join(", ", rotulosVistos);
            throw new RegraDeNegocioException("Não ouvi \"" + rotulo + "\" nesta sessão (" + conhecidas + "). "
                    + "NÃO chame esta ferramenta de novo: diga ao usuário que não há essa voz para identificar e, se a escuta ambiente "
                    + "estiver desligada, que ela precisa estar ligada para captar vozes.");
        }
        String limpo = nome == null ? "" : nome.strip();
        if (limpo.isEmpty()) {
            throw new RegraDeNegocioException("Diga quem era (um nome) ou \"ignorar\" se não for uma pessoa.");
        }
        if (IGNORAR.contains(Textos.normalizar(limpo))) {
            rotulosIgnorados.add(chave);
            conversas.removeIf(c -> c.rotulo.equals(chave));
            return "Certo, ignoro a " + chave + " daqui para frente.";
        }
        int registradas = 0;
        nomesPorRotulo.put(chave, limpo);
        VozesConhecidas conhecidas = vozesConhecidas;
        if (conhecidas != null) {
            agrupador.medidasDe(chave).ifPresent(m -> conhecidas.memorizar(limpo, m.f0(), m.zcr(), m.timbre())); // fica gravada em disco
        }
        for (Conversa c : conversas) {
            if (c.rotulo.equals(chave) && !c.registrada) {
                c.nome = limpo;
                registrar(c);
                registradas++;
            }
        }
        return "Associei a " + chave + " a " + limpo + " e registrei " + registradas
                + (registradas == 1 ? " conversa" : " conversas") + ". Vou reconhecer essa voz sempre, inclusive depois de reabrir o Jarvis.";
    }

    private void registrar(Conversa c) {
        long minutos = Math.max(1, Math.round(c.segundos / 60));
        String hora = HORA.format(c.inicio.atZone(zona()));
        String base = "Conversa de uns " + minutos + " min por volta das " + hora + " (captada pelo microfone).";
        String assuntos = palavrasPrincipais(c);
        try {
            pessoas.registrar(c.nome, null, null, null, null); // quem o usuário nomeou entra como coadjuvante, não figurante
            try {
                pessoas.registrarInteracao(c.nome, assuntos.isEmpty() ? base : base + " Assuntos: " + assuntos + ".", Tom.NEUTRO, "ambiente", c.fim);
            } catch (RegraDeNegocioException e) {
                pessoas.registrarInteracao(c.nome, base, Tom.NEUTRO, "ambiente", c.fim);
            }
            c.registrada = true;
        } catch (RegraDeNegocioException e) {
            log.warn("Não consegui registrar a conversa da {} com {}: {}", c.rotulo, c.nome, e.getMessage());
            c.registrada = true; // não tenta de novo para não repetir o erro a cada pergunta
        }
        arquivar(c, c.nome);
    }

    /** Grava as palavras-chave da conversa no diário (em disco), uma vez só. */
    private void arquivar(Conversa c, String com) {
        if (diario == null || c.arquivada || c.palavras.isEmpty()) {
            return;
        }
        c.arquivada = true;
        diario.registrarAmbiente(com == null ? c.rotulo : com, c.fim, palavrasEmOrdem(c));
    }

    private void arquivarPendentes() {
        for (Conversa c : conversas) {
            arquivar(c, c.nome);
        }
    }

    /** Conversas de vozes já nomeadas viram interações quando terminam. */
    private void fecharConversasAntigas() {
        Instant agora = Instant.now(clock);
        for (Iterator<Conversa> it = conversas.iterator(); it.hasNext(); ) {
            Conversa c = it.next();
            if (Duration.between(c.fim, agora).compareTo(VALIDADE) > 0) {
                arquivar(c, c.nome);
                it.remove();
            } else if (c.nome != null && !c.registrada
                    && Duration.between(c.fim, agora).compareTo(INTERVALO_ENTRE_FALAS_DA_MESMA_CONVERSA) > 0) {
                registrar(c);
            }
        }
    }

    /**
     * Perguntas sobre vozes desconhecidas já encerradas.
     *
     * @param incluirAssuntos {@code false} quando o cérebro está na nuvem: as palavras-chave do que
     *                        outras pessoas disseram não podem sair do computador
     */
    public synchronized List<Pergunta> perguntas(boolean incluirAssuntos) {
        fecharConversasAntigas();
        List<Pergunta> perguntas = new ArrayList<>();
        for (String rotulo : vozesDesconhecidas()) {
            List<Conversa> dela = conversas.stream().filter(c -> c.rotulo.equals(rotulo) && !c.registrada).toList();
            double segundos = dela.stream().mapToDouble(c -> c.segundos).sum();
            Instant ultimaVez = dela.stream().map(c -> c.fim).max(Comparator.naturalOrder()).orElse(Instant.now(clock));
            String quando = HORA.format(ultimaVez.atZone(zona()));
            StringBuilder texto = new StringBuilder("Ouvi ").append(dela.size() == 1 ? "uma conversa" : dela.size() + " conversas")
                    .append(" de uma voz que não conheço (").append(rotulo).append("), até as ").append(quando)
                    .append(", somando uns ").append(Math.max(1, Math.round(segundos / 60))).append(" min.");
            if (incluirAssuntos) {
                String assuntos = dela.stream().map(this::palavrasPrincipais).filter(s -> !s.isEmpty()).collect(Collectors.joining(", "));
                if (!assuntos.isEmpty()) {
                    texto.append(" Palavras que apareceram: ").append(assuntos).append('.');
                }
            }
            texto.append(" Quem era? Se não for uma pessoa (TV, rádio), diga \"ignorar\".");
            perguntas.add(new Pergunta("voz:" + rotulo, 1, texto.toString()));
        }
        return perguntas;
    }

    /** Rótulos de vozes sem nome, com conversa já encerrada e longa o bastante. */
    private List<String> vozesDesconhecidas() {
        Instant agora = Instant.now(clock);
        Map<String, Double> segundos = new HashMap<>();
        Set<String> encerradas = new LinkedHashSet<>();
        for (Conversa c : conversas) {
            if (c.nome != null || c.registrada || rotulosIgnorados.contains(c.rotulo)) {
                continue;
            }
            segundos.merge(c.rotulo, c.segundos, Double::sum);
            if (Duration.between(c.fim, agora).compareTo(ESPERA_PARA_PERGUNTAR) >= 0) {
                encerradas.add(c.rotulo);
            }
        }
        return encerradas.stream().filter(r -> segundos.getOrDefault(r, 0.0) >= SEGUNDOS_MINIMOS_PARA_PERGUNTAR).sorted().toList();
    }

    /** Resumo dos ciclos para o prompt. */
    public String resumoDeRotinas() {
        return ciclos.resumo(Instant.now(clock));
    }

    // --- Apoio ----------------------------------------------------------------------------

    private String palavrasPrincipais(Conversa c) {
        return palavrasEmOrdem(c).stream().limit(PALAVRAS_NO_RESUMO).collect(Collectors.joining(", "));
    }

    private static List<String> palavrasEmOrdem(Conversa c) {
        return c.palavras.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey)
                .toList();
    }

    private static String rotuloNormalizado(String rotulo) {
        String n = Textos.normalizar(rotulo);
        if (n.matches("[a-h]")) {
            return "voz " + n;
        }
        return n.startsWith("voz ") ? "voz " + n.substring(4).trim() : n;
    }

    private ZoneId zona() {
        return clock.getZone();
    }
}
