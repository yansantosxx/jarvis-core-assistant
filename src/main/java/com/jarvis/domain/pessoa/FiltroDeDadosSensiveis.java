package com.jarvis.domain.pessoa;

import com.jarvis.domain.texto.Textos;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Barra anotações sobre TERCEIROS que revelam dados pessoais sensíveis (LGPD, art. 5º, II):
 * saúde, vida sexual, religião, opinião política, filiação sindical, origem racial ou étnica,
 * dados genéticos e biométricos. O Jarvis registra como a pessoa age com você, não esse tipo de
 * informação sobre ela. Vale só para os outros: o que você conta sobre si mesmo é decisão sua.
 */
public final class FiltroDeDadosSensiveis {

    private static final Pattern TERMOS = Pattern.compile("\\b(?:"
            + "doenca|doente|diagnostic\\w*|cancer|depressao|deprimid\\w*|ansiedade|bipolar|esquizofreni\\w*|"
            + "hiv|aids|tratamento medico|psiquiatr\\w*|psicolog\\w*|terapia|remedio|medicacao|gravida|gravidez|"
            + "internad\\w*|cirurgia|"
            + "gay|lesbica|homossexual|bissexual|assexual|transgenero|orientacao sexual|"
            + "religiao|religios\\w*|evangelic\\w*|catolic\\w*|ateu|atea|espirita|candomble|umbanda|"
            + "muculman\\w*|islam\\w*|judeu|judia|judaic\\w*|budista|igreja|missa|culto|"
            + "partido|petista|bolsonarista|vota em|votou|voto|eleitor\\w*|sindicato|sindicalizad\\w*|"
            + "etnia|racial|raca|indigena|"
            + "genetic\\w*|biometri\\w*)\\b");

    private FiltroDeDadosSensiveis() {
    }

    /** O termo sensível encontrado, se houver (já normalizado, sem acento). */
    public static Optional<String> encontrar(String texto) {
        if (texto == null || texto.isBlank()) {
            return Optional.empty();
        }
        Matcher m = TERMOS.matcher(Textos.normalizar(texto));
        return m.find() ? Optional.of(m.group()) : Optional.empty();
    }

    public static boolean contem(String texto) {
        return encontrar(texto).isPresent();
    }
}
