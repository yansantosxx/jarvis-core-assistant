package com.jarvis;

import com.jarvis.application.ui.JarvisFxApplication;
import javafx.application.Application;

/**
 * Ponto de entrada do processo. Precisa ser uma classe que NÃO estende
 * {@code javafx.application.Application}: com o JavaFX no classpath (e não no module path),
 * iniciar diretamente uma subclasse de Application falha com "JavaFX runtime components are missing".
 */
public final class JarvisLauncher {

    private JarvisLauncher() {
    }

    public static void main(String[] args) {
        Application.launch(JarvisFxApplication.class, args);
    }
}
