package com.jarvis.infrastructure.mcp;

import com.jarvis.domain.seguranca.PorteiroDeConteudoExterno;
import dev.langchain4j.service.tool.ToolProvider;
import dev.langchain4j.service.tool.ToolProviderResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Põe o {@link PorteiroDeConteudoExterno} na frente de cada ferramenta das pontes MCP (e-mail, calendário...).
 * Uma ferramenta de leitura roda e marca a mensagem como contaminada; uma de ação (enviar, apagar, criar...)
 * numa mensagem contaminada não roda: o modelo recebe o aviso do porteiro como erro da ferramenta e pede a
 * confirmação do usuário.
 *
 * <p>Como a {@link PonteMcp}, conversa com o LangChain4j por reflexão (nomes {@code tools}, {@code builder},
 * {@code add}, {@code build} e métodos {@code execute*} do executor), porque este código não pôde ser compilado
 * contra a biblioteca real no ambiente de desenvolvimento. Se algo não bater, o lado seguro vale: numa mensagem
 * contaminada nenhuma ferramenta externa é entregue ao modelo.
 */
public final class PorteiroMcp {

    private static final Logger log = LoggerFactory.getLogger(PorteiroMcp.class);

    private PorteiroMcp() {
    }

    /** O mesmo provedor, com o porteiro na frente de cada ferramenta. */
    public static ToolProvider embrulhar(ToolProvider original) {
        if (original == null) {
            return null;
        }
        return pedido -> {
            ToolProviderResult resultado = original.provideTools(pedido);
            if (resultado == null) {
                return null;
            }
            try {
                return reembrulhar(resultado);
            } catch (ReflectiveOperationException | RuntimeException e) {
                log.warn("Não consegui pôr o porteiro nas ferramentas MCP ({}); {}", e.getClass().getSimpleName(),
                        PorteiroDeConteudoExterno.contaminada() ? "nesta mensagem elas ficam de fora" : "seguem sem porteiro nesta mensagem");
                return PorteiroDeConteudoExterno.contaminada() ? ToolProviderResult.builder().build() : resultado;
            }
        };
    }

    private static ToolProviderResult reembrulhar(ToolProviderResult resultado) throws ReflectiveOperationException {
        Map<?, ?> ferramentas = (Map<?, ?>) PonteMcp.chamar(resultado, "tools");
        Object construtor = PonteMcp.chamar(ToolProviderResult.class, "builder");
        for (Map.Entry<?, ?> e : ferramentas.entrySet()) {
            Object especificacao = e.getKey();
            Object executor = e.getValue();
            String nome = String.valueOf(PonteMcp.chamar(especificacao, "name"));
            PonteMcp.chamar(construtor, "add", especificacao, vigiado(nome, executor));
        }
        return (ToolProviderResult) PonteMcp.chamar(construtor, "build");
    }

    /** Um executor igual ao original, que passa pelo porteiro antes e depois de cada execução. */
    static Object vigiado(String nome, Object executor) {
        Set<Class<?>> interfaces = new LinkedHashSet<>();
        for (Class<?> c = executor.getClass(); c != null; c = c.getSuperclass()) {
            interfaces.addAll(todas(c));
        }
        InvocationHandler porteiro = (proxy, metodo, argumentos) -> {
            if (metodo.getName().startsWith("execute")) {
                String barrado = PorteiroDeConteudoExterno.contaminada() ? PorteiroDeConteudoExterno.barrarExterna(nome) : null;
                if (barrado != null) {
                    log.warn("Porteiro trancou a ferramenta externa {}: a conversa leu conteúdo de fora", nome);
                    // vira erro da ferramenta: o LangChain4j entrega a mensagem ao modelo, que pede a confirmação
                    throw new IllegalStateException(barrado);
                }
                Object saida = invocar(metodo, executor, argumentos);
                PorteiroDeConteudoExterno.depoisDeExterna(nome);
                return saida;
            }
            return switch (metodo.getName()) {
                case "equals" -> argumentos != null && argumentos.length == 1 && proxy == argumentos[0];
                case "hashCode" -> System.identityHashCode(proxy);
                case "toString" -> "porteiro(" + nome + ")";
                default -> invocar(metodo, executor, argumentos);
            };
        };
        return Proxy.newProxyInstance(executor.getClass().getClassLoader(), interfaces.toArray(new Class<?>[0]), porteiro);
    }

    private static Set<Class<?>> todas(Class<?> c) {
        Set<Class<?>> r = new LinkedHashSet<>();
        for (Class<?> i : c.getInterfaces()) {
            r.add(i);
            r.addAll(todas(i));
        }
        return r;
    }

    private static Object invocar(Method metodo, Object alvo, Object[] argumentos) throws Throwable {
        try {
            metodo.setAccessible(true);
            return metodo.invoke(alvo, argumentos);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }
}
