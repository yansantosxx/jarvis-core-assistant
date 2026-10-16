package com.jarvis.application.ui.plasma;

import javafx.animation.AnimationTimer;
import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;

import java.util.function.DoubleSupplier;

/**
 * Componente JavaFX que mostra o {@link PlasmaEngine}. Ele só liga o motor à tela: anima a cada
 * quadro, acompanha o cursor em toda a janela (sem roubar cliques) e consulta o volume da voz.
 * A animação só roda enquanto o componente está em uma janela visível.
 */
public class PlasmaView extends Pane {

    private static final int LADO_INTERNO = 320;

    private final PlasmaEngine motor = new PlasmaEngine(LADO_INTERNO, LADO_INTERNO);
    private final int[] pixels = new int[LADO_INTERNO * LADO_INTERNO];
    private final WritableImage imagem = new WritableImage(LADO_INTERNO, LADO_INTERNO);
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
            motor.renderizar(pixels);
            imagem.getPixelWriter().setPixels(0, 0, LADO_INTERNO, LADO_INTERNO,
                    PixelFormat.getIntArgbPreInstance(), pixels, 0, LADO_INTERNO);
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
        setMinSize(160, 160);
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
        double lado = Math.min(tela.getWidth(), tela.getHeight());
        g.setImageSmoothing(true);
        g.drawImage(imagem, (tela.getWidth() - lado) / 2, (tela.getHeight() - lado) / 2, lado, lado);
    }

    /** Posição do mouse relativa ao centro do plasma, em -1..1 (1 = metade do lado). */
    private Point2D relativoAoPlasma(double cenaX, double cenaY) {
        Point2D local = sceneToLocal(cenaX, cenaY);
        double lado = Math.max(1, Math.min(getWidth(), getHeight()));
        return new Point2D((local.getX() - getWidth() / 2) / (lado / 2), (local.getY() - getHeight() / 2) / (lado / 2));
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
