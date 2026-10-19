package com.jarvis.application.ui;

import com.jarvis.application.dto.MensagemChatDto;
import com.jarvis.domain.texto.TabelasDeTexto;
import javafx.animation.FadeTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.transform.Rotate;
import javafx.util.Duration;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Monta os balões arredondados do chat: o do usuário à direita, o do Jarvis à esquerda e os avisos
 * do sistema centralizados e discretos. As cores ficam no jarvis.css (classes bolha-*).
 */
final class BolhasDeChat {

    static final double LARGURA_MAXIMA = 560;
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private BolhasDeChat() {
    }

    /**
     * Balão de resposta do Jarvis com "✓ boa" e "✎ corrigir" embaixo. Cada link roda uma vez: depois de usado
     * vira só um rótulo ("guardada"), para não gravar o mesmo exemplo duas vezes.
     */
    static HBox criar(MensagemChatDto mensagem, Runnable aoAprovar, Runnable aoCorrigir) {
        HBox linha = criar(mensagem);
        VBox bolha = (VBox) linha.getChildren().get(0);
        Label boa = acao("✓ boa");
        Label corrigir = acao("✎ corrigir");
        boa.setOnMouseClicked(e -> {
            e.consume();
            if (!usada(boa, corrigir)) {
                marcar(boa, "✓ guardada como exemplo", corrigir);
                aoAprovar.run();
            }
        });
        corrigir.setOnMouseClicked(e -> {
            e.consume();
            if (!usada(boa, corrigir)) {
                aoCorrigir.run();
            }
        });
        HBox acoes = new HBox(10, boa, corrigir);
        acoes.setAlignment(Pos.CENTER_LEFT);
        bolha.getChildren().add(acoes);
        return linha;
    }

    /** Depois de corrigida, a resposta mostra que virou exemplo. */
    static void marcarCorrigida(HBox linha) {
        VBox bolha = (VBox) linha.getChildren().get(0);
        Node ultimo = bolha.getChildren().get(bolha.getChildren().size() - 1);
        if (ultimo instanceof HBox acoes && acoes.getChildren().size() == 2
                && acoes.getChildren().get(0) instanceof Label boa && acoes.getChildren().get(1) instanceof Label corrigir) {
            marcar(corrigir, "✎ correção guardada como exemplo", boa);
        }
    }

    private static Label acao(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("bolha-acao");
        return l;
    }

    private static boolean usada(Label a, Label b) {
        return a.getStyleClass().contains("bolha-acao-feita") || b.getStyleClass().contains("bolha-acao-feita");
    }

    private static void marcar(Label feita, String texto, Label outra) {
        feita.setText(texto);
        feita.getStyleClass().add("bolha-acao-feita");
        outra.setVisible(false);
        outra.setManaged(false);
    }

    static HBox criar(MensagemChatDto mensagem) {
        Node conteudo = mensagem.remetente() == MensagemChatDto.Remetente.JARVIS && TabelasDeTexto.temTabela(mensagem.texto())
                ? painelComTabelas(mensagem.texto())
                : textoSimples(mensagem.texto());

        Label hora = new Label(mensagem.hora().format(HORA));
        hora.getStyleClass().add("bolha-hora");

        VBox bolha = new VBox(3);
        bolha.getStyleClass().add("bolha");
        bolha.getStyleClass().add(classeDe(mensagem.remetente()));
        bolha.getChildren().add(conteudo);
        if (mensagem.remetente() != MensagemChatDto.Remetente.SISTEMA) {
            bolha.getChildren().add(hora);
        }

        HBox linha = new HBox();
        linha.setAlignment(alinhamentoDe(mensagem.remetente()));
        linha.getChildren().add(bolha);
        return linha;
    }

    private static Label textoSimples(String conteudo) {
        Label texto = new Label(conteudo);
        texto.setWrapText(true);
        texto.setMaxWidth(LARGURA_MAXIMA);
        texto.getStyleClass().add("bolha-texto");
        return texto;
    }

    /**
     * Resposta com tabela: a tabela vira um painel ciberpunk que se inclina com o mouse (3D) e entra linha
     * por linha; a legenda e o gráfico ficam visíveis e o resto do texto fica recolhido atrás de um botão.
     */
    private static Node painelComTabelas(String conteudo) {
        VBox painel = new VBox(8);
        StringBuilder recolhido = new StringBuilder();
        List<TabelasDeTexto.Bloco> blocos = TabelasDeTexto.dividir(conteudo);
        for (int b = 0; b < blocos.size(); b++) {
            TabelasDeTexto.Bloco bloco = blocos.get(b);
            if (bloco instanceof TabelasDeTexto.Tabela tabela) {
                painel.getChildren().add(montarTabela(tabela));
                continue;
            }
            boolean antesDeTabela = b + 1 < blocos.size() && blocos.get(b + 1) instanceof TabelasDeTexto.Tabela;
            String[] linhas = ((TabelasDeTexto.Prosa) bloco).texto().split("\\R");
            for (int i = 0; i < linhas.length; i++) {
                String linha = linhas[i];
                if (antesDeTabela && i == 0) {
                    Label legenda = new Label(linha.toUpperCase(Locale.ROOT));
                    legenda.setWrapText(true);
                    legenda.setMaxWidth(LARGURA_MAXIMA);
                    legenda.getStyleClass().add("tabela-legenda");
                    painel.getChildren().add(legenda);
                } else if (antesDeTabela && linha.startsWith("Gráfico:")) {
                    Label grafico = new Label(linha.substring("Gráfico:".length()).strip());
                    grafico.getStyleClass().add("tabela-grafico");
                    painel.getChildren().add(grafico);
                } else {
                    recolhido.append(linha).append('\n');
                }
            }
        }
        String detalhes = recolhido.toString().strip();
        if (!detalhes.isEmpty()) {
            Label corpo = textoSimples(detalhes);
            corpo.setVisible(false);
            corpo.setManaged(false);
            Label botao = new Label("[+] TEXTO");
            botao.getStyleClass().add("tabela-botao");
            botao.setOnMouseClicked(e -> {
                boolean abrir = !corpo.isVisible();
                corpo.setVisible(abrir);
                corpo.setManaged(abrir);
                botao.setText(abrir ? "[-] TEXTO" : "[+] TEXTO");
            });
            painel.getChildren().addAll(botao, corpo);
        }
        return painel;
    }

    private static Node montarTabela(TabelasDeTexto.Tabela tabela) {
        GridPane grade = new GridPane();
        grade.getStyleClass().add("tabela-cyber");
        grade.setMaxWidth(LARGURA_MAXIMA);
        int colunas = tabela.cabecalho().size();
        for (int c = 0; c < colunas; c++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(c == 0 ? 34 : 66.0 / Math.max(1, colunas - 1));
            grade.getColumnConstraints().add(cc);
            grade.add(celula(tabela.cabecalho().get(c).toUpperCase(Locale.ROOT), "tabela-cabecalho"), c, 0);
        }
        for (int l = 0; l < tabela.linhas().size(); l++) {
            List<String> linha = tabela.linhas().get(l);
            boolean total = !linha.isEmpty() && linha.get(0).toUpperCase(Locale.ROOT).startsWith("NOTA");
            for (int c = 0; c < colunas; c++) {
                Label cel = celula(linha.get(c), c == 0 ? "tabela-rotulo" : "tabela-valor");
                if (total) {
                    cel.getStyleClass().add("tabela-total");
                }
                if (l % 2 == 1) {
                    cel.getStyleClass().add("tabela-zebra");
                }
                grade.add(cel, c, l + 1);
                // entrada em cascata: cada linha chega com um pequeno atraso, vinda da esquerda
                FadeTransition fade = new FadeTransition(Duration.millis(260), cel);
                fade.setFromValue(0);
                fade.setToValue(1);
                fade.setDelay(Duration.millis(90L * (l + 1)));
                fade.play();
                TranslateTransition desliza = new TranslateTransition(Duration.millis(260), cel);
                desliza.setFromX(-18);
                desliza.setToX(0);
                desliza.setDelay(Duration.millis(90L * (l + 1)));
                desliza.play();
            }
        }
        inclinarComOMouse(grade);
        return grade;
    }

    private static Label celula(String texto, String classe) {
        Label cel = new Label(texto);
        cel.setWrapText(true);
        cel.setMaxWidth(Double.MAX_VALUE);
        cel.getStyleClass().addAll("tabela-celula", classe);
        GridPane.setHgrow(cel, javafx.scene.layout.Priority.ALWAYS);
        return cel;
    }

    /** O painel se inclina em direção ao cursor (até uns 7 graus), como uma tela solta no ar. */
    private static void inclinarComOMouse(Node painel) {
        Rotate emX = new Rotate(0, Rotate.X_AXIS);
        Rotate emY = new Rotate(0, Rotate.Y_AXIS);
        painel.getTransforms().addAll(emY, emX);
        painel.addEventHandler(MouseEvent.MOUSE_MOVED, e -> {
            double w = Math.max(1, painel.getBoundsInLocal().getWidth());
            double h = Math.max(1, painel.getBoundsInLocal().getHeight());
            emY.setPivotX(w / 2);
            emY.setPivotY(h / 2);
            emX.setPivotX(w / 2);
            emX.setPivotY(h / 2);
            emY.setAngle((e.getX() / w - 0.5) * 14);
            emX.setAngle(-(e.getY() / h - 0.5) * 10);
        });
        painel.addEventHandler(MouseEvent.MOUSE_EXITED, e -> {
            emY.setAngle(0);
            emX.setAngle(0);
        });
    }

    static String classeDe(MensagemChatDto.Remetente remetente) {
        return switch (remetente) {
            case VOCE -> "bolha-voce";
            case JARVIS -> "bolha-jarvis";
            case SISTEMA -> "bolha-sistema";
        };
    }

    static Pos alinhamentoDe(MensagemChatDto.Remetente remetente) {
        return switch (remetente) {
            case VOCE -> Pos.CENTER_RIGHT;
            case JARVIS -> Pos.CENTER_LEFT;
            case SISTEMA -> Pos.CENTER;
        };
    }
}
