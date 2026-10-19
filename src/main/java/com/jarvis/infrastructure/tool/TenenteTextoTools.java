package com.jarvis.infrastructure.tool;

import com.jarvis.domain.texto.OperacoesDeTexto;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.util.List;

import static com.jarvis.infrastructure.tool.ToolSupport.executar;

/** Tenente Texto: inverter, soletrar, contar e ordenar com resultado exato (o modelo erra letras; o código não). */
@Component
public class TenenteTextoTools {

    @Tool("Escreve um texto de trás para frente, letra por letra. Use sempre que pedirem para inverter, ler ao contrário ou escrever de trás para frente.")
    public String inverterTexto(@P("O texto exatamente como o usuário disse, sem aspas") String texto) {
        return executar("inverterTexto", () -> OperacoesDeTexto.inverter(texto));
    }

    @Tool("Soletra um texto, separando as letras por hífen (casa vira c-a-s-a).")
    public String soletrarTexto(@P("O texto a soletrar") String texto) {
        return executar("soletrarTexto", () -> OperacoesDeTexto.soletrar(texto));
    }

    @Tool("Conta quantas vezes uma letra aparece num texto, sem diferenciar maiúsculas nem acentos. Use para 'quantos A tem em banana'.")
    public String contarLetra(@P("O texto onde contar") String texto, @P("A letra a contar") String letra) {
        return executar("contarLetra", () -> {
            int total = OperacoesDeTexto.contarLetra(texto, letra);
            return "A letra '" + letra.strip() + "' aparece " + total + (total == 1 ? " vez" : " vezes")
                    + " em \"" + texto + "\" (sem diferenciar maiúsculas nem acentos).";
        });
    }

    @Tool("Conta caracteres, letras, palavras, frases e linhas de um texto.")
    public String estatisticasDoTexto(@P("O texto a medir") String texto) {
        return executar("estatisticasDoTexto", () -> {
            OperacoesDeTexto.Estatisticas e = OperacoesDeTexto.estatisticas(texto);
            return e.caracteres() + " caracteres (" + e.caracteresSemEspacos() + " sem espaços), " + e.letras() + " letras, "
                    + e.palavras() + " palavras, " + e.frases() + " frases e " + e.linhas() + " linha(s).";
        });
    }

    @Tool("Coloca as palavras de um texto em ordem alfabética (separadas por espaço ou vírgula).")
    public String ordenarPalavras(@P("As palavras a ordenar") String texto,
                                  @P("true para ordem de Z a A; false para A a Z") boolean decrescente) {
        return executar("ordenarPalavras", () -> {
            List<String> ordenadas = OperacoesDeTexto.ordenarPalavras(texto, decrescente);
            return String.join(", ", ordenadas);
        });
    }

    @Tool("Diz se um texto é palíndromo (lê igual de trás para frente), ignorando espaços, pontuação e acentos.")
    public String verificarPalindromo(@P("A palavra ou frase") String texto) {
        return executar("verificarPalindromo", () -> OperacoesDeTexto.palindromo(texto)
                ? "Sim, \"" + texto + "\" é um palíndromo."
                : "Não, \"" + texto + "\" não é um palíndromo.");
    }
}
