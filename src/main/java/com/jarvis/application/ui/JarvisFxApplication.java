package com.jarvis.application.ui;

import com.jarvis.JarvisApplication;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.util.Objects;

/**
 * Aplicação JavaFX com o contexto do Spring Boot dentro do seu ciclo de vida:
 * {@code init()} sobe o Spring (fora da thread da interface), {@code start()} monta a janela com
 * um controller criado pelo Spring e {@code stop()} fecha o contexto.
 */
public class JarvisFxApplication extends Application {

    private ConfigurableApplicationContext contexto;
    private Throwable falhaNaInicializacao;

    @Override
    public void init() {
        try {
            contexto = new SpringApplicationBuilder(JarvisApplication.class)
                    .headless(false)
                    .run(getParameters().getRaw().toArray(String[]::new));
        } catch (Throwable falha) {
            falhaNaInicializacao = falha;
        }
    }

    @Override
    public void start(Stage palco) throws IOException {
        if (falhaNaInicializacao != null) {
            mostrarFalhaFatal(falhaNaInicializacao);
            Platform.exit();
            return;
        }
        FXMLLoader carregador = new FXMLLoader(
                Objects.requireNonNull(getClass().getResource("/fxml/main.fxml"), "main.fxml não encontrado"));
        carregador.setControllerFactory(tipo -> contexto.getBean(tipo));

        Scene cena = new Scene(carregador.load(), 920, 660);
        cena.getStylesheets().add(Objects.requireNonNull(
                getClass().getResource("/css/jarvis.css"), "jarvis.css não encontrado").toExternalForm());

        palco.setTitle("J.A.R.V.I.S.");
        palco.setMinWidth(560);
        palco.setMinHeight(420);
        palco.setScene(cena);
        palco.show();
    }

    @Override
    public void stop() {
        if (contexto != null) {
            contexto.close();
        }
    }

    private static void mostrarFalhaFatal(Throwable falha) {
        Throwable causa = falha;
        while (causa.getCause() != null && causa.getCause() != causa) {
            causa = causa.getCause();
        }
        String detalhe = causa.getMessage() == null ? causa.getClass().getSimpleName() : causa.getMessage();
        String dica = detalhe.contains("ANTHROPIC_API_KEY")
                ? "\n\nDefina a variável de ambiente ANTHROPIC_API_KEY e abra o Jarvis de novo."
                : "";

        Alert alerta = new Alert(Alert.AlertType.ERROR);
        alerta.setTitle("J.A.R.V.I.S.");
        alerta.setHeaderText("Não foi possível iniciar o Jarvis");
        alerta.setContentText(detalhe + dica);
        alerta.showAndWait();
    }
}
