package com.jarvis.application.ui;

import com.jarvis.application.dto.MensagemChatDto;
import com.jarvis.application.service.JarvisApplicationService;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

/**
 * Controller da janela principal. Regra de ouro: nada que bloqueie (IA, rede, microfone, áudio)
 * roda na thread do JavaFX. Todo trabalho pesado vai para um {@link Task} executado em uma thread
 * de segundo plano; os callbacks de sucesso/falha do Task voltam para a thread da interface,
 * onde é seguro mexer nos componentes visuais.
 */
@Component
public class MainController {

    private enum Estado {
        OCIOSO, GRAVANDO, PROCESSANDO
    }

    @FXML
    private TextArea chatArea;
    @FXML
    private TextField inputField;
    @FXML
    private Button sendButton;
    @FXML
    private Button talkButton;
    @FXML
    private Label statusLabel;

    private final JarvisApplicationService servico;
    private final ExecutorService executor;

    /** Só é lido e escrito na thread do JavaFX. */
    private Estado estado = Estado.OCIOSO;

    public MainController(JarvisApplicationService servico,
                          @Qualifier("jarvisExecutor") ExecutorService executor) {
        this.servico = servico;
        this.executor = executor;
    }

    @FXML
    private void initialize() {
        adicionar(MensagemChatDto.sistema("Olá, sou o Jarvis. Digite uma mensagem ou clique em Falar."));
        aplicarEstado(Estado.OCIOSO, "Pronto");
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
            case PROCESSANDO -> {
                // ignora cliques enquanto o Jarvis está ocupado
            }
        }
    }

    // --- Fluxos -------------------------------------------------------------------------

    private void perguntar(String texto, boolean responderPorVoz) {
        adicionar(MensagemChatDto.voce(texto));
        aplicarEstado(Estado.PROCESSANDO, "Jarvis está pensando...");
        emSegundoPlano(
                () -> servico.conversar(texto),
                resposta -> {
                    adicionar(MensagemChatDto.jarvis(resposta));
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

    private void falar(String resposta) {
        aplicarEstado(Estado.PROCESSANDO, "Jarvis está falando...");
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
                vazio -> aplicarEstado(Estado.GRAVANDO, "Ouvindo... clique em Parar quando terminar"),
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
        this.estado = novoEstado;
        statusLabel.setText(status);

        boolean ocioso = novoEstado == Estado.OCIOSO;
        boolean gravando = novoEstado == Estado.GRAVANDO;

        inputField.setDisable(!ocioso);
        sendButton.setDisable(!ocioso);
        talkButton.setDisable(novoEstado == Estado.PROCESSANDO);
        talkButton.setText(gravando ? "Parar" : "Falar");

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
        chatArea.appendText(mensagem.formatar() + "\n\n");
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
