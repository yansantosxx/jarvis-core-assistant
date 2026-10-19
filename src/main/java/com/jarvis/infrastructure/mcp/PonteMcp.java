package com.jarvis.infrastructure.mcp;

import dev.langchain4j.service.tool.ToolProvider;
import dev.langchain4j.service.tool.ToolProviderResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Liga o Jarvis a servidores MCP (e-mail, calendário, web...) configurados em {@code jarvis.mcp}.
 * As ferramentas desses servidores viram ferramentas do General, só quando a mensagem pede o
 * grupo EXTERNO. Os servidores só são iniciados no primeiro uso.
 *
 * <p>A biblioteca MCP do LangChain4j é chamada por reflexão, de propósito: este código não pôde ser
 * compilado contra ela no ambiente de desenvolvimento, e assim um nome de classe diferente do
 * esperado vira um aviso claro na conversa, nunca um erro que impede o Jarvis de abrir.
 */
public class PonteMcp implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(PonteMcp.class);

    /** Um servidor MCP: {@code comando} (processo local, ex.: npx ...) ou {@code url} (HTTP). */
    public record Servidor(String nome, List<String> comando, String url, List<String> palavras, boolean ativo) {

        public Servidor {
            comando = comando == null ? List.of() : List.copyOf(comando);
            palavras = palavras == null ? List.of() : List.copyOf(palavras);
            url = url == null ? "" : url;
        }
    }

    private static final String STDIO = "dev.langchain4j.mcp.client.transport.stdio.StdioMcpTransport";
    private static final String HTTP = "dev.langchain4j.mcp.client.transport.http.StreamableHttpMcpTransport";
    private static final String CLIENTE = "dev.langchain4j.mcp.client.DefaultMcpClient";
    private static final String PROVEDOR = "dev.langchain4j.mcp.McpToolProvider";

    private final List<Servidor> servidores;
    private final List<AutoCloseable> clientes = new ArrayList<>();
    private ToolProvider provedor;
    private String falha;

    public PonteMcp(List<Servidor> servidores) {
        this.servidores = servidores.stream().filter(Servidor::ativo).toList();
    }

    public boolean configurada() {
        return !servidores.isEmpty();
    }

    /** Palavras que fazem o roteador escolher o grupo EXTERNO. */
    public List<String> palavrasGatilho() {
        return servidores.stream().flatMap(s -> s.palavras().stream()).toList();
    }

    /**
     * O provedor de ferramentas, criado na primeira vez. Se não der, devolve um provedor que
     * explica o motivo em vez de lançar exceção.
     */
    public synchronized ToolProvider provedor() {
        if (provedor == null) {
            try {
                provedor = criar();
                falha = null;
            } catch (ReflectiveOperationException | RuntimeException e) {
                Throwable causa = e.getCause() != null ? e.getCause() : e;
                falha = "Não consegui ligar os servidores MCP: " + (causa instanceof ClassNotFoundException
                        ? "a biblioteca MCP do LangChain4j não tem a classe " + causa.getMessage() + " (versão diferente da esperada)"
                        : causa.getClass().getSimpleName() + ": " + causa.getMessage());
                log.warn(falha, e);
                return semFerramentas();
            }
        }
        return provedor;
    }

    public synchronized String ultimaFalha() {
        return falha;
    }

    @Override
    public synchronized void close() {
        for (AutoCloseable c : clientes) {
            try {
                c.close();
            } catch (Exception e) {
                log.debug("Fechando cliente MCP: {}", e.getMessage());
            }
        }
        clientes.clear();
        provedor = null;
    }

    // --- Reflexão -------------------------------------------------------------------------

    private ToolProvider criar() throws ReflectiveOperationException {
        List<Object> criados = new ArrayList<>();
        for (Servidor s : servidores) {
            Object transporte;
            if (!s.comando().isEmpty()) {
                Object b = chamar(Class.forName(STDIO), "builder");
                chamar(b, "command", s.comando());
                transporte = chamar(b, "build");
            } else if (!s.url().isBlank()) {
                Object b = chamar(Class.forName(HTTP), "builder");
                chamar(b, "url", s.url());
                transporte = chamar(b, "build");
            } else {
                throw new IllegalStateException("O servidor MCP '" + s.nome() + "' não tem comando nem url.");
            }
            Object cb = chamar(Class.forName(CLIENTE), "builder");
            chamar(cb, "key", s.nome());
            chamar(cb, "transport", transporte);
            Object cliente = chamar(cb, "build");
            criados.add(cliente);
            if (cliente instanceof AutoCloseable fechavel) {
                clientes.add(fechavel);
            }
        }
        Object pb = chamar(Class.forName(PROVEDOR), "builder");
        chamar(pb, "mcpClients", criados);
        chamar(pb, "failIfOneServerFails", false);
        return (ToolProvider) chamar(pb, "build");
    }

    /** Chama um método público pelo nome (estático se {@code alvo} for uma Class), achando o que aceite o argumento. */
    static Object chamar(Object alvo, String nome, Object... argumentos) throws ReflectiveOperationException {
        boolean estatico = alvo instanceof Class<?>;
        Class<?> tipo = estatico ? (Class<?>) alvo : alvo.getClass();
        for (Method m : tipo.getMethods()) {
            if (m.getName().equals(nome) && m.getParameterCount() == argumentos.length && aceita(m, argumentos)) {
                m.setAccessible(true);
                return m.invoke(estatico ? null : alvo, argumentos);
            }
        }
        throw new NoSuchMethodException(tipo.getName() + "." + nome + " com " + argumentos.length + " argumento(s)");
    }

    private static boolean aceita(Method m, Object[] argumentos) {
        Class<?>[] tipos = m.getParameterTypes();
        for (int i = 0; i < tipos.length; i++) {
            Class<?> t = tipos[i].isPrimitive() ? primitivoParaEmbrulho(tipos[i]) : tipos[i];
            if (argumentos[i] != null && !t.isInstance(argumentos[i])) {
                return false;
            }
        }
        return true;
    }

    private static Class<?> primitivoParaEmbrulho(Class<?> p) {
        return p == boolean.class ? Boolean.class : p == int.class ? Integer.class : p == long.class ? Long.class : p == double.class ? Double.class : p;
    }

    private ToolProvider semFerramentas() {
        return request -> ToolProviderResult.builder().build();
    }
}
