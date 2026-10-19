package com.jarvis.infrastructure.documento;

import com.jarvis.domain.documento.Estilo;
import com.jarvis.domain.documento.Proposta;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Gera o PDF do orçamento ou da proposta e o salva na pasta de saída (Downloads). Nunca sobrescreve um arquivo que já existe. */
public class ServicoDeDocumentos {

    private final Path pasta;
    private final Clock relogio;

    public ServicoDeDocumentos(Path pasta, Clock relogio) {
        this.pasta = pasta.toAbsolutePath().normalize();
        this.relogio = relogio;
    }

    public Path pasta() {
        return pasta;
    }

    /** Um número legível e único por minuto: ORC-20261018-2231. */
    public String proximoNumero(Proposta.Tipo tipo) {
        LocalDateTime agora = LocalDateTime.now(relogio);
        return tipo.prefixo() + "-" + agora.format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"));
    }

    public LocalDate hoje() {
        return LocalDate.now(relogio);
    }

    public Path salvar(Proposta proposta) {
        return salvar(proposta, Estilo.padrao());
    }

    public Path salvar(Proposta proposta, Estilo estilo) {
        byte[] pdf = GeradorDePropostaPdf.gerar(proposta, estilo);
        try {
            Files.createDirectories(pasta);
            String base = proposta.tipo().rotulo() + " - " + nomeSeguro(proposta.cliente().nome()) + " - " + proposta.emissao();
            for (int tentativa = 1; tentativa < 100; tentativa++) {
                Path destino = caminho(base + (tentativa == 1 ? "" : " (" + tentativa + ")") + ".pdf");
                try {
                    Files.write(destino, pdf, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
                    return destino;
                } catch (FileAlreadyExistsException existe) {
                    // tenta o próximo nome
                }
            }
            throw new IllegalStateException("Já existem arquivos demais com esse nome em " + pasta + ".");
        } catch (IOException e) {
            throw new UncheckedIOException("Não consegui salvar o PDF em " + pasta + ": " + e.getMessage(), e);
        }
    }

    /** Se o sistema de arquivos não aceita os acentos do nome (configuração de idioma incomum), cai para o nome sem acentos. */
    private Path caminho(String nome) {
        try {
            return pasta.resolve(nome);
        } catch (InvalidPathException e) {
            return pasta.resolve(Normalizer.normalize(nome, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^\\x20-\\x7E]", "_"));
        }
    }

    /** Nome de arquivo que o Windows aceita: sem caracteres proibidos, sem espaços repetidos, no máximo 60 letras. */
    static String nomeSeguro(String nome) {
        String s = Normalizer.normalize(nome, Normalizer.Form.NFC).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").replaceAll("\\s+", " ").strip();
        s = s.replaceAll("[. ]+$", "");
        if (s.length() > 60) {
            s = s.substring(0, 60).strip();
        }
        return s.isEmpty() ? "cliente" : s;
    }
}
