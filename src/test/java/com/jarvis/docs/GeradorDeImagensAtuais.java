package com.jarvis.docs;

import com.jarvis.application.ui.plasma.PersonagemVivo;
import com.jarvis.application.ui.plasma.PlasmaEngine.Modo;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Gera as imagens do README com o MESMO motor do aplicativo ({@link PersonagemVivo}, o personagem com o
 * companheiro 4D). O personagem é o renderizador real, no mesmo quadro interno de 252 px de altura do aplicativo; a moldura (frase de orientação, balões, barra de prompt, menu) é uma composição em
 * Java2D que imita o layout do FXML. NÃO são capturas de tela do JavaFX.
 *
 * <p>Uso: {@code java -Djava.awt.headless=true -cp target/classes:target/test-classes
 * com.jarvis.docs.GeradorDeImagensAtuais docs/imagens}
 */
public final class GeradorDeImagensAtuais {

    private static final int L = 960;
    private static final int A = 540;
    private static final Color TEXTO = new Color(0xe6, 0xf0, 0xff);

    private GeradorDeImagensAtuais() {
    }

    public static void main(String[] args) throws IOException {
        Path destino = Path.of(args.length > 0 ? args[0] : "docs/imagens");
        Files.createDirectories(destino);

        ImageIO.write(faixaDeModos(), "png", destino.resolve("personagem-estados.png").toFile());
        ImageIO.write(janela(Modo.OCIOSO, 0, "clique na tela para falar", false, false, false), "png", destino.resolve("interface-sem-prompt.png").toFile());
        ImageIO.write(janela(Modo.PENSANDO, true, 0, "pesquisando na web...", false, false), "png", destino.resolve("interface-pesquisando.png").toFile());
        ImageIO.write(janela(Modo.OCIOSO, 0, "", true, false, false), "png", destino.resolve("interface-com-prompt.png").toFile());
        ImageIO.write(janela(Modo.OCIOSO, 0, "clique na tela para falar", false, true, false), "png", destino.resolve("interface-menu.png").toFile());
        System.out.println("imagens geradas em " + destino);
    }

    /** O personagem num estado, depois de alguns segundos de vida (com bits no ar), esticado como na janela. */
    private static BufferedImage plasma(Modo modo, double nivel, int w, int h) {
        return plasma(modo, false, nivel, w, h);
    }

    private static BufferedImage plasma(Modo modo, boolean pesquisando, double nivel, int w, int h) {
        int ai = 252;
        int li = Math.max(64, Math.round(ai * w / (float) h));
        PersonagemVivo p = new PersonagemVivo(li, ai);
        for (int i = 0; i < 120; i++) {
            if (i == 20) {
                p.pulso(0.55, -0.35);
            }
            p.avancar(1 / 30.0);
        }
        p.definirModo(modo);
        p.definirPesquisando(pesquisando);
        for (int i = 0; i < 90; i++) {
            p.definirNivel(nivel > 0 ? nivel * (0.55 + 0.45 * Math.abs(Math.sin(i * 0.5))) : 0);
            p.avancar(1 / 30.0);
        }
        int[] px = new int[li * ai];
        p.renderizar(px);
        BufferedImage pequena = new BufferedImage(li, ai, BufferedImage.TYPE_INT_ARGB);
        pequena.setRGB(0, 0, li, ai, px, 0, li);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(pequena, 0, 0, w, h, null);
        g.dispose();
        return img;
    }

    private static Graphics2D g(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        return g;
    }

    private static void centralizado(Graphics2D g, String texto, int x, int y, int largura) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(texto, x + (largura - fm.stringWidth(texto)) / 2, y);
    }

    private static BufferedImage faixaDeModos() {
        Modo[] modos = {Modo.OCIOSO, Modo.OUVINDO, Modo.PENSANDO, Modo.FALANDO, Modo.PENSANDO};
        String[] nomes = {"Ocioso", "Ouvindo", "Pensando", "Falando", "Pesquisando"};
        String[] dicas = {"carros voadores cruzam o céu", "espectro do microfone e a onda da voz", "o círculo 4D aparece e os neurônios disparam",
                "refletores, ON AIR e espectro da voz", "páginas da web, radar e varredura"};
        double[] niveis = {0, 0.55, 0, 0.6, 0};
        int w = 400;
        int h = 225;
        BufferedImage faixa = new BufferedImage(w * 3, (h + 44) * 2, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = g(faixa);
        g.setColor(new Color(0x02, 0x05, 0x0b));
        g.fillRect(0, 0, faixa.getWidth(), faixa.getHeight());
        for (int i = 0; i < 5; i++) {
            int x = (i % 3) * w + (i >= 3 ? w / 2 : 0);
            int y = (i / 3) * (h + 44);
            g.drawImage(plasma(modos[i], i == 4, niveis[i], w, h), x, y, null);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
            g.setColor(new Color(0x7f, 0xe3, 0xff));
            centralizado(g, nomes[i], x, y + h + 20, w);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            g.setColor(new Color(0xa8, 0xb8, 0xd4));
            centralizado(g, dicas[i], x, y + h + 37, w);
        }
        g.dispose();
        return faixa;
    }

    private static BufferedImage janela(Modo modo, double nivel, String dica, boolean comPrompt, boolean comMenu, boolean x) {
        return janela(modo, false, nivel, dica, comPrompt, comMenu);
    }

    private static BufferedImage janela(Modo modo, boolean pesquisando, double nivel, String dica, boolean comPrompt, boolean comMenu) {
        BufferedImage img = new BufferedImage(L, A, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = g(img);
        g.drawImage(plasma(modo, pesquisando, nivel, L, A), 0, 0, null);
        // botão do menu (três linhas)
        g.setColor(new Color(255, 255, 255, 190));
        for (int i = 0; i < 3; i++) {
            g.fillRoundRect(L - 48, 22 + i * 7, 22, 3, 3, 3);
        }
        if (!dica.isEmpty()) {
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
            g.setColor(new Color(225, 240, 255, 150));
            centralizado(g, dica, 0, A - 24, L);
        }
        if (comPrompt) {
            balao(g, "Quando é o próximo jogo do Santos?", true, 330, 170);
            balao(g, "O próximo jogo do Santos é no domingo, às 16h, pelo Brasileirão.", false, 120, 235);
            balao(g, "Fontes: ge.globo.com, espn.com.br", false, 120, 310);
            g.setColor(new Color(8, 16, 32, 215));
            g.fill(new RoundRectangle2D.Float(48, A - 76, L - 96, 52, 26, 26));
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
            g.setColor(new Color(150, 170, 200));
            g.drawString("Fale com o Jarvis...", 76, A - 45);
            pilula(g, "Falar", L - 270, A - 68, 84, new Color(0x2a, 0x3a, 0x66));
            pilula(g, "Enviar", L - 176, A - 68, 104, new Color(0x2e, 0x86, 0xf0));
        }
        if (comMenu) {
            g.setColor(new Color(6, 12, 26, 232));
            g.fill(new RoundRectangle2D.Float(L - 330, 14, 316, 300, 18, 18));
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
            int y = 44;
            String[][] linhas = {
                    {"CÉREBRO", "Ollama · qwen3:8b  (local, aceso)"},
                    {"", "Claude · Groq  (nuvem, precisam de chave)"},
                    {"OUVIDO", "whisper.cpp  (local, aceso)"},
                    {"VOZ", "Piper  (local, aceso)"},
                    {"ESCUTA AMBIENTE", "desligada"},
                    {"PROMPT E CONVERSA", "desligado"},
            };
            for (String[] l : linhas) {
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
                g.setColor(new Color(0x7f, 0xe3, 0xff));
                g.drawString(l[0], L - 312, y);
                g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
                g.setColor(TEXTO);
                g.drawString(l[1], L - 312, y + (l[0].isEmpty() ? 0 : 18));
                y += l[0].isEmpty() ? 28 : 46;
            }
        }
        g.dispose();
        return img;
    }

    private static void balao(Graphics2D g, String texto, boolean usuario, int x, int y) {
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
        int w = g.getFontMetrics().stringWidth(texto) + 34;
        int xx = usuario ? L - 60 - w : x;
        g.setColor(usuario ? new Color(0x2a, 0x6c, 0xc8, 235) : new Color(8, 16, 32, 225));
        g.fill(new RoundRectangle2D.Float(xx, y, w, 44, 22, 22));
        g.setColor(TEXTO);
        g.drawString(texto, xx + 17, y + 27);
    }

    private static void pilula(Graphics2D g, String texto, int x, int y, int w, Color cor) {
        g.setColor(cor);
        g.fill(new RoundRectangle2D.Float(x, y, w, 36, 18, 18));
        g.setColor(TEXTO);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        centralizado(g, texto, x, y + 23, w);
    }

    @SuppressWarnings("unused")
    private static List<String> naoUsado() {
        return List.of();
    }
}
