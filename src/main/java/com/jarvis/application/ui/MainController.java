package com.jarvis.application.ui;

import com.jarvis.application.dto.MensagemChatDto;
import com.jarvis.application.dto.OpcaoDto;
import com.jarvis.application.dto.PecaDto;
import com.jarvis.application.service.JarvisApplicationService;
import com.jarvis.application.service.LampadasService;
import com.jarvis.application.ui.plasma.PlasmaEngine;
import com.jarvis.application.ui.plasma.PlasmaView;
import com.jarvis.domain.ambiente.ComandoPorVoz;
import com.jarvis.domain.provedor.Peca;
import com.jarvis.domain.voice.CatalogoDeVozes;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;
import java.util.prefs.Preferences;

/**
 * Controller da janela principal. Regra de ouro: nada que bloqueie (IA, rede, microfone, áudio)
 * roda na thread do JavaFX. Todo trabalho pesado vai para um {@link Task} executado em uma thread
 * de segundo plano; os callbacks de sucesso/falha do Task voltam para a thread da interface,
 * onde é seguro mexer nos componentes visuais.
 *
 * <p>A interface tem o plasma (que muda de cor e ritmo conforme o estado e pulsa com a voz) e o
 * painel de interruptores, onde cada peça (cérebro, ouvido, voz) tem uma lâmpada acesa.
 */
@Component
public class MainController {

    private enum Estado {
        OCIOSO(PlasmaEngine.Modo.OCIOSO),
        GRAVANDO(PlasmaEngine.Modo.OUVINDO),
        PROCESSANDO(PlasmaEngine.Modo.PENSANDO),
        FALANDO(PlasmaEngine.Modo.FALANDO);

        private final PlasmaEngine.Modo modoDoPlasma;

        Estado(PlasmaEngine.Modo modoDoPlasma) {
            this.modoDoPlasma = modoDoPlasma;
        }
    }

    @FXML
    private VBox chatBox;
    @FXML
    private ScrollPane chatScroll;
    @FXML
    private Node menuPanel;
    @FXML
    private Button menuButton;
    @FXML
    private TextField inputField;
    @FXML
    private Button sendButton;
    @FXML
    private Button talkButton;
    @FXML
    private Label statusLabel;
    @FXML
    private Label resumoLabel;
    private static final int LIMITE_DE_BALOES = 80;

    @FXML
    private StackPane raiz;
    @FXML
    private VBox rodape;
    @FXML
    private VBox tituloBox;
    @FXML
    private Label avisoLabel;
    @FXML
    private Label estadoLabel;
    @FXML
    private Button textoButton;
    @FXML
    private PlasmaView plasma;
    @FXML
    private VBox lampadasBox;
    @FXML
    private Button atualizarButton;
    @FXML
    private Button ambienteButton;

    @FXML
    private ComboBox<CatalogoDeVozes.VozLocal> vozCombo;

    /** Verdadeiro enquanto a lista de vozes é preenchida por código, para não tratar como escolha do usuário. */
    private boolean preenchendoVozes;

    private final JarvisApplicationService servico;
    private final LampadasService lampadas;
    private final ExecutorService executor;

    /** Último estado conhecido do painel (só na thread do JavaFX). */
    private final Map<Peca, PecaDto> painel = new EnumMap<>(Peca.class);

    /** Só é lido e escrito na thread do JavaFX. */
    private Estado estado = Estado.OCIOSO;

    /** Falso (padrão): sem campo de texto nem conversa na tela; clica-se na tela para falar. Verdadeiro: o prompt de antes. */
    private boolean modoTexto;
    private javafx.animation.SequentialTransition avisoAtual;
    /** O passo que o serviço informou ("Pesquisando na web..."); vale só enquanto o Jarvis está processando. */
    private String progressoAtual;
    private static final String PREFERENCIA_MODO_TEXTO = "modoTexto";

    public MainController(JarvisApplicationService servico, LampadasService lampadas,
                          @Qualifier("jarvisExecutor") ExecutorService executor) {
        this.servico = servico;
        this.lampadas = lampadas;
        this.executor = executor;
    }

    @FXML
    private void initialize() {
        plasma.setFonteDeNivel(servico::nivelDeAudio);
        modoTexto = lerPreferenciaDoModoTexto();
        raiz.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_CLICKED, this::aoClicarNaTela);
        // arrastar um PDF, Word, print ou foto para a janela: o Jarvis lê e explica
        raiz.setOnDragOver(e -> {
            if (e.getDragboard().hasFiles()) {
                e.acceptTransferModes(TransferMode.COPY);
            }
            e.consume();
        });
        raiz.setOnDragDropped(e -> {
            List<File> soltos = e.getDragboard().hasFiles() ? e.getDragboard().getFiles() : List.of();
            e.setDropCompleted(!soltos.isEmpty());
            e.consume();
            if (!soltos.isEmpty()) {
                explicarArquivo(soltos.get(0).toPath());
            }
        });
        servico.aoProgresso(passo -> javafx.application.Platform.runLater(() -> {
            progressoAtual = passo;
            plasma.setPesquisando(estado == Estado.PROCESSANDO && passo != null && passo.toLowerCase().contains("pesquis"));
            if (estado == Estado.PROCESSANDO) {
                statusLabel.setText(passo);
                atualizarOrientacao();
            }
        }));
        menuPanel.setVisible(false);
        menuPanel.setManaged(false);
        chatBox.heightProperty().addListener((observavel, antes, depois) -> chatScroll.setVvalue(1.0));
        if (modoTexto) {
            adicionar(MensagemChatDto.sistema("Olá, sou o Jarvis. Digite uma mensagem ou clique em Falar."));
        }
        aplicarEstado(Estado.OCIOSO, "Pronto");
        aplicarModoTexto();
        if (!modoTexto) {
            avisar("Clique na tela e fale.");
        }
        recarregarPainel(false);
        atualizarBotaoDoAmbiente();
        carregarVozes();
        servico.aoLembrar(this::mostrarLembrete); // chamado de outra thread
        servico.aoSilencioNaGravacao(() -> javafx.application.Platform.runLater(() -> {
            if (estado == Estado.GRAVANDO) {
                pararGravacaoETranscrever(); // você falou e silenciou: envia sozinho
            }
        }));
        servico.aoComandoDeVoz(new ComandoPorVoz.Ouvinte() {
            @Override
            public void janelaAberta() {
                javafx.application.Platform.runLater(() -> statusLabel.setText("Ouvindo seu pedido... (1 s de silêncio envia)"));
            }

            @Override
            public void janelaFechadaSemPedido() {
                javafx.application.Platform.runLater(() -> {
                    statusLabel.setText("Pronto");
                    adicionar(MensagemChatDto.sistema("Você me chamou, mas não ouvi o pedido. Diga \"Jarvis, ...\" e o que precisa."));
                });
            }

            @Override
            public void enviar(String pedido) {
                javafx.application.Platform.runLater(() -> {
                    if (estado == Estado.OCIOSO) {
                        perguntar(pedido, true);
                    } else {
                        adicionar(MensagemChatDto.sistema("Ouvi \"" + pedido + "\", mas eu estava ocupado. Diga de novo."));
                    }
                });
            }
        });
    }

    /** Com a escuta ambiente ligada o microfone já está aberto: o jeito de falar é chamar por voz, então o botão Falar fica desligado. */
    private void atualizarBotaoFalar() {
        boolean ambiente = servico.escutaAmbienteLigada();
        boolean ocupado = estado == Estado.PROCESSANDO;
        talkButton.setDisable(ocupado || (ambiente && estado != Estado.GRAVANDO && estado != Estado.FALANDO));
        talkButton.setTooltip(ambiente ? new Tooltip("Escuta ambiente ligada: chame por voz, dizendo \"Jarvis, ...\" e fique 1 s em silêncio para enviar.") : null);
    }

    /** Avisos que chegaram enquanto o Jarvis estava ocupado; saem na fala assim que ele ficar livre. */
    private final List<String> avisosParaFalar = new ArrayList<>();

    /** Mostra o aviso de um lembrete na conversa agora; a voz sai agora se o Jarvis estiver livre, ou logo depois da fala atual. */
    private void mostrarLembrete(String texto) {
        javafx.application.Platform.runLater(() -> {
            adicionar(MensagemChatDto.jarvis("🔔 " + texto));
            avisosParaFalar.add(texto);
            if (estado == Estado.OCIOSO) {
                falarAvisosPendentes(false);
            }
        });
    }

    /** Fala os avisos que esperavam, emendados ("Inclusive, ..."). Só chamado com o Jarvis livre. */
    private void falarAvisosPendentes(boolean emendar) {
        if (avisosParaFalar.isEmpty()) {
            return;
        }
        String juntos = String.join(". E também, ", avisosParaFalar.stream()
                .map(a -> Character.toLowerCase(a.charAt(0)) + a.substring(1)).toList());
        String fala = emendar ? "Inclusive, " + juntos : juntos;
        avisosParaFalar.clear();
        falar(fala);
    }

    private void carregarVozes() {
        preenchendoVozes = true;
        try {
            vozCombo.setConverter(new javafx.util.StringConverter<>() {
                @Override
                public String toString(CatalogoDeVozes.VozLocal voz) {
                    return voz == null ? "" : voz.nome();
                }

                @Override
                public CatalogoDeVozes.VozLocal fromString(String texto) {
                    return null;
                }
            });
            vozCombo.getItems().setAll(servico.vozesDisponiveis());
            vozCombo.setValue(servico.vozAtual().orElse(null));
            if (vozCombo.getItems().isEmpty()) {
                vozCombo.setTooltip(new Tooltip("Nenhuma voz do Piper encontrada. Rode scripts\\instalar-local.ps1."));
            }
        } finally {
            preenchendoVozes = false;
        }
    }

    @FXML
    private void onEscolherVoz() {
        CatalogoDeVozes.VozLocal escolhida = vozCombo.getValue();
        if (preenchendoVozes || escolhida == null || estado != Estado.OCIOSO) {
            return;
        }
        emSegundoPlano(
                () -> servico.escolherVoz(escolhida.id()),
                voz -> {
                    adicionar(MensagemChatDto.sistema("Voz trocada para " + voz.nome()
                            + ". Vale para a voz local (Piper); se a lâmpada de voz acesa for outra, ela não muda."));
                    falar("Olá, eu sou o Jarvis. Esta é a minha nova voz.");
                },
                erro -> adicionar(MensagemChatDto.sistema("Voz: " + mensagemDe(erro))));
    }

    // --- Eventos da interface -----------------------------------------------------------

    @FXML
    private void onEnviar() {
        if (estado != Estado.OCIOSO) {
            return;
        }
        String texto = inputField.getText() == null ? "" : inputField.getText().trim();
        if (texto.isEmpty()) {
            return;
        }
        inputField.clear();
        perguntar(texto, false);
    }

    @FXML
    private void onFalar() {
        switch (estado) {
            case OCIOSO -> iniciarGravacao();
            case GRAVANDO -> pararGravacaoETranscrever();
            case FALANDO -> calar();
            case PROCESSANDO -> {
                // ignora cliques enquanto o Jarvis está pensando
            }
        }
    }

    /** Corta a fala do Jarvis (botão Calar ou tecla Esc). O clique na tela continua sem cortar. */
    public void calar() {
        if (estado != Estado.FALANDO) {
            return;
        }
        emSegundoPlano(() -> {
            servico.interromperFala();
            return null;
        }, vazio -> { }, erro -> { });
    }

    @FXML
    private void onAlternarAmbiente() {
        if (estado != Estado.OCIOSO) {
            return;
        }
        ambienteButton.setDisable(true);
        emSegundoPlano(
                servico::alternarEscutaAmbiente,
                mensagem -> {
                    atualizarBotaoDoAmbiente();
                    adicionar(MensagemChatDto.sistema(mensagem));
                },
                erro -> {
                    atualizarBotaoDoAmbiente();
                    adicionar(MensagemChatDto.sistema("Escuta ambiente: " + mensagemDe(erro)));
                });
    }

    private void atualizarBotaoDoAmbiente() {
        boolean ligada = servico.escutaAmbienteLigada();
        ambienteButton.setText(ligada ? "Escuta ambiente: LIGADA" : "Escuta ambiente: desligada");
        ambienteButton.getStyleClass().remove("gravando");
        if (ligada) {
            ambienteButton.getStyleClass().add("gravando");
        }
        ambienteButton.setDisable(estado != Estado.OCIOSO);
        atualizarBotaoFalar();
    }

    @FXML
    private void onAtualizarPainel() {
        if (estado == Estado.OCIOSO) {
            recarregarPainel(true);
        }
    }

    // --- Interruptores (lâmpadas) -------------------------------------------------------

    /** Verifica todas as lâmpadas em segundo plano (inclui chamadas de rede) e redesenha o painel. */
    private void recarregarPainel(boolean avisar) {
        atualizarButton.setDisable(true);
        emSegundoPlano(
                lampadas::painel,
                pecas -> {
                    painel.clear();
                    pecas.forEach(peca -> painel.put(peca.peca(), peca));
                    desenharPainel();
                    if (avisar) {
                        adicionar(MensagemChatDto.sistema("Interruptores verificados."));
                    }
                },
                erro -> {
                    atualizarButton.setDisable(estado != Estado.OCIOSO);
                    adicionar(MensagemChatDto.sistema("Não foi possível verificar os interruptores: " + mensagemDe(erro)));
                });
    }

    private void acender(Peca peca, OpcaoDto opcao) {
        if (estado != Estado.OCIOSO || opcao.ativa()) {
            return;
        }
        aplicarEstado(Estado.PROCESSANDO, "Trocando " + peca.rotulo().toLowerCase() + " para " + opcao.rotulo() + "...");
        emSegundoPlano(
                () -> lampadas.selecionar(peca, opcao.id()),
                atualizada -> {
                    painel.put(peca, atualizada);
                    desenharPainel();
                    adicionar(MensagemChatDto.sistema(peca.rotulo() + ": agora usando " + opcao.rotulo() + "."));
                    aplicarEstado(Estado.OCIOSO, "Pronto");
                },
                erro -> {
                    adicionar(MensagemChatDto.sistema(peca.rotulo() + " continua como estava. " + mensagemDe(erro)));
                    aplicarEstado(Estado.OCIOSO, "Pronto");
                });
    }

    /** Monta uma linha por peça, com um botão-lâmpada para cada opção. */
    private void desenharPainel() {
        lampadasBox.getChildren().clear();
        StringBuilder resumo = new StringBuilder();
        for (Peca peca : Peca.values()) {
            PecaDto dto = painel.get(peca);
            if (dto == null) {
                continue;
            }
            VBox bloco = new VBox(6);
            Label titulo = new Label(peca.rotulo().toUpperCase() + "  ·  " + peca.funcao());
            titulo.getStyleClass().add("peca-titulo");
            bloco.getChildren().add(titulo);

            for (OpcaoDto opcao : dto.opcoes()) {
                Button lampada = new Button((opcao.ativa() ? "●  " : "○  ") + opcao.rotulo() + "  ·  " + opcao.descricao());
                lampada.getStyleClass().add("lampada");
                lampada.getStyleClass().add(opcao.gratuitoLocal() ? "local" : "nuvem");
                if (opcao.ativa()) {
                    lampada.getStyleClass().add("acesa");
                    resumo.append(opcao.rotulo()).append("  ·  ");
                }
                if (!opcao.disponivel()) {
                    lampada.getStyleClass().add("indisponivel");
                }
                lampada.setTooltip(new Tooltip(!opcao.disponivel()
                        ? "Indisponível: " + opcao.motivo()
                        : (opcao.ativa() ? "Acesa" : "Clique para acender")
                                + (opcao.gratuitoLocal() ? " (grátis e local)" : " (nuvem: usa sua chave de API)")));
                lampada.setOnAction(evento -> acender(peca, opcao));
                bloco.getChildren().add(lampada);
            }
            lampadasBox.getChildren().add(bloco);
        }
        resumoLabel.setText(resumo.length() < 5 ? "" : resumo.substring(0, resumo.length() - 5));
        aplicarEstado(estado, statusLabel.getText());
    }

    // --- Fluxos -------------------------------------------------------------------------

    private void perguntar(String texto, boolean responderPorVoz) {
        adicionar(MensagemChatDto.voce(texto));
        aplicarEstado(Estado.PROCESSANDO, "Jarvis está pensando...");
        emSegundoPlano(
                () -> servico.conversar(texto),
                resposta -> {
                    adicionarResposta(texto, resposta);
                    atualizarBotaoDoAmbiente(); // um comando de voz pode ter ligado/desligado a escuta
                    carregarVozes(); // ...ou trocado a voz do Jarvis
                    if (responderPorVoz) {
                        falar(resposta);
                    } else {
                        aplicarEstado(Estado.OCIOSO, "Pronto");
                    }
                },
                erro -> {
                    adicionar(MensagemChatDto.sistema("Erro: " + mensagemDe(erro)));
                    aplicarEstado(Estado.OCIOSO, "Pronto");
                });
    }

    /** Um arquivo solto na janela: o Jarvis copia para "recebidos", lê e explica (e fala, se a conversa não estiver na tela). */
    private void explicarArquivo(Path arquivo) {
        if (estado != Estado.OCIOSO) {
            adicionar(MensagemChatDto.sistema("Espere eu terminar o que estou fazendo e solte o arquivo de novo."));
            return;
        }
        adicionar(MensagemChatDto.voce("📎 " + arquivo.getFileName()));
        aplicarEstado(Estado.PROCESSANDO, "Lendo " + arquivo.getFileName() + "...");
        emSegundoPlano(
                () -> servico.explicarArquivo(arquivo),
                resposta -> {
                    adicionar(MensagemChatDto.jarvis(resposta));
                    if (modoTexto) {
                        aplicarEstado(Estado.OCIOSO, "Pronto");
                    } else {
                        falar(resposta);
                    }
                },
                erro -> {
                    adicionar(MensagemChatDto.sistema("Não consegui ler o arquivo: " + mensagemDe(erro)));
                    aplicarEstado(Estado.OCIOSO, "Pronto");
                });
    }

    private void falar(String resposta) {
        aplicarEstado(Estado.FALANDO, "Jarvis está falando...");
        emSegundoPlano(
                () -> {
                    servico.falar(resposta);
                    return null;
                },
                vazio -> aplicarEstado(Estado.OCIOSO, "Pronto"),
                erro -> {
                    adicionar(MensagemChatDto.sistema("Voz indisponível: " + mensagemDe(erro)));
                    aplicarEstado(Estado.OCIOSO, "Pronto");
                });
    }

    private void iniciarGravacao() {
        aplicarEstado(Estado.PROCESSANDO, "Abrindo o microfone...");
        emSegundoPlano(
                () -> {
                    servico.iniciarGravacao();
                    return null;
                },
                vazio -> aplicarEstado(Estado.GRAVANDO, "Ouvindo... fale e fique 1 s em silêncio para enviar (ou clique em Parar)"),
                erro -> {
                    adicionar(MensagemChatDto.sistema("Microfone: " + mensagemDe(erro)));
                    aplicarEstado(Estado.OCIOSO, "Pronto");
                });
    }

    private void pararGravacaoETranscrever() {
        aplicarEstado(Estado.PROCESSANDO, "Transcrevendo sua fala...");
        emSegundoPlano(
                servico::pararGravacaoETranscrever,
                texto -> {
                    if (texto == null || texto.isBlank()) {
                        adicionar(MensagemChatDto.sistema("Não consegui entender o áudio. Tente de novo."));
                        aplicarEstado(Estado.OCIOSO, "Pronto");
                    } else {
                        perguntar(texto, true);
                    }
                },
                erro -> {
                    adicionar(MensagemChatDto.sistema("Transcrição: " + mensagemDe(erro)));
                    aplicarEstado(Estado.OCIOSO, "Pronto");
                });
    }

    // --- Infraestrutura da interface ----------------------------------------------------

    /**
     * Roda {@code trabalho} em segundo plano. {@code aoConcluir} e {@code aoFalhar} são chamados
     * na thread do JavaFX.
     */
    private <T> void emSegundoPlano(Callable<T> trabalho, Consumer<T> aoConcluir, Consumer<Throwable> aoFalhar) {
        Task<T> tarefa = new Task<>() {
            @Override
            protected T call() throws Exception {
                return trabalho.call();
            }
        };
        tarefa.setOnSucceeded(evento -> aoConcluir.accept(tarefa.getValue()));
        tarefa.setOnFailed(evento -> aoFalhar.accept(tarefa.getException()));
        executor.execute(tarefa);
    }

    private void aplicarEstado(Estado novoEstado, String status) {
        boolean acabouDeFalar = this.estado == Estado.FALANDO;
        this.estado = novoEstado;
        if (novoEstado != Estado.PROCESSANDO) {
            progressoAtual = null;
            plasma.setPesquisando(false);
        }
        statusLabel.setText(status);

        boolean ocioso = novoEstado == Estado.OCIOSO;
        boolean gravando = novoEstado == Estado.GRAVANDO;

        inputField.setDisable(!ocioso);
        sendButton.setDisable(!ocioso);
        atualizarBotaoFalar();
        talkButton.setText(gravando ? "Parar" : novoEstado == Estado.FALANDO ? "Calar" : "Falar");
        atualizarButton.setDisable(!ocioso);
        ambienteButton.setDisable(!ocioso);
        vozCombo.setDisable(!ocioso);
        if (ocioso && !avisosParaFalar.isEmpty()) {
            javafx.application.Platform.runLater(() -> falarAvisosPendentes(acabouDeFalar)); // depois que este estado terminar de ser aplicado
        }
        lampadasBox.setDisable(!ocioso);
        plasma.setModo(novoEstado.modoDoPlasma);
        atualizarOrientacao();

        if (gravando) {
            if (!talkButton.getStyleClass().contains("gravando")) {
                talkButton.getStyleClass().add("gravando");
            }
        } else {
            talkButton.getStyleClass().remove("gravando");
        }
        if (ocioso) {
            inputField.requestFocus();
        }
    }

    private void adicionar(MensagemChatDto mensagem) {
        if (!modoTexto && mensagem.remetente() == MensagemChatDto.Remetente.SISTEMA) {
            avisar(mensagem.texto());   // sem a conversa na tela, os avisos do sistema aparecem por alguns segundos
        }
        colocarNaConversa(BolhasDeChat.criar(mensagem));
    }

    /** A resposta do Jarvis com "✓ boa" e "✎ corrigir": o que você aprova ou corrige vira exemplo para o ajuste fino. */
    private void adicionarResposta(String pergunta, String resposta) {
        HBox[] linha = new HBox[1];
        linha[0] = BolhasDeChat.criar(MensagemChatDto.jarvis(resposta),
                () -> guardarExemplo(pergunta, resposta, true, null),
                () -> pedirCorrecao(pergunta, resposta).ifPresent(certa -> guardarExemplo(pergunta, certa, false, linha[0])));
        colocarNaConversa(linha[0]);
    }

    private void guardarExemplo(String pergunta, String resposta, boolean aprovada, HBox balaoCorrigido) {
        emSegundoPlano(
                () -> servico.guardarExemplo(pergunta, resposta, aprovada),
                mensagem -> {
                    if (balaoCorrigido != null) {
                        BolhasDeChat.marcarCorrigida(balaoCorrigido);
                    }
                    adicionar(MensagemChatDto.sistema(mensagem));
                },
                erro -> adicionar(MensagemChatDto.sistema("Não guardei o exemplo: " + mensagemDe(erro))));
    }

    /** Uma janelinha com a resposta do Jarvis já escrita, para você trocar pelo que seria o certo. */
    private Optional<String> pedirCorrecao(String pergunta, String resposta) {
        Dialog<String> janela = new Dialog<>();
        janela.setTitle("Corrigir o Jarvis");
        janela.setHeaderText("Você perguntou: " + (pergunta.length() > 140 ? pergunta.substring(0, 139) + "…" : pergunta)
                + "\nEscreva a resposta que ele deveria ter dado. Ela vira um exemplo para o ajuste fino.");
        if (chatBox.getScene() != null) {
            janela.initOwner(chatBox.getScene().getWindow());
        }
        TextArea campo = new TextArea(resposta);
        campo.setWrapText(true);
        campo.setPrefRowCount(6);
        campo.setPrefColumnCount(50);
        janela.getDialogPane().setContent(campo);
        janela.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        janela.setResultConverter(botao -> botao == ButtonType.OK ? campo.getText().strip() : null);
        Platform.runLater(campo::requestFocus);
        return janela.showAndWait().filter(t -> !t.isBlank() && !t.equals(resposta.strip()));
    }

    private void colocarNaConversa(HBox linhaDoBalao) {
        chatBox.getChildren().add(linhaDoBalao);
        while (chatBox.getChildren().size() > LIMITE_DE_BALOES) {
            chatBox.getChildren().remove(0);
        }
        chatScroll.setVvalue(1.0);   // o ouvinte de altura (initialize) repete depois do layout
    }

    // --- Modo sem escrita: clique na tela para falar -----------------------------------------

    private static boolean lerPreferenciaDoModoTexto() {
        try {
            return Preferences.userNodeForPackage(MainController.class).getBoolean(PREFERENCIA_MODO_TEXTO, false);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static void guardarPreferenciaDoModoTexto(boolean ligado) {
        try {
            Preferences.userNodeForPackage(MainController.class).putBoolean(PREFERENCIA_MODO_TEXTO, ligado);
        } catch (RuntimeException e) {
            // sem preferências gravadas, o padrão (sem prompt) volta na próxima abertura
        }
    }

    @FXML
    private void onAlternarTexto() {
        modoTexto = !modoTexto;
        guardarPreferenciaDoModoTexto(modoTexto);
        aplicarModoTexto();
    }

    /** Mostra ou esconde o prompt, o histórico, o título e o estado conforme o modo. */
    private void aplicarModoTexto() {
        rodape.setVisible(modoTexto);
        rodape.setManaged(modoTexto);
        tituloBox.setVisible(modoTexto);
        tituloBox.setManaged(modoTexto);
        resumoLabel.setVisible(modoTexto);
        resumoLabel.setManaged(modoTexto);
        atualizarOrientacao();
        textoButton.setText(modoTexto ? "Prompt e conversa: LIGADO" : "Prompt e conversa: desligado");
        textoButton.getStyleClass().remove("gravando");
        if (modoTexto) {
            textoButton.getStyleClass().add("gravando");
            avisoLabel.setVisible(false);
            inputField.requestFocus();
        }
    }

    /** A orientação mínima do modo sem escrita: uma frase pequena e discreta com o que o Jarvis está fazendo e o que o usuário pode fazer. */
    private void atualizarOrientacao() {
        estadoLabel.setVisible(!modoTexto);
        estadoLabel.setManaged(!modoTexto);
        if (modoTexto) {
            return;
        }
        estadoLabel.setText(switch (estado) {
            case OCIOSO -> "clique na tela para falar";
            case GRAVANDO -> "ouvindo... clique para enviar";
            case PROCESSANDO -> progressoAtual != null ? progressoAtual.toLowerCase() : "pensando...";
            case FALANDO -> "respondendo...";
        });
    }

    /** Um aviso curto no pé da tela que some sozinho (só no modo sem escrita). */
    private void avisar(String texto) {
        if (modoTexto || texto == null || texto.isBlank()) {
            return;
        }
        if (avisoAtual != null) {
            avisoAtual.stop();
        }
        avisoLabel.setText(texto.length() > 220 ? texto.substring(0, 217) + "..." : texto);
        avisoLabel.setOpacity(0);
        avisoLabel.setVisible(true);
        javafx.animation.FadeTransition entra = new javafx.animation.FadeTransition(javafx.util.Duration.millis(350), avisoLabel);
        entra.setToValue(1);
        javafx.animation.PauseTransition fica = new javafx.animation.PauseTransition(
                javafx.util.Duration.seconds(Math.min(10, 3 + texto.length() / 25.0)));
        javafx.animation.FadeTransition sai = new javafx.animation.FadeTransition(javafx.util.Duration.millis(900), avisoLabel);
        sai.setToValue(0);
        avisoAtual = new javafx.animation.SequentialTransition(entra, fica, sai);
        avisoAtual.setOnFinished(e -> avisoLabel.setVisible(false));
        avisoAtual.play();
    }

    /** Clique na tela: abre o microfone, e um segundo clique (ou 1 s de silêncio) envia; durante a fala do Jarvis, interrompe. */
    private void aoClicarNaTela(javafx.scene.input.MouseEvent evento) {
        if (modoTexto || !evento.isStillSincePress() || evento.getButton() != javafx.scene.input.MouseButton.PRIMARY
                || dentroDe(evento.getTarget(), menuPanel, menuButton)) {
            return;
        }
        if (menuPanel.isVisible()) {
            onAlternarMenu();   // o primeiro clique fora do menu só o fecha
            return;
        }
        switch (estado) {
            case OCIOSO -> {
                if (servico.escutaAmbienteLigada()) {
                    avisar("A escuta ambiente está ligada: diga \"Jarvis, ...\" e fique 1 segundo em silêncio.");
                } else {
                    iniciarGravacao();
                }
            }
            case GRAVANDO -> pararGravacaoETranscrever();
            case FALANDO, PROCESSANDO -> {
                // respondendo ou pensando: o clique não corta a resposta (ela termina sozinha)
            }
        }
    }

    private static boolean dentroDe(Object alvo, Node... areas) {
        Node no = alvo instanceof Node n ? n : null;
        while (no != null) {
            for (Node area : areas) {
                if (no == area) {
                    return true;
                }
            }
            no = no.getParent();
        }
        return false;
    }

    /** Abre e fecha o menu das três linhas (interruptores, voz e escuta ambiente). */
    @FXML
    void onAlternarMenu() {
        boolean abrir = !menuPanel.isVisible();
        menuPanel.setVisible(abrir);
        menuPanel.setManaged(abrir);
        menuButton.getStyleClass().remove("aberto");
        if (abrir) {
            menuButton.getStyleClass().add("aberto");
        }
    }

    private static String mensagemDe(Throwable erro) {
        if (erro == null) {
            return "falha desconhecida";
        }
        if (erro.getMessage() != null && !erro.getMessage().isBlank()) {
            return erro.getMessage();
        }
        Throwable causa = erro;
        while (causa.getCause() != null && causa.getCause() != causa) {
            causa = causa.getCause();
        }
        return causa.getMessage() != null ? causa.getMessage() : causa.getClass().getSimpleName();
    }
}
