package com.jarvis.application.ui.plasma;

import javafx.animation.AnimationTimer;
import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.layout.Pane;

import java.util.function.DoubleSupplier;

/**
 * Componente JavaFX que mostra o {@link PlasmaVivo}. Ele só liga o motor à tela: anima a cada
 * quadro, acompanha o cursor em toda a janela (sem roubar cliques) e consulta o volume da voz.
 * A animação só roda enquanto o componente está em uma janela visível.
 */
public class PlasmaView extends Pane {

    /** Altura do quadro interno; a largura segue a proporção da janela. A imagem é esticada suavemente. */
    private static final int ALTURA_INTERNA = 252;
    private static final int LARGURA_MINIMA = 252;
    private static final int LARGURA_MAXIMA = 640;

    private final PlasmaVivo motor = new PlasmaVivo(448, ALTURA_INTERNA);
    private int[] pixels = new int[448 * ALTURA_INTERNA];
    private WritableImage imagem = new WritableImage(448, ALTURA_INTERNA);
    private final Canvas tela = new Canvas();
    private DoubleSupplier fonteDeNivel = () -> 0;
    private long ultimoQuadro;

    private final AnimationTimer relogio = new AnimationTimer() {
        @Override
        public void handle(long agora) {
            double dt = ultimoQuadro == 0 ? 1.0 / 60 : (agora - ultimoQuadro) / 1_000_000_000.0;
            ultimoQuadro = agora;
            motor.definirNivel(fonteDeNivel.getAsDouble());
            motor.avancar(dt);
            ajustarResolucao();
            motor.renderizar(pixels);
            imagem.getPixelWriter().setPixels(0, 0, motor.largura(), motor.altura(),
                    PixelFormat.getIntArgbPreInstance(), pixels, 0, motor.largura());
            desenhar();
        }
    };

    private final javafx.event.EventHandler<MouseEvent> aoMover = evento -> {
        Point2D relativo = relativoAoPlasma(evento.getSceneX(), evento.getSceneY());
        motor.definirCursor(relativo.getX(), relativo.getY());
    };
    private final javafx.event.EventHandler<MouseEvent> aoSair = evento -> motor.cursorSaiu();
    private final javafx.event.EventHandler<MouseEvent> aoClicar = evento -> {
        Point2D relativo = relativoAoPlasma(evento.getSceneX(), evento.getSceneY());
        motor.pulso(relativo.getX(), relativo.getY());
    };

    private Scene cenaObservada;

    public PlasmaView() {
        getChildren().add(tela);
        setMouseTransparent(true);
        setMinSize(0, 0);
        sceneProperty().addListener((observavel, antiga, nova) -> trocarDeCena(antiga, nova));
    }

    /** Modo visual (cor e ritmo) do plasma. Chame na thread do JavaFX. */
    public void setModo(PlasmaEngine.Modo modo) {
        motor.definirModo(modo);
    }

    /** De onde vem o volume da voz (0 a 1), consultado a cada quadro. */
    public void setFonteDeNivel(DoubleSupplier fonte) {
        this.fonteDeNivel = fonte == null ? () -> 0 : fonte;
    }

    @Override
    protected void layoutChildren() {
        tela.setWidth(getWidth());
        tela.setHeight(getHeight());
        desenhar();
    }

    private void desenhar() {
        GraphicsContext g = tela.getGraphicsContext2D();
        g.clearRect(0, 0, tela.getWidth(), tela.getHeight());
        g.setImageSmoothing(true);
        g.drawImage(imagem, 0, 0, tela.getWidth(), tela.getHeight());
        desenharBuraco(g);
    }

    /** O buraco negro em vetores, por cima da imagem: disco preto de borda limpa, anel fino de luz e um halo suave. */
    private void desenharBuraco(GraphicsContext g) {
        double w = tela.getWidth();
        double h = tela.getHeight();
        float[] b = motor.buracoNaTela();
        double cx = b[0] * w;
        double cy = b[1] * h;
        double r = b[2] * h;
        if (r < 2) {
            return;
        }
        int[] c = motor.corDoBrilho();
        Color brilho = Color.rgb(clamp(c[0]), clamp(c[1]), clamp(c[2]));
        double raioDoHalo = r * 2.6;
        g.setFill(new RadialGradient(0, 0, cx, cy, raioDoHalo, false, CycleMethod.NO_CYCLE,
                new Stop(r / raioDoHalo, brilho.deriveColor(0, 1, 1, 0.26)),
                new Stop(1, brilho.deriveColor(0, 1, 1, 0))));
        g.fillOval(cx - raioDoHalo, cy - raioDoHalo, raioDoHalo * 2, raioDoHalo * 2);
        g.setFill(Color.BLACK);
        g.fillOval(cx - r, cy - r, r * 2, r * 2);
        double anel = r * 1.05;
        g.setStroke(brilho.deriveColor(0, 0.55, 1.0, 0.95));
        g.setLineWidth(Math.max(1.6, r * 0.05));
        g.strokeOval(cx - anel, cy - anel, anel * 2, anel * 2);
        double externo = r * 1.32;
        g.setStroke(brilho.deriveColor(0, 1, 1, 0.30));
        g.setLineWidth(Math.max(1.0, r * 0.02));
        g.strokeOval(cx - externo, cy - externo, externo * 2, externo * 2);
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    /** Acompanha a proporção da janela para o plasma ocupar a tela toda sem deformar. */
    private void ajustarResolucao() {
        if (getWidth() < 2 || getHeight() < 2) {
            return;
        }
        int largura = (int) Math.round(ALTURA_INTERNA * getWidth() / getHeight());
        largura = Math.max(LARGURA_MINIMA, Math.min(LARGURA_MAXIMA, largura));
        if (largura != motor.largura()) {
            motor.redimensionar(largura, ALTURA_INTERNA);
            pixels = new int[largura * ALTURA_INTERNA];
            imagem = new WritableImage(largura, ALTURA_INTERNA);
        }
    }

    /** Posição do mouse na tela, de -1 (esquerda/topo) a 1 (direita/base). */
    private Point2D relativoAoPlasma(double cenaX, double cenaY) {
        Point2D local = sceneToLocal(cenaX, cenaY);
        double largura = Math.max(1, getWidth());
        double altura = Math.max(1, getHeight());
        return new Point2D(local.getX() / largura * 2 - 1, local.getY() / altura * 2 - 1);
    }

    private void trocarDeCena(Scene antiga, Scene nova) {
        if (cenaObservada != null) {
            cenaObservada.removeEventFilter(MouseEvent.MOUSE_MOVED, aoMover);
            cenaObservada.removeEventFilter(MouseEvent.MOUSE_DRAGGED, aoMover);
            cenaObservada.removeEventFilter(MouseEvent.MOUSE_EXITED, aoSair);
            cenaObservada.removeEventFilter(MouseEvent.MOUSE_PRESSED, aoClicar);
            cenaObservada = null;
            relogio.stop();
            ultimoQuadro = 0;
        }
        if (nova != null) {
            nova.addEventFilter(MouseEvent.MOUSE_MOVED, aoMover);
            nova.addEventFilter(MouseEvent.MOUSE_DRAGGED, aoMover);
            nova.addEventFilter(MouseEvent.MOUSE_EXITED, aoSair);
            nova.addEventFilter(MouseEvent.MOUSE_PRESSED, aoClicar);
            cenaObservada = nova;
            relogio.start();
        }
    }
}
