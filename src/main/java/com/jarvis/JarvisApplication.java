package com.jarvis;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Configuração raiz do Spring Boot. A aplicação é iniciada por {@link JarvisLauncher}, que
 * abre o JavaFX; o contexto do Spring é criado dentro do ciclo de vida do JavaFX.
 */
@SpringBootApplication
public class JarvisApplication {
}
