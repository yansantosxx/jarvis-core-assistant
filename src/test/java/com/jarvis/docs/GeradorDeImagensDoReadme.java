package com.jarvis.docs;

import com.jarvis.application.ui.plasma.PlasmaEngine;
import com.jarvis.application.ui.plasma.PlasmaEngine.Modo;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * Gera as imagens do README com o MESMO motor de plasma do aplicativo ({@link PlasmaEngine}).
 *
 * <p>Atenção: as imagens de "janela" são composições desenhadas com Java2D que imitam o layout
 * do FXML; só o plasma é o renderizador real. Não são capturas de tela do JavaFX.
 *
 * <p>Uso (a partir da raiz do projeto, com as classes já compiladas):
 * {@code java -Djava.awt.headless=true -cp target/classes:target/test-classes
 * com.jarvis.docs.GeradorDeImagensDoReadme docs/imagens}
 * Para o GIF, passe também uma pasta de quadros e monte com o ffmpeg (veja docs/imagens/LEIAME.md).
 */
public final class GeradorDeImagensDoReadme {

    private static final int LARGURA = 1120;
    private static final int ALTURA = 820;
    private static final int TOPO = 60;
    private static final int RODAPE = 166;
    private static final int PAINEL_LARGURA = 290;
    private static final int MARGEM = 20;

    private static final Color CIANO = new Color(0x7f, 0xe3, 0xff);
    private static final Color TEXTO = new Color(0xd6, 0xe2, 0xf5);
    private static final Color CINZA = new Color(0x7a, 0x8a, 0xa6);
    private static final Color VERDE = new Color(0x2b, 0xd1, 0x8a);
    private static final Color AMBAR = new Color(0xe0, 0xa0, 0x30);

    private record Lampada(String rotulo, String detalhe, boolean local, boolean disponivel, boolean acesa) {
    }

    private record Peca(String titulo, List<Lampada> lampadas) {
    }

    private record Cena(String arquivo, Modo modo, double nivel, double[] cursor, double[] clique,
                        String status, boolean gravando, boolean ocupado, List<Peca> pecas, List<String> chat) {
    }

    private GeradorDeImagensDoReadme() {
    }

    public static void main(String[] args) throws IOException {
        Path destino = Path.of(args.length > 0 ? args[0] : "docs/imagens");
        Files.createDirectories(destino);

        List<Peca> padrao = pecasPadrao();
        List<Peca> nuvem = pecasNuvem();

        List<Cena> cenas = List.of(
                new Cena("interface-ocioso.png", Modo.OCIOSO, 0, new double[]{0.62, -0.28}, null,
                        "Pronto", false, false, padrao,
                        List.of("[09:30] Sistema: Olá, sou o Jarvis. Digite uma mensagem ou clique em Falar.")),
                new Cena("interface-ouvindo.png", Modo.OUVINDO, 0.62, new double[]{-0.55, 0.35}, null,
                        "Ouvindo... clique em Parar quando terminar", true, false, padrao,
                        List.of("[09:30] Sistema: Olá, sou o Jarvis. Digite uma mensagem ou clique em Falar.")),
                new Cena("interface-pensando.png", Modo.PENSANDO, 0.0, new double[]{0.15, 0.55}, null,
                        "Jarvis está pensando...", false, true, padrao,
                        List.of("[09:30] Sistema: Olá, sou o Jarvis. Digite uma mensagem ou clique em Falar.",
                                "[09:31] Você: quais são minhas demandas de prioridade alta?")),
                new Cena("interface-falando.png", Modo.FALANDO, 0.7, new double[]{0.7, 0.42}, null,
                        "Jarvis está falando...", false, true, padrao,
                        List.of("[09:31] Você: quais são minhas demandas de prioridade alta?",
                                "[09:31] Jarvis: Você tem duas demandas de prioridade alta: a DEM-001, corrigir a falha",
                                "no login do portal, em andamento, e a DEM-004, revisar o contrato do fornecedor.")),
                new Cena("interface-lampadas-nuvem.png", Modo.OCIOSO, 0, new double[]{-0.2, -0.6}, null,
                        "Pronto", false, false, nuvem,
                        List.of("[09:42] Sistema: Cérebro: agora usando Claude.",
                                "[09:42] Sistema: Ouvido: agora usando Groq Whisper.",
                                "[09:43] Sistema: Voz: agora usando ElevenLabs.")));

        for (Cena cena : cenas) {
            BufferedImage imagem = desenharJanela(cena);
            ImageIO.write(imagem, "png", destino.resolve(cena.arquivo()).toFile());
            System.out.println("gerado " + cena.arquivo());
        }
        ImageIO.write(faixaDeModos(), "png", destino.resolve("plasma-modos.png").toFile());
        System.out.println("gerado plasma-modos.png");

        if (args.length > 1) {
            int quadros = gerarQuadrosDoGif(Path.of(args[1]));
            System.out.println("gerados " + quadros + " quadros em " + args[1]);
        }
    }

    // --- Dados fictícios do painel -------------------------------------------------------

    private static List<Peca> pecasPadrao() {
        return List.of(
                new Peca("CÉREBRO  ·  modelo de linguagem", List.of(
                        new Lampada("Ollama", "llama3.1:8b", true, true, true),
                        new Lampada("Claude", "claude-sonnet-5-5", false, false, false),
                        new Lampada("Groq", "llama-3.3-70b-versatile", false, false, false))),
                new Peca("OUVIDO  ·  transcrição de fala", List.of(
                        new Lampada("Whisper local", "whisper.cpp", true, true, true),
                        new Lampada("Groq Whisper", "whisper-large-v3-turbo", false, false, false),
                        new Lampada("OpenAI Whisper", "whisper-1", false, false, false))),
                new Peca("VOZ  ·  síntese de fala", List.of(
                        new Lampada("Piper", "pt_BR-faber-medium.onnx", true, true, true),
                        new Lampada("ElevenLabs", "eleven_multilingual_v2", false, false, false))));
    }

    private static List<Peca> pecasNuvem() {
        return List.of(
                new Peca("CÉREBRO  ·  modelo de linguagem", List.of(
                        new Lampada("Ollama", "llama3.1:8b", true, true, false),
                        new Lampada("Claude", "claude-sonnet-5-5", false, true, true),
                        new Lampada("Groq", "llama-3.3-70b-versatile", false, true, false))),
                new Peca("OUVIDO  ·  transcrição de fala", List.of(
                        new Lampada("Whisper local", "whisper.cpp", true, true, false),
                        new Lampada("Groq Whisper", "whisper-large-v3-turbo", false, true, true),
                        new Lampada("OpenAI Whisper", "whisper-1", false, true, false))),
                new Peca("VOZ  ·  síntese de fala", List.of(
                        new Lampada("Piper", "pt_BR-faber-medium.onnx", true, true, false),
                        new Lampada("ElevenLabs", "eleven_multilingual_v2", false, true, true))));
    }

    // --- Plasma --------------------------------------------------------------------------

    private static PlasmaEngine aquecer(Cena cena) {
        PlasmaEngine motor = new PlasmaEngine(320, 320);
        motor.definirModo(cena.modo());
        if (cena.cursor() != null) {
            motor.definirCursor(cena.cursor()[0], cena.cursor()[1]);
        }
        for (int i = 0; i < 150; i++) {
            double t = i / 30.0;
            motor.definirNivel(cena.nivel() * (0.6 + 0.4 * Math.sin(t * 7)));
            if (i == 20 && cena.clique() != null) {
                motor.pulso(cena.clique()[0], cena.clique()[1]);
            }
            motor.avancar(1.0 / 30);
        }
        motor.definirNivel(cena.nivel());
        motor.avancar(1.0 / 30);
        return motor;
    }

    private static BufferedImage imagemDoPlasma(PlasmaEngine motor) {
        int[] pixels = new int[motor.largura() * motor.altura()];
        motor.renderizar(pixels);
        BufferedImage imagem = new BufferedImage(motor.largura(), motor.altura(), BufferedImage.TYPE_INT_ARGB_PRE);
        imagem.setRGB(0, 0, motor.largura(), motor.altura(), pixels, 0, motor.largura());
        return imagem;
    }

    private static BufferedImage faixaDeModos() {
        Modo[] modos = Modo.values();
        String[] nomes = {"Ocioso", "Ouvindo", "Pensando", "Falando"};
        double[] niveis = {0, 0.6, 0, 0.7};
        int lado = 360;
        BufferedImage faixa = new BufferedImage(lado * 4, lado + 34, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = faixa.createGraphics();
        qualidade(g);
        g.setPaint(new RadialGradientPaint(new Point2D.Float(lado * 2f, lado / 2f), lado * 2.4f,
                new float[]{0f, 1f}, new Color[]{new Color(0x0b, 0x17, 0x30), new Color(0x02, 0x05, 0x0b)}));
        g.fillRect(0, 0, faixa.getWidth(), faixa.getHeight());
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
        for (int i = 0; i < 4; i++) {
            Cena cena = new Cena("", modos[i], niveis[i], new double[]{0.45, -0.25}, null, "", false, false, List.of(), List.of());
            g.drawImage(imagemDoPlasma(aquecer(cena)), i * lado, 0, lado, lado, null);
            g.setColor(CIANO);
            String nome = nomes[i];
            g.drawString(nome, i * lado + (lado - g.getFontMetrics().stringWidth(nome)) / 2, lado + 22);
        }
        g.dispose();
        return faixa;
    }

    /** Quadros de um GIF: cursor girando, cliques e a sequência ocioso, ouvindo, pensando, falando. */
    private static int gerarQuadrosDoGif(Path pasta) throws IOException {
        Files.createDirectories(pasta);
        final int fps = 20;
        final double duracao = 8.0;
        PlasmaEngine motor = new PlasmaEngine(320, 320);
        DoubleUnaryOperator voz = t -> {
            if (t >= 2.0 && t < 4.0) {
                return 0.15 + 0.6 * Math.abs(Math.sin(t * 6.3)) * (0.6 + 0.4 * Math.sin(t * 2.1));
            }
            if (t >= 6.0) {
                return 0.2 + 0.6 * Math.abs(Math.sin(t * 7.7)) * (0.6 + 0.4 * Math.sin(t * 1.7));
            }
            return 0;
        };
        int total = (int) (fps * duracao);
        for (int i = 0; i < total; i++) {
            double t = i / (double) fps;
            Modo modo = t < 2.0 ? Modo.OCIOSO : t < 4.0 ? Modo.OUVINDO : t < 6.0 ? Modo.PENSANDO : Modo.FALANDO;
            String nome = switch (modo) {
                case OCIOSO -> "ocioso: o plasma segue o cursor";
                case OUVINDO -> "ouvindo: pulsa com a sua voz";
                case PENSANDO -> "pensando: gira mais rápido";
                case FALANDO -> "falando: pulsa com a voz do Jarvis";
            };
            motor.definirModo(modo);
            double angulo = t * 1.1;
            motor.definirCursor(0.9 * Math.cos(angulo), 0.75 * Math.sin(angulo * 1.3));
            if (i == (int) (1.0 * fps) || i == (int) (5.0 * fps)) {
                motor.pulso(0.9 * Math.cos(angulo), 0.75 * Math.sin(angulo * 1.3));
            }
            motor.definirNivel(voz.applyAsDouble(t));
            motor.avancar(1.0 / fps);

            BufferedImage quadro = new BufferedImage(360, 394, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = quadro.createGraphics();
            qualidade(g);
            g.setColor(new Color(0x05, 0x0a, 0x14));
            g.fillRect(0, 0, 360, 394);
            g.drawImage(imagemDoPlasma(motor), 0, 0, 360, 360, null);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
            g.setColor(CIANO);
            g.drawString(nome, (360 - g.getFontMetrics().stringWidth(nome)) / 2, 382);
            double cx = 180 + motor_cursorX(angulo) * 180;
            double cy = 180 + motor_cursorY(angulo) * 180;
            desenharCursor(g, cx, cy);
            g.dispose();
            ImageIO.write(quadro, "png", pasta.resolve(String.format("quadro_%03d.png", i)).toFile());
        }
        return total;
    }

    private static double motor_cursorX(double angulo) {
        return 0.9 * Math.cos(angulo);
    }

    private static double motor_cursorY(double angulo) {
        return 0.75 * Math.sin(angulo * 1.3);
    }

    // --- Janela --------------------------------------------------------------------------

    private static BufferedImage desenharJanela(Cena cena) {
        BufferedImage imagem = new BufferedImage(LARGURA, ALTURA, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = imagem.createGraphics();
        qualidade(g);

        // fundo
        g.setPaint(new RadialGradientPaint(new Point2D.Float(LARGURA * 0.5f, ALTURA * 0.45f), LARGURA * 0.8f,
                new float[]{0f, 0.7f, 1f},
                new Color[]{new Color(0x0b, 0x17, 0x30), new Color(0x05, 0x0a, 0x14), new Color(0x02, 0x05, 0x0b)}));
        g.fillRect(0, 0, LARGURA, ALTURA);

        // plasma, centralizado na região livre (entre cabeçalho, painel e rodapé)
        int regiaoL = LARGURA - MARGEM - PAINEL_LARGURA;
        int regiaoA = ALTURA - TOPO - RODAPE;
        int lado = Math.min(regiaoL, regiaoA);
        int px = (regiaoL - lado) / 2;
        int py = TOPO + (regiaoA - lado) / 2;
        g.drawImage(imagemDoPlasma(aquecer(cena)), px, py, lado, lado, null);

        desenharCabecalho(g, cena);
        desenharPainel(g, cena);
        desenharRodape(g, cena);
        if (cena.cursor() != null) {
            double cx = px + lado / 2.0 + cena.cursor()[0] * lado / 2.0;
            double cy = py + lado / 2.0 + cena.cursor()[1] * lado / 2.0;
            desenharCursor(g, cx, cy);
        }
        g.dispose();
        return imagem;
    }

    private static void desenharCabecalho(Graphics2D g, Cena cena) {
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
        g.setColor(new Color(0x4f, 0xd1, 0xff, 70));
        g.drawString("J.A.R.V.I.S.", MARGEM + 1, 38);
        g.setColor(CIANO);
        g.drawString("J.A.R.V.I.S.", MARGEM, 37);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        g.setColor(CINZA);
        g.drawString(cena.status(), MARGEM, 55);

        StringBuilder resumo = new StringBuilder();
        for (Peca peca : cena.pecas()) {
            for (Lampada l : peca.lampadas()) {
                if (l.acesa()) {
                    resumo.append(resumo.length() == 0 ? "" : "  ·  ").append(l.rotulo());
                }
            }
        }
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        g.setColor(new Color(0x5f, 0x72, 0x90));
        g.drawString(resumo.toString(), LARGURA - MARGEM - g.getFontMetrics().stringWidth(resumo.toString()), 37);
    }

    private static void desenharPainel(Graphics2D g, Cena cena) {
        int x = LARGURA - MARGEM - PAINEL_LARGURA;
        int y = TOPO + 6;
        int altura = ALTURA - RODAPE - 10 - y;
        g.setColor(new Color(10, 20, 40, 158));
        g.fill(new RoundRectangle2D.Double(x, y, PAINEL_LARGURA, altura, 24, 24));
        g.setColor(new Color(79, 209, 255, 72));
        g.setStroke(new BasicStroke(1f));
        g.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, PAINEL_LARGURA - 1, altura - 1, 24, 24));

        int cx = x + 14;
        int cy = y + 28;
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        g.setColor(CIANO);
        g.drawString("INTERRUPTORES", cx, cy);
        cy += 16;
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        g.setColor(new Color(0x6c, 0x7f, 0x9e));
        for (String linha : List.of("Uma lâmpada acesa por peça. Barra verde: grátis",
                "e local. Barra âmbar: nuvem, usa sua chave.")) {
            g.drawString(linha, cx, cy);
            cy += 14;
        }
        cy += 12;

        for (Peca peca : cena.pecas()) {
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
            g.setColor(new Color(0xb9, 0xc8, 0xe2));
            g.drawString(peca.titulo(), cx, cy);
            cy += 8;
            for (Lampada l : peca.lampadas()) {
                desenharLampada(g, cx, cy, PAINEL_LARGURA - 28, 31, l);
                cy += 37;
            }
            cy += 14;
        }

        int by = y + altura - 14 - 34;
        g.setColor(new Color(0x1c, 0x2b, 0x46));
        g.draw(new RoundRectangle2D.Double(cx + 0.5, by + 0.5, PAINEL_LARGURA - 29, 33, 16, 16));
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        g.setColor(CINZA);
        String texto = "Verificar de novo";
        g.drawString(texto, cx + (PAINEL_LARGURA - 28 - g.getFontMetrics().stringWidth(texto)) / 2, by + 21);
    }

    private static void desenharLampada(Graphics2D g, int x, int y, int largura, int altura, Lampada l) {
        RoundRectangle2D forma = new RoundRectangle2D.Double(x, y, largura, altura, 16, 16);
        if (l.acesa()) {
            for (int i = 5; i >= 1; i--) {
                g.setColor(new Color(79, 209, 255, 14));
                g.setStroke(new BasicStroke(i * 3f));
                g.draw(forma);
            }
            g.setColor(new Color(20, 80, 122, 140));
        } else {
            g.setColor(new Color(15, 26, 46, 204));
        }
        g.fill(forma);
        g.setStroke(new BasicStroke(1f));
        g.setColor(new Color(0x1c, 0x2b, 0x46));
        g.draw(forma);
        // barra lateral: verde (grátis e local) ou âmbar (nuvem)
        g.setClip(forma);
        g.setColor(l.local() ? VERDE : AMBAR);
        g.fillRect(x, y, 4, altura);
        g.setClip(null);

        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        Color cor = l.acesa() ? Color.WHITE : l.disponivel() ? new Color(0x8e, 0xa1, 0xc2) : new Color(0x4d, 0x5c, 0x76);
        g.setColor(cor);
        String texto = (l.acesa() ? "●  " : "○  ") + l.rotulo() + "  ·  " + l.detalhe();
        g.drawString(texto, x + 14, y + altura / 2 + 4);
        if (!l.disponivel()) {
            g.setColor(new Color(0, 0, 0, 70));
            g.fill(forma);
        }
    }

    private static void desenharRodape(Graphics2D g, Cena cena) {
        int x = MARGEM;
        int largura = LARGURA - 2 * MARGEM;
        int chatY = ALTURA - RODAPE;
        int chatAltura = 104;
        RoundRectangle2D chat = new RoundRectangle2D.Double(x, chatY, largura, chatAltura, 20, 20);
        g.setColor(new Color(8, 16, 32, 184));
        g.fill(chat);
        g.setColor(new Color(79, 209, 255, 56));
        g.draw(chat);

        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        FontMetrics fm = g.getFontMetrics();
        int ty = chatY + 22;
        List<String> linhas = new ArrayList<>(cena.chat());
        for (String linha : linhas) {
            if (linha.contains("Jarvis:")) {
                g.setColor(CIANO);
            } else if (linha.contains("Sistema:")) {
                g.setColor(CINZA);
            } else {
                g.setColor(TEXTO);
            }
            g.drawString(linha, x + 14, ty);
            ty += fm.getHeight() + 2;
        }

        // barra de entrada
        int iy = chatY + chatAltura + 10;
        int botaoL = 78;
        int campoL = largura - 2 * botaoL - 20;
        RoundRectangle2D campo = new RoundRectangle2D.Double(x, iy, campoL, 38, 16, 16);
        g.setColor(new Color(8, 16, 32, 204));
        g.fill(campo);
        g.setColor(new Color(0x1c, 0x2b, 0x46));
        g.draw(campo);
        g.setColor(new Color(0x5b, 0x6b, 0x86));
        g.drawString("Digite sua mensagem e pressione Enter...", x + 12, iy + 24);

        desenharBotao(g, x + campoL + 10, iy, botaoL, "Enviar", new Color(0x14, 0x50, 0x7a), cena.ocupado() || cena.gravando());
        Color corFalar = cena.gravando() ? new Color(0x0f, 0x8f, 0x78) : new Color(0x14, 0x50, 0x7a);
        desenharBotao(g, x + campoL + 20 + botaoL, iy, botaoL, cena.gravando() ? "Parar" : "Falar", corFalar, cena.ocupado());
    }

    private static void desenharBotao(Graphics2D g, int x, int y, int largura, String texto, Color cor, boolean desabilitado) {
        RoundRectangle2D forma = new RoundRectangle2D.Double(x, y, largura, 38, 16, 16);
        Object anterior = g.getComposite();
        if (desabilitado) {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
        }
        g.setColor(cor);
        g.fill(forma);
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        g.drawString(texto, x + (largura - g.getFontMetrics().stringWidth(texto)) / 2, y + 24);
        g.setComposite((java.awt.Composite) anterior);
    }

    private static void desenharCursor(Graphics2D g, double x, double y) {
        Path2D seta = new Path2D.Double();
        seta.moveTo(x, y);
        seta.lineTo(x, y + 17);
        seta.lineTo(x + 4.5, y + 13);
        seta.lineTo(x + 8, y + 20);
        seta.lineTo(x + 10.5, y + 19);
        seta.lineTo(x + 7, y + 12);
        seta.lineTo(x + 12.5, y + 12);
        seta.closePath();
        g.setColor(Color.WHITE);
        g.fill(seta);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(1f));
        g.draw(seta);
        g.setColor(new Color(255, 255, 255, 60));
        g.draw(new Ellipse2D.Double(x - 14, y - 14, 28, 28));
    }

    private static void qualidade(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }
}
