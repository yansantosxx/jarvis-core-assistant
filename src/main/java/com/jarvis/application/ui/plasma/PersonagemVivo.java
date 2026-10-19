package com.jarvis.application.ui.plasma;

import java.util.Random;
import java.util.stream.IntStream;

/**
 * O rosto do Jarvis: um personagem de fliperama que é uma fatia de um ser de quatro dimensões.
 *
 * <p>Um orbe de vidro escuro com borda de néon, visor no rosto (olhos de LED) e uma grade de LED
 * no lugar da boca, que vira equalizador quando ele fala. Por dentro correm as "latitudes" da
 * hiperesfera, e quando ele corre ou pensa aparecem ecos coloridos, as outras fatias dele. Ele
 * flutua com dois propulsores, às vezes pousa no chão e anda aos pulinhos, deixa rastro de pixels
 * e come "bits" (os que caem onde o usuário clica e os que o companheiro solta).
 *
 * <p>O companheiro é a forma 4D de antes ({@link PlasmaVivo}: massa de energia e tesseract) em
 * miniatura. Ele orbita o personagem, preso por um feixe de energia; quando o Jarvis pensa, o
 * personagem o puxa para dentro do corpo e ele gira lá dentro, visível através do vidro.
 *
 * <p>Cada estado tem um comportamento: ocioso passeia, ouvindo vem para a frente com olhos
 * abertos, pensando mostra olhos de "carregando", falando mexe a boca com o volume da voz.
 *
 * <p>Java puro, sem JavaFX (testável e gera quadros sem janela). Coordenadas em pixels do quadro
 * interno; o clique chega de -1 a 1 em cada eixo. Não é thread-safe: use sempre da mesma thread.
 */
public final class PersonagemVivo {

    /** Como os olhos estão desenhados agora. */
    public enum Expressao { NORMAL, ATENTO, CARREGANDO, FELIZ, FALANDO }

    private static final float DOIS_PI = (float) (Math.PI * 2);

    // Cores por modo (mesma ordem de PlasmaEngine.Modo): néon A (luzes), néon B (sombras quentes), corpo e LED
    private static final float[][][] CORES = {
            {{30, 230, 255}, {255, 40, 190}, {20, 6, 46}, {200, 255, 255}},     // OCIOSO: ciano e magenta
            {{150, 255, 40}, {30, 240, 200}, {6, 30, 26}, {225, 255, 190}},     // OUVINDO: verde ácido
            {{150, 80, 255}, {255, 50, 200}, {26, 6, 52}, {245, 210, 255}},     // PENSANDO: ultravioleta
            {{255, 190, 40}, {255, 50, 110}, {44, 10, 16}, {255, 245, 200}}     // FALANDO: âmbar e vermelho
    };

    private static final int TAMANHO_DO_COMPANHEIRO = 64;
    private static final int MAX_RASTRO = 140;
    private static final float VIDA_DO_RASTRO = 1.15f;
    private static final int MAX_BITS = 28;
    private static final float VIDA_DO_BIT = 16f;
    private static final int MAX_ANEIS = 10;
    private static final int MAX_FAGULHAS = 90;
    private static final int BARRAS_DA_BOCA = 5;
    private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

    private int largura;
    private int altura;
    private final Random acaso;

    // Companheiro: a forma 4D antiga, pequena
    private final PlasmaVivo companheiro = new PlasmaVivo(TAMANHO_DO_COMPANHEIRO, TAMANHO_DO_COMPANHEIRO);
    private final int[] pixelsDoCompanheiro = new int[TAMANHO_DO_COMPANHEIRO * TAMANHO_DO_COMPANHEIRO];
    private float compX;
    private float compY;
    private float compAngulo;
    private float compEscala = 1f;
    private float compDentro;          // 0 = orbitando, 1 = dentro do corpo
    private float proximoBitDoCompanheiro = 4f;

    // Cenário (refeito quando o tamanho muda)
    private int[] predios = new int[0];
    private float[] estrelaX = new float[0];
    private float[] estrelaY = new float[0];
    private float[] estrelaFase = new float[0];
    private float[] chuvaX = new float[0];
    private float[] chuvaVelocidade = new float[0];
    private float[] chuvaFase = new float[0];
    private float rolagemDoChao;

    // Estado geral
    private PlasmaEngine.Modo modo = PlasmaEngine.Modo.OCIOSO;
    private float tempo;
    private float nivelAlvo;
    private float nivel;
    private final float[][] cor = new float[4][3];

    // Corpo
    private float x;
    private float y;
    private float vx;
    private float vy;
    private float alvoX;
    private float alvoY;
    private float escala = 1f;
    private float proximaDecisao = 1.5f;
    private boolean andando;
    private float faseDoPulo;
    private float esticar;            // > 0 achatado, < 0 esticado
    private float esticarVelocidade;
    private float olharX;
    private float olharY;
    private float piscar;             // 1 = olho fechado
    private float proximaPiscada = 2.5f;
    private float felizAte = -1f;
    private float comendoAte = -1f;
    private float flash;
    private float cliqueX;
    private float cliqueY;
    private float cliqueEm = -100f;
    private int bitsComidos;

    // Rastro (pixels e pegadas)
    private final float[] rX = new float[MAX_RASTRO];
    private final float[] rY = new float[MAX_RASTRO];
    private final float[] rIdade = new float[MAX_RASTRO];
    private final boolean[] rPegada = new boolean[MAX_RASTRO];
    private int rastros;
    private float acumuladorDeRastro;

    // Bits
    private final float[] bX = new float[MAX_BITS];
    private final float[] bY = new float[MAX_BITS];
    private final float[] bVx = new float[MAX_BITS];
    private final float[] bVy = new float[MAX_BITS];
    private final float[] bIdade = new float[MAX_BITS];
    private final boolean[] bSugado = new boolean[MAX_BITS];
    private int bits;

    // Anéis (voz e marca do clique)
    private final float[] aX = new float[MAX_ANEIS];
    private final float[] aY = new float[MAX_ANEIS];
    private final float[] aIdade = new float[MAX_ANEIS];
    private final boolean[] aDoClique = new boolean[MAX_ANEIS];
    private int aneis;
    private float desdeUltimoAnel = 10f;

    // Fagulhas dos propulsores
    private final float[] fX = new float[MAX_FAGULHAS];
    private final float[] fY = new float[MAX_FAGULHAS];
    private final float[] fVy = new float[MAX_FAGULHAS];
    private final float[] fIdade = new float[MAX_FAGULHAS];
    private int fagulhas;

    // Falha digital
    private float glitch;
    private float proximoGlitch = 7f;
    private final float[] glitchY0 = new float[3];
    private final float[] glitchY1 = new float[3];
    private final float[] glitchDx = new float[3];

    public PersonagemVivo(int largura, int altura) {
        this(largura, altura, 11L);
    }

    PersonagemVivo(int largura, int altura, long semente) {
        this.acaso = new Random(semente);
        redimensionar(largura, altura);
        x = largura * 0.5f;
        y = altura * 0.42f;
        alvoX = x;
        alvoY = y;
        compX = x + raio() * 2.2f;
        compY = y - raio() * 0.4f;
        for (int i = 0; i < 4; i++) {
            System.arraycopy(CORES[0][i], 0, cor[i], 0, 3);
        }
    }

    /** Muda a resolução interna do quadro; o personagem continua onde estava, na mesma proporção. */
    public void redimensionar(int novaLargura, int novaAltura) {
        if (novaLargura < 64 || novaAltura < 64) {
            throw new IllegalArgumentException("O personagem precisa de pelo menos 64x64 pixels.");
        }
        if (largura > 0) {
            float kx = novaLargura / (float) largura;
            float ky = novaAltura / (float) altura;
            x *= kx;
            y *= ky;
            alvoX *= kx;
            alvoY *= ky;
            compX *= kx;
            compY *= ky;
            for (int i = 0; i < rastros; i++) {
                rX[i] *= kx;
                rY[i] *= ky;
            }
            for (int i = 0; i < bits; i++) {
                bX[i] *= kx;
                bY[i] *= ky;
            }
            aneis = 0;
            fagulhas = 0;
        }
        largura = novaLargura;
        altura = novaAltura;
        montarCenario();
    }

    public int largura() {
        return largura;
    }

    public int altura() {
        return altura;
    }

    public void definirModo(PlasmaEngine.Modo novo) {
        if (novo != modo && novo == PlasmaEngine.Modo.OCIOSO) {
            proximaDecisao = 0.8f;
        }
        modo = novo;
    }

    /** Volume da voz (microfone ou fala do Jarvis), de 0 a 1. */
    public void definirNivel(double nivelDeVoz) {
        nivelAlvo = (float) Math.max(0, Math.min(1, nivelDeVoz));
    }

    /**
     * Clique na tela (-1 a 1 em cada eixo). Em cima do personagem: ele reage feliz e solta bits.
     * Longe dele: caem bits no ponto, ele olha para lá e, se estiver ocioso, corre para comê-los.
     */
    public void pulso(double nx, double ny) {
        float px = (float) ((nx + 1) * 0.5 * largura);
        float py = (float) ((ny + 1) * 0.5 * altura);
        float dx = px - x;
        float dy = py - y;
        if (dx * dx + dy * dy < sq(raio() * escala * 1.35f)) {
            felizAte = tempo + 1.2f;
            esticarVelocidade += 5.5f;
            iniciarGlitch();
            for (int i = 0; i < 4; i++) {
                float ang = DOIS_PI * (i + acaso.nextFloat() * 0.5f) / 4f;
                novoBit(x + (float) Math.cos(ang) * raio() * 1.6f, y + (float) Math.sin(ang) * raio() * 1.6f,
                        (float) Math.cos(ang) * 90f, (float) Math.sin(ang) * 90f);
            }
            return;
        }
        cliqueX = px;
        cliqueY = py;
        cliqueEm = tempo;
        novoAnel(px, py, true);
        int quantos = 5 + acaso.nextInt(3);
        for (int i = 0; i < quantos; i++) {
            float ang = DOIS_PI * i / quantos + acaso.nextFloat() * 0.4f;
            float forca = 40f + acaso.nextFloat() * 50f;
            novoBit(px, py, (float) Math.cos(ang) * forca, (float) Math.sin(ang) * forca);
        }
        if (modo == PlasmaEngine.Modo.OCIOSO) {
            proximaDecisao = 0f;
        }
    }

    // --- Leitura do estado (para os testes e para quem quiser reagir) ---------------------------------------

    public float x() {
        return x;
    }

    public float y() {
        return y;
    }

    public int bitsComidos() {
        return bitsComidos;
    }

    public int bitsNoAr() {
        return bits;
    }

    public int rastroAtivo() {
        return rastros;
    }

    public boolean andando() {
        return andando;
    }

    /** Distância do companheiro até o centro do personagem, em raios do personagem. */
    public float distanciaDoCompanheiro() {
        return (float) Math.hypot(compX - x, compY - y) / raio();
    }

    public Expressao expressao() {
        if (tempo < felizAte) {
            return Expressao.FELIZ;
        }
        return switch (modo) {
            case OUVINDO -> Expressao.ATENTO;
            case PENSANDO -> Expressao.CARREGANDO;
            case FALANDO -> Expressao.FALANDO;
            default -> Expressao.NORMAL;
        };
    }

    /** Altura de cada barra da boca de LED, em pixels (a boca "abre" com a voz). */
    public int[] boca() {
        int[] alturas = new int[BARRAS_DA_BOCA];
        float maximo = Math.max(3f, raio() * escala * 0.42f);
        for (int i = 0; i < BARRAS_DA_BOCA; i++) {
            float h;
            if (tempo < comendoAte) {
                h = (i == 0 || i == BARRAS_DA_BOCA - 1) ? maximo * 0.45f : maximo * 0.8f;
            } else if (modo == PlasmaEngine.Modo.FALANDO) {
                float onda = 0.55f + 0.45f * (float) (Math.sin(tempo * 15f + i * 1.9f) * Math.sin(tempo * 8.7f + i * 0.8f));
                float centro = 1f - Math.abs(i - (BARRAS_DA_BOCA - 1) / 2f) / BARRAS_DA_BOCA;
                h = 1f + nivel * maximo * onda * (0.55f + 0.6f * centro);
            } else if (modo == PlasmaEngine.Modo.OUVINDO) {
                h = 1f + nivel * maximo * 0.7f * Math.abs((float) Math.sin(tempo * 9f + i * 1.1f));
            } else {
                h = 1f;
            }
            alturas[i] = Math.max(1, Math.round(h));
        }
        return alturas;
    }

    // --- Simulação --------------------------------------------------------------------------------------

    private float raio() {
        return altura * 0.095f;
    }

    private float horizonte() {
        return altura * 0.64f;
    }

    private float chao() {
        return altura * 0.90f;
    }

    public void avancar(double dtSegundos) {
        float dt = (float) Math.max(0, Math.min(0.1, dtSegundos));
        if (dt == 0f) {
            return;
        }
        tempo += dt;
        desdeUltimoAnel += dt;
        float antes = nivel;
        nivel += (nivelAlvo - nivel) * Math.min(1f, dt * (nivelAlvo > nivel ? 9f : 4f));
        int m = modo.ordinal();
        float passo = Math.min(1f, dt * 3.5f);
        for (int i = 0; i < 4; i++) {
            for (int c = 0; c < 3; c++) {
                cor[i][c] += (CORES[m][i][c] - cor[i][c]) * passo;
            }
        }

        decidirDestino(dt);
        mover(dt);
        olharEPiscar(dt);
        moverCompanheiro(dt);
        moverBits(dt);
        atualizarRastro(dt);
        atualizarFagulhas(dt);
        atualizarAneis(dt);

        // a voz solta anéis pela boca
        if (modo == PlasmaEngine.Modo.FALANDO && nivel > 0.25f && (nivelAlvo - antes > 0.18f || desdeUltimoAnel > 0.45f)) {
            novoAnel(x, y + raio() * escala * 0.42f, false);
            esticarVelocidade += 1.5f * nivel;
        }

        // mola do achatamento (pulos, sustos, mordidas)
        esticarVelocidade += (-esticar * 140f - esticarVelocidade * 9f) * dt;
        esticar += esticarVelocidade * dt;
        esticar = Math.max(-0.35f, Math.min(0.35f, esticar));
        flash = Math.max(0f, flash - dt * 3f);

        rolagemDoChao += dt * (modo == PlasmaEngine.Modo.PENSANDO ? 0.9f : 0.22f + 0.6f * nivel);
        glitch = Math.max(0f, glitch - dt);
        proximoGlitch -= dt;
        if (proximoGlitch <= 0f) {
            iniciarGlitch();
            proximoGlitch = 6f + acaso.nextFloat() * 8f;
        }
    }

    private void decidirDestino(float dt) {
        float r = raio();
        float escalaAlvo = 1f;
        switch (modo) {
            case OUVINDO -> {
                alvoX = largura * 0.5f;
                alvoY = altura * 0.44f;
                escalaAlvo = 1.25f;
                andando = false;
            }
            case FALANDO -> {
                alvoX = largura * 0.5f + (float) Math.sin(tempo * 0.6f) * r * 0.6f;
                alvoY = altura * 0.45f;
                escalaAlvo = 1.15f;
                andando = false;
            }
            case PENSANDO -> {
                alvoX += (largura * 0.5f - alvoX) * Math.min(1f, dt * 0.5f);
                alvoY += (altura * 0.42f - alvoY) * Math.min(1f, dt * 0.5f);
                andando = false;
            }
            default -> {
                proximaDecisao -= dt;
                int alvoBit = bitMaisPerto();
                boolean cliqueRecente = tempo - cliqueEm < 2.5f;
                if (alvoBit >= 0 && (cliqueRecente || proximaDecisao <= 0f || andando)) {
                    alvoX = bX[alvoBit];
                    alvoY = andando ? alvoY : bY[alvoBit];
                    if (andando && Math.abs(bY[alvoBit] - (chao() - r)) > r * 2.5f) {
                        andando = false;          // o bit está no alto: decola
                    }
                } else if (proximaDecisao <= 0f) {
                    andando = acaso.nextFloat() < 0.32f;
                    alvoX = largura * (0.14f + 0.72f * acaso.nextFloat());
                    alvoY = andando ? chao() - r : altura * (0.18f + 0.40f * acaso.nextFloat());
                    proximaDecisao = 3f + acaso.nextFloat() * 4f;
                }
                if (andando) {
                    alvoY = chao() - r;
                }
            }
        }
        alvoX = Math.max(r * 1.8f, Math.min(largura - r * 1.8f, alvoX));
        alvoY = Math.max(altura * 0.16f, Math.min(chao() - r, alvoY));
        escala += (escalaAlvo - escala) * Math.min(1f, dt * 3f);
    }

    private void mover(float dt) {
        boolean correndo = modo == PlasmaEngine.Modo.OCIOSO && tempo - cliqueEm < 2.5f;
        float k = correndo ? 26f : (modo == PlasmaEngine.Modo.OCIOSO ? 7f : 10f);
        float amortecer = 2f * (float) Math.sqrt(k) * 0.85f;
        float ax = (alvoX - x) * k - vx * amortecer;
        float ay = (alvoY - y) * k - vy * amortecer;
        vx += ax * dt;
        vy += ay * dt;
        float maximo = altura * (correndo ? 2.6f : 1.1f);
        float v = (float) Math.hypot(vx, vy);
        if (v > maximo) {
            vx *= maximo / v;
            vy *= maximo / v;
        }
        if (andando) {
            // no chão anda aos pulinhos: cada pouso achata o corpo e deixa uma pegada
            float horizontal = Math.abs(vx);
            if (horizontal > 8f || Math.abs(alvoX - x) > 2f) {
                float antes = faseDoPulo;
                faseDoPulo += dt * 7.5f;
                if ((int) (antes / Math.PI) != (int) (faseDoPulo / Math.PI)) {
                    esticarVelocidade += 3.2f;
                    novoRastro(x - raio() * 0.35f, chao() + 1f, true);
                    novoRastro(x + raio() * 0.35f, chao() + 1f, true);
                }
            } else {
                faseDoPulo = 0f;
            }
            vy = 0f;
            y += (chao() - raio() * escala - y) * Math.min(1f, dt * 10f);
        }
        x += vx * dt;
        y += vy * dt;
        x = Math.max(raio(), Math.min(largura - raio(), x));
        y = Math.max(raio(), Math.min(chao() - raio() * 0.9f, y));
    }

    private void olharEPiscar(float dt) {
        float lx;
        float ly;
        if (tempo - cliqueEm < 1.6f) {
            lx = (cliqueX - x) / (raio() * 4f);
            ly = (cliqueY - y) / (raio() * 4f);
        } else if (modo == PlasmaEngine.Modo.OCIOSO) {
            lx = vx / (altura * 0.6f);
            ly = vy / (altura * 0.6f) + 0.1f * (float) Math.sin(tempo * 0.7f);
        } else if (modo == PlasmaEngine.Modo.PENSANDO) {
            lx = 0.5f;
            ly = -0.6f;
        } else {
            lx = 0.15f * (float) Math.sin(tempo * 0.5f);
            ly = 0.1f;
        }
        float tamanho = (float) Math.hypot(lx, ly);
        if (tamanho > 1f) {
            lx /= tamanho;
            ly /= tamanho;
        }
        float segue = Math.min(1f, dt * 8f);
        olharX += (lx - olharX) * segue;
        olharY += (ly - olharY) * segue;

        proximaPiscada -= dt;
        if (proximaPiscada <= 0f) {
            piscar = 1f;
            proximaPiscada = 2f + acaso.nextFloat() * 4.5f;
        }
        piscar = Math.max(0f, piscar - dt * 8f);
    }

    private void moverCompanheiro(float dt) {
        float r = raio() * escala;
        float tx;
        float ty;
        float dentroAlvo = 0f;
        float escalaAlvo = 1f;
        switch (modo) {
            case PENSANDO -> {
                tx = x;
                ty = y;
                dentroAlvo = 1f;
                escalaAlvo = 0.85f;
            }
            case FALANDO -> {
                tx = x + (float) Math.sin(tempo * 1.3f) * r * 0.5f;
                ty = y - r * 2.35f + (float) Math.sin(tempo * 2.1f) * r * 0.12f;
            }
            case OUVINDO -> {
                tx = x + r * 2.4f;
                ty = y - r * 0.7f + (float) Math.sin(tempo * 1.7f) * r * 0.15f;
            }
            default -> {
                compAngulo += dt * 0.95f;
                tx = x + (float) Math.cos(compAngulo) * r * 2.6f;
                ty = y - r * 0.35f + (float) Math.sin(compAngulo) * r * 0.75f;
            }
        }
        float segue = Math.min(1f, dt * (dentroAlvo > 0f ? 3.5f : 5f));
        compX += (tx - compX) * segue;
        compY += (ty - compY) * segue;
        compDentro += (dentroAlvo - compDentro) * Math.min(1f, dt * 2.5f);
        compEscala += (escalaAlvo - compEscala) * Math.min(1f, dt * 3f);

        companheiro.definirModo(modo);
        companheiro.definirNivel(nivel);
        companheiro.avancar(dt);

        // ocioso, o companheiro solta bits para o personagem caçar
        if (modo == PlasmaEngine.Modo.OCIOSO) {
            proximoBitDoCompanheiro -= dt;
            if (proximoBitDoCompanheiro <= 0f) {
                float ang = acaso.nextFloat() * DOIS_PI;
                novoBit(compX, compY, (float) Math.cos(ang) * 70f, (float) Math.sin(ang) * 50f - 20f);
                proximoBitDoCompanheiro = 5f + acaso.nextFloat() * 5f;
            }
        }
    }

    private void moverBits(float dt) {
        float r = raio() * escala;
        int vivos = 0;
        for (int i = 0; i < bits; i++) {
            bIdade[i] += dt;
            float dx = x - bX[i];
            float dy = y - bY[i];
            float d = (float) Math.sqrt(dx * dx + dy * dy) + 1e-3f;
            if (!bSugado[i] && d < r * 1.7f) {
                bSugado[i] = true;
            }
            if (bSugado[i]) {
                // espiral para dentro da boca
                float puxa = 520f;
                bVx[i] += (dx / d * puxa - dy / d * 160f) * dt;
                bVy[i] += (dy / d * puxa + dx / d * 160f) * dt;
                bVx[i] *= 1f - Math.min(1f, dt * 3f);
                bVy[i] *= 1f - Math.min(1f, dt * 3f);
                if (d < r * 0.35f) {
                    bitsComidos++;
                    comendoAte = tempo + 0.28f;
                    flash = 1f;
                    esticarVelocidade -= 3.5f;
                    continue;
                }
            } else {
                bVx[i] *= 1f - Math.min(1f, dt * 1.6f);
                bVy[i] *= 1f - Math.min(1f, dt * 1.6f);
                bVy[i] += (float) Math.sin(tempo * 2f + i) * 6f * dt;
            }
            bX[i] += bVx[i] * dt;
            bY[i] += bVy[i] * dt;
            bX[i] = Math.max(4f, Math.min(largura - 4f, bX[i]));
            bY[i] = Math.max(altura * 0.1f, Math.min(chao() - 2f, bY[i]));
            if (bIdade[i] > VIDA_DO_BIT) {
                continue;
            }
            copiarBit(i, vivos++);
        }
        bits = vivos;
    }

    private void copiarBit(int de, int para) {
        bX[para] = bX[de];
        bY[para] = bY[de];
        bVx[para] = bVx[de];
        bVy[para] = bVy[de];
        bIdade[para] = bIdade[de];
        bSugado[para] = bSugado[de];
    }

    private int bitMaisPerto() {
        int melhor = -1;
        float menor = Float.MAX_VALUE;
        for (int i = 0; i < bits; i++) {
            float d = sq(bX[i] - x) + sq(bY[i] - y);
            if (d < menor) {
                menor = d;
                melhor = i;
            }
        }
        return melhor;
    }

    private void novoBit(float px, float py, float vbx, float vby) {
        if (bits == MAX_BITS) {
            for (int i = 1; i < MAX_BITS; i++) {
                copiarBit(i, i - 1);
            }
            bits--;
        }
        bX[bits] = px;
        bY[bits] = py;
        bVx[bits] = vbx;
        bVy[bits] = vby;
        bIdade[bits] = 0f;
        bSugado[bits] = false;
        bits++;
    }

    private void atualizarRastro(float dt) {
        int vivos = 0;
        for (int i = 0; i < rastros; i++) {
            rIdade[i] += dt;
            float vida = rPegada[i] ? VIDA_DO_RASTRO * 2.2f : VIDA_DO_RASTRO;
            if (rIdade[i] < vida) {
                rX[vivos] = rX[i];
                rY[vivos] = rY[i];
                rIdade[vivos] = rIdade[i];
                rPegada[vivos] = rPegada[i];
                vivos++;
            }
        }
        rastros = vivos;
        float velocidade = (float) Math.hypot(vx, vy);
        acumuladorDeRastro += dt;
        if (!andando && velocidade > 12f && acumuladorDeRastro > 1f / 70f) {
            acumuladorDeRastro = 0f;
            float r = raio() * escala;
            // o rastro sai de trás do corpo, em dois fios (um de cada propulsor)
            float tras = -0.55f;
            float bx = x + vx / velocidade * r * tras;
            float by = y + vy / velocidade * r * tras + r * 0.35f;
            novoRastro(bx - r * 0.38f, by, false);
            novoRastro(bx + r * 0.38f, by, false);
        }
        if (!andando) {
            for (int lado = -1; lado <= 1; lado += 2) {
                if (acaso.nextFloat() < dt * 38f) {
                    novaFagulha(x + lado * raio() * escala * 0.42f + (acaso.nextFloat() - 0.5f) * 2f,
                            y + raio() * escala * 1.05f);
                }
            }
        }
    }

    private void novoRastro(float px, float py, boolean pegada) {
        if (rastros == MAX_RASTRO) {
            System.arraycopy(rX, 1, rX, 0, MAX_RASTRO - 1);
            System.arraycopy(rY, 1, rY, 0, MAX_RASTRO - 1);
            System.arraycopy(rIdade, 1, rIdade, 0, MAX_RASTRO - 1);
            System.arraycopy(rPegada, 1, rPegada, 0, MAX_RASTRO - 1);
            rastros--;
        }
        rX[rastros] = px;
        rY[rastros] = py;
        rIdade[rastros] = 0f;
        rPegada[rastros] = pegada;
        rastros++;
    }

    private void novaFagulha(float px, float py) {
        if (fagulhas == MAX_FAGULHAS) {
            return;
        }
        fX[fagulhas] = px;
        fY[fagulhas] = py;
        fVy[fagulhas] = 25f + acaso.nextFloat() * 35f;
        fIdade[fagulhas] = 0f;
        fagulhas++;
    }

    private void atualizarFagulhas(float dt) {
        int vivas = 0;
        for (int i = 0; i < fagulhas; i++) {
            fIdade[i] += dt;
            if (fIdade[i] < 0.42f) {
                fX[vivas] = fX[i] + (acaso.nextFloat() - 0.5f) * 10f * dt;
                fY[vivas] = fY[i] + fVy[i] * dt;
                fVy[vivas] = fVy[i];
                fIdade[vivas] = fIdade[i];
                vivas++;
            }
        }
        fagulhas = vivas;
    }

    private void novoAnel(float px, float py, boolean doClique) {
        if (aneis == MAX_ANEIS) {
            System.arraycopy(aX, 1, aX, 0, MAX_ANEIS - 1);
            System.arraycopy(aY, 1, aY, 0, MAX_ANEIS - 1);
            System.arraycopy(aIdade, 1, aIdade, 0, MAX_ANEIS - 1);
            System.arraycopy(aDoClique, 1, aDoClique, 0, MAX_ANEIS - 1);
            aneis--;
        }
        aX[aneis] = px;
        aY[aneis] = py;
        aIdade[aneis] = 0f;
        aDoClique[aneis] = doClique;
        aneis++;
        if (!doClique) {
            desdeUltimoAnel = 0f;
        }
    }

    private void atualizarAneis(float dt) {
        int vivos = 0;
        for (int i = 0; i < aneis; i++) {
            aIdade[i] += dt;
            if (aIdade[i] < 0.9f) {
                aX[vivos] = aX[i];
                aY[vivos] = aY[i];
                aIdade[vivos] = aIdade[i];
                aDoClique[vivos] = aDoClique[i];
                vivos++;
            }
        }
        aneis = vivos;
    }

    private void iniciarGlitch() {
        glitch = 0.16f;
        for (int k = 0; k < glitchY0.length; k++) {
            glitchY0[k] = acaso.nextFloat();
            glitchY1[k] = glitchY0[k] + 0.02f + 0.06f * acaso.nextFloat();
            glitchDx[k] = (acaso.nextFloat() - 0.5f) * 0.06f;
        }
    }

    // --- Cenário ----------------------------------------------------------------------------------------

    private void montarCenario() {
        Random r = new Random(largura * 31L + altura);
        int blocos = largura / 5 + 1;
        predios = new int[blocos];
        int alto = 0;
        for (int i = 0; i < blocos; i++) {
            if (i % (2 + r.nextInt(3)) == 0) {
                alto = (int) (altura * (0.03f + 0.11f * r.nextFloat() * r.nextFloat() + (r.nextFloat() < 0.08f ? 0.08f : 0f)));
            }
            predios[i] = alto;
        }
        int nEstrelas = largura * altura / 1400;
        estrelaX = new float[nEstrelas];
        estrelaY = new float[nEstrelas];
        estrelaFase = new float[nEstrelas];
        for (int i = 0; i < nEstrelas; i++) {
            estrelaX[i] = r.nextFloat() * largura;
            estrelaY[i] = r.nextFloat() * horizonte() * 0.8f;
            estrelaFase[i] = r.nextFloat() * DOIS_PI;
        }
        int nChuva = Math.max(6, largura / 26);
        chuvaX = new float[nChuva];
        chuvaVelocidade = new float[nChuva];
        chuvaFase = new float[nChuva];
        for (int i = 0; i < nChuva; i++) {
            chuvaX[i] = (int) (r.nextFloat() * largura);
            chuvaVelocidade[i] = altura * (0.12f + 0.25f * r.nextFloat());
            chuvaFase[i] = r.nextFloat() * altura;
        }
    }

    // --- Desenho ----------------------------------------------------------------------------------------

    /** Desenha o quadro. {@code pixels} deve ter {@code largura * altura} posições; todos saem opacos. */
    public void renderizar(int[] pixels) {
        final int w = largura;
        final int h = altura;
        if (pixels.length < w * h) {
            throw new IllegalArgumentException("Vetor de pixels pequeno demais.");
        }
        float r = raio() * escala;
        float pulo = andando ? Math.abs((float) Math.sin(faseDoPulo)) * raio() * 0.55f : 0f;
        float flutua = andando ? 0f : (float) Math.sin(tempo * 2.1f) * raio() * 0.10f;
        float cx = x;
        float cy = y + flutua - pulo;
        float estica = esticar - Math.max(-0.08f, Math.min(0.08f, vy / (altura * 5f)));
        float a = r * (1f + estica);
        float b = r * (1f - estica);
        float inclinar = Math.max(-0.35f, Math.min(0.35f, vx / (altura * 2.2f)));
        boolean compAtras = compDentro < 0.5f && Math.sin(compAngulo) < 0 && modo == PlasmaEngine.Modo.OCIOSO;

        desenharFundo(pixels, w, h, cx, cy - pulo, r);
        desenharRastro(pixels, w, h);
        desenharSombra(pixels, w, h, cx, cy + b, a);
        desenharBits(pixels, w, h);
        if (compAtras) {
            desenharCompanheiro(pixels, w, h, 0.55f);
        }
        desenharEcos(pixels, w, h, a, b, inclinar);
        if (compDentro < 0.6f) {
            desenharFeixe(pixels, w, h, cx, cy, r);
        }
        desenharFagulhas(pixels, w, h);
        desenharCorpo(pixels, w, h, cx, cy, a, b, inclinar, false, null, 1f);
        if (compDentro > 0.05f) {
            desenharCompanheiroDentro(pixels, w, h, cx, cy, a, b);
        }
        desenharRosto(pixels, w, h, cx, cy, a, b, inclinar);
        if (!compAtras && compDentro < 0.5f) {
            desenharCompanheiro(pixels, w, h, 1f);
        }
        desenharAneis(pixels, w, h);
        posProcessar(pixels, w, h);
    }

    private void desenharFundo(int[] px, int w, int h, float cx, float cy, float r) {
        final float hor = horizonte();
        final float[] na = cor[0];
        final float[] nb = cor[1];
        final float rolagem = rolagemDoChao;
        final float t = tempo;
        final float luzX = cx;
        final float luzY = chao();
        final float luzForca = 0.35f + 0.25f * nivel + 0.4f * flash;
        final int[] alturas = predios;
        IntStream.range(0, h).parallel().forEach(py -> {
            int linha = py * w;
            float yc = py + 0.5f;
            for (int pxi = 0; pxi < w; pxi++) {
                float rr;
                float gg;
                float bb;
                if (yc < hor) {
                    float k = yc / hor;
                    rr = 3f + 14f * k * k;
                    gg = 1f + 2f * k;
                    bb = 10f + 26f * k * k;
                    float brilhoHorizonte = (float) Math.exp(-(hor - yc) / (h * 0.05f)) * 0.30f;
                    rr += nb[0] * brilhoHorizonte;
                    gg += nb[1] * brilhoHorizonte;
                    bb += nb[2] * brilhoHorizonte;
                    int bloco = pxi / 5;
                    int alto = bloco < alturas.length ? alturas[bloco] : 0;
                    if (yc > hor - alto) {
                        rr = 5f;
                        gg = 2f;
                        bb = 13f;
                        int jx = pxi % 5;
                        int andar = (int) (hor - yc) / 3;
                        if ((jx == 1 || jx == 3) && ((int) (hor - yc)) % 3 == 1) {
                            float acesa = hash01(bloco * 7 + jx, andar);
                            if (acesa < 0.22f) {
                                float pisca = hash01(bloco, andar + (int) (t * 0.5f)) < 0.04f ? 0.2f : 1f;
                                float[] janela = acesa < 0.11f ? na : nb;
                                rr += janela[0] * 0.38f * pisca;
                                gg += janela[1] * 0.38f * pisca;
                                bb += janela[2] * 0.38f * pisca;
                            }
                        }
                    }
                } else {
                    // chão de grade de néon em perspectiva, rolando em direção à tela
                    float prof = (h - hor) / Math.max(0.5f, yc - hor);
                    float derivada = (h - hor) / sq(Math.max(0.5f, yc - hor));
                    float v = prof * 0.9f + rolagem;
                    float fv = v - (float) Math.floor(v);
                    float distH = Math.min(fv, 1f - fv) / Math.max(1e-3f, derivada * 0.9f);
                    float espaco = 1f / Math.max(1e-3f, derivada * 0.9f);   // pixels entre duas linhas horizontais
                    float linhaH = Math.max(0f, 1f - distH / 0.9f) * Math.max(0f, Math.min(1f, (espaco - 5f) / 8f));
                    float mundoX = (pxi + 0.5f - w * 0.5f) * prof / (w * 0.5f) * 4f;
                    float fx = mundoX - (float) Math.floor(mundoX);
                    float distV = Math.min(fx, 1f - fx) / Math.max(1e-3f, prof / (w * 0.5f) * 4f);
                    float espacoV = (w * 0.5f) / Math.max(1e-3f, prof * 4f);   // pixels entre duas linhas verticais
                    float linhaV = Math.max(0f, 1f - distV / 0.9f) * Math.max(0f, Math.min(1f, (espacoV - 5f) / 9f));
                    float perto = 1f - (float) Math.exp(-(yc - hor) / (h * 0.09f));
                    rr = 3f;
                    gg = 0f;
                    bb = 9f;
                    float kh = linhaH * perto * 0.55f;
                    float kv = linhaV * perto * 0.45f;
                    rr += nb[0] * kh + na[0] * kv;
                    gg += nb[1] * kh + na[1] * kv;
                    bb += nb[2] * kh + na[2] * kv;
                    // a luz do personagem acende o chão embaixo dele
                    float dx = (pxi + 0.5f - luzX) / (r * 2.2f);
                    float dy = (yc - luzY) / (r * 0.8f);
                    float luz = luzForca / (1f + dx * dx + dy * dy) * (0.4f + linhaH + linhaV);
                    rr += na[0] * luz * 0.45f;
                    gg += na[1] * luz * 0.45f;
                    bb += na[2] * luz * 0.45f;
                }
                float vx2 = (pxi + 0.5f) / w * 2f - 1f;
                float vy2 = yc / h * 2f - 1f;
                float vinheta = 1f - 0.40f * Math.min(1f, (vx2 * vx2 + vy2 * vy2) * 0.55f);
                px[linha + pxi] = empacotar(rr * vinheta, gg * vinheta, bb * vinheta);
            }
        });
        // estrelas que piscam e chuva de dados no céu
        for (int i = 0; i < estrelaX.length; i++) {
            float brilho = 0.25f + 0.25f * (float) Math.sin(t * 1.3f + estrelaFase[i]);
            somar(px, w, h, (int) estrelaX[i], (int) estrelaY[i], 200f, 200f, 255f, brilho);
        }
        for (int i = 0; i < chuvaX.length; i++) {
            float cabeca = (chuvaFase[i] + t * chuvaVelocidade[i]) % (hor + 30f);
            int col = (int) chuvaX[i];
            int bloco = col / 5;
            float topoDoPredio = hor - (bloco < alturas.length ? alturas[bloco] : 0);
            for (int k = 0; k < 14; k++) {
                int yy = (int) cabeca - k * 2;
                if (yy < 0 || yy >= topoDoPredio) {
                    continue;
                }
                float f = (1f - k / 14f) * 0.22f;
                somar(px, w, h, col, yy, na[0], na[1], na[2], k == 0 ? f * 2.2f : f);
            }
        }
    }

    private void desenharRastro(int[] px, int w, int h) {
        for (int i = 0; i < rastros; i++) {
            if (rPegada[i]) {
                float vida = 1f - rIdade[i] / (VIDA_DO_RASTRO * 2.2f);
                float k = vida * vida * 0.9f;
                int gx = Math.round(rX[i]);
                int gy = Math.round(rY[i]);
                for (int dx = -2; dx <= 2; dx++) {
                    somar(px, w, h, gx + dx, gy, cor[0][0], cor[0][1], cor[0][2], k);
                }
                somar(px, w, h, gx, gy + 1, cor[1][0], cor[1][1], cor[1][2], k * 0.5f);
                continue;
            }
            float idade = rIdade[i] / VIDA_DO_RASTRO;
            float k = (float) Math.pow(1f - idade, 1.6f);
            // pixel de fliperama: grade de 2 px, do ciano ao magenta conforme envelhece
            int gx = Math.round(rX[i] / 2f) * 2;
            int gy = Math.round(rY[i] / 2f) * 2 + (int) (idade * 6f);
            int lado = idade < 0.35f ? 2 : 1;
            float cr = cor[0][0] + (cor[1][0] - cor[0][0]) * idade;
            float cg = cor[0][1] + (cor[1][1] - cor[0][1]) * idade;
            float cb = cor[0][2] + (cor[1][2] - cor[0][2]) * idade;
            for (int dy = 0; dy < lado; dy++) {
                for (int dx = 0; dx < lado; dx++) {
                    somar(px, w, h, gx + dx, gy + dy, cr, cg, cb, k * 0.85f);
                }
            }
            if (hash01(i, (int) (tempo * 20f)) < 0.06f) {
                somar(px, w, h, gx, gy, 255f, 255f, 255f, k);   // centelha
            }
        }
    }

    private void desenharSombra(int[] px, int w, int h, float cx, float base, float a) {
        float chao = chao();
        float distancia = Math.max(0f, chao - base);
        float encolhe = 1f / (1f + distancia / (altura * 0.25f));
        float rx = a * 1.1f * encolhe;
        float ry = Math.max(1.5f, a * 0.22f * encolhe);
        for (int yy = (int) (chao - ry - 1); yy <= chao + ry + 1; yy++) {
            for (int xx = (int) (cx - rx - 1); xx <= cx + rx + 1; xx++) {
                if (xx < 0 || yy < 0 || xx >= w || yy >= h) {
                    continue;
                }
                float d = sq((xx + 0.5f - cx) / rx) + sq((yy + 0.5f - chao) / ry);
                if (d < 1f) {
                    int p = px[yy * w + xx];
                    float k = 1f - 0.6f * (1f - d) * encolhe;
                    px[yy * w + xx] = empacotar(((p >> 16) & 0xFF) * k, ((p >> 8) & 0xFF) * k, (p & 0xFF) * k);
                    if (d > 0.7f) {
                        somar(px, w, h, xx, yy, cor[0][0], cor[0][1], cor[0][2], 0.18f * encolhe);
                    }
                }
            }
        }
    }

    private void desenharBits(int[] px, int w, int h) {
        for (int i = 0; i < bits; i++) {
            float some = Math.min(1f, (VIDA_DO_BIT - bIdade[i]) / 2f);
            float pisca = 0.75f + 0.25f * (float) Math.sin(tempo * 9f + i * 1.7f);
            float k = some * pisca;
            int gx = Math.round(bX[i]);
            int gy = Math.round(bY[i]);
            float[] c = (i & 1) == 0 ? cor[0] : cor[1];
            // losango de 5 pixels com miolo branco e um halo
            somar(px, w, h, gx, gy, 255f, 255f, 255f, k * 0.9f);
            somar(px, w, h, gx - 1, gy, c[0], c[1], c[2], k);
            somar(px, w, h, gx + 1, gy, c[0], c[1], c[2], k);
            somar(px, w, h, gx, gy - 1, c[0], c[1], c[2], k);
            somar(px, w, h, gx, gy + 1, c[0], c[1], c[2], k);
            for (int d = -3; d <= 3; d++) {
                for (int e = -3; e <= 3; e++) {
                    float dd = d * d + e * e;
                    if (dd > 1.5f && dd < 10f) {
                        somar(px, w, h, gx + d, gy + e, c[0], c[1], c[2], k * 0.10f / (1f + dd * 0.3f));
                    }
                }
            }
        }
    }

    private void desenharCompanheiro(int[] px, int w, int h, float brilho) {
        float d = raio() * 2.2f * compEscala * (1f - 0.4f * compDentro);
        compor(px, w, h, compX, compY, d, brilho, 0f, 0f, 0f, 0f);
    }

    private void desenharCompanheiroDentro(int[] px, int w, int h, float cx, float cy, float a, float b) {
        float d = Math.min(a, b) * 2.0f * compEscala;
        compor(px, w, h, cx, cy, d, 0.9f * compDentro, cx, cy, a * 0.95f, b * 0.95f);
    }

    /** Cola o quadro do companheiro (fundo preto) somando luz, com borda redonda e suave; com {@code a > 0} recorta no corpo. */
    private void compor(int[] px, int w, int h, float cx, float cy, float diametro, float brilho,
                        float corpoX, float corpoY, float a, float b) {
        companheiro.renderizar(pixelsDoCompanheiro);
        int s = TAMANHO_DO_COMPANHEIRO;
        int x0 = (int) Math.floor(cx - diametro / 2);
        int y0 = (int) Math.floor(cy - diametro / 2);
        int lado = (int) Math.ceil(diametro) + 1;
        for (int yy = y0; yy < y0 + lado; yy++) {
            if (yy < 0 || yy >= h) {
                continue;
            }
            for (int xx = x0; xx < x0 + lado; xx++) {
                if (xx < 0 || xx >= w) {
                    continue;
                }
                float u = (xx + 0.5f - cx) / diametro + 0.5f;
                float v = (yy + 0.5f - cy) / diametro + 0.5f;
                if (u < 0f || v < 0f || u >= 1f || v >= 1f) {
                    continue;
                }
                float raioRel = (float) Math.hypot(u - 0.5f, v - 0.5f) * 2f;
                float mascara = 1f - suave(0.62f, 0.98f, raioRel);
                if (a > 0f) {
                    float dentro = sq((xx + 0.5f - corpoX) / a) + sq((yy + 0.5f - corpoY) / b);
                    mascara *= 1f - suave(0.75f, 1f, dentro);
                }
                if (mascara <= 0f) {
                    continue;
                }
                int p = pixelsDoCompanheiro[Math.min(s - 1, (int) (v * s)) * s + Math.min(s - 1, (int) (u * s))];
                float k = mascara * brilho;
                somar(px, w, h, xx, yy, ((p >> 16) & 0xFF), ((p >> 8) & 0xFF), (p & 0xFF), k);
            }
        }
    }

    /** As outras fatias do ser de 4D: ecos coloridos atrás dele quando corre, e tremendo quando pensa. */
    private void desenharEcos(int[] px, int w, int h, float a, float b, float inclinar) {
        float velocidade = (float) Math.hypot(vx, vy);
        float forca = Math.min(1f, Math.max(0f, (velocidade - altura * 0.35f) / (altura * 0.8f)));
        if (modo == PlasmaEngine.Modo.PENSANDO) {
            forca = Math.max(forca, 0.55f);
        }
        if (forca <= 0.02f) {
            return;
        }
        for (int e = 1; e <= 2; e++) {
            float ex;
            float ey;
            if (modo == PlasmaEngine.Modo.PENSANDO) {
                float ang = tempo * 2.4f + e * (float) Math.PI;
                ex = x + (float) Math.cos(ang) * a * 0.16f;
                ey = y + (float) Math.sin(ang * 1.3f) * b * 0.10f;
            } else {
                ex = x - vx * 0.045f * e;
                ey = y - vy * 0.045f * e;
            }
            desenharCorpo(px, w, h, ex, ey, a * (1f - 0.04f * e), b * (1f - 0.04f * e), inclinar, true, e == 1 ? cor[0] : cor[1],
                    forca * (0.32f - 0.08f * e));
        }
    }

    private void desenharFeixe(int[] px, int w, int h, float cx, float cy, float r) {
        float dx = compX - cx;
        float dy = compY - cy;
        float d = (float) Math.hypot(dx, dy);
        if (d < r * 1.3f) {
            return;
        }
        float ux = dx / d;
        float uy = dy / d;
        float inicio = r * 1.05f;
        float fim = d - raio() * 0.75f * compEscala;
        float amplitude = 1.2f + 4f * nivel + (modo == PlasmaEngine.Modo.FALANDO ? 1.5f : 0f);
        float forca = modo == PlasmaEngine.Modo.OCIOSO ? 0.25f + 0.2f * (float) Math.max(0, Math.sin(tempo * 1.7f)) : 0.5f + 0.4f * nivel;
        for (float s = inicio; s < fim; s += 0.7f) {
            float t = (s - inicio) / Math.max(1f, fim - inicio);
            float onda = (float) Math.sin(s * 0.45f - tempo * 14f) * amplitude * (float) Math.sin(t * Math.PI);
            float traco = ((s - tempo * 60f) / 5f) % 2f;
            if (traco < 0) {
                traco += 2f;
            }
            if (traco > 1.4f) {
                continue;
            }
            float qx = cx + ux * s - uy * onda;
            float qy = cy + uy * s + ux * onda;
            float[] c = t < 0.5f ? cor[0] : cor[1];
            acender(px, w, h, qx, qy, c, forca);
        }
    }

    private void desenharFagulhas(int[] px, int w, int h) {
        for (int i = 0; i < fagulhas; i++) {
            float k = 1f - fIdade[i] / 0.42f;
            float[] c = k > 0.6f ? cor[3] : (k > 0.3f ? cor[0] : cor[1]);
            somar(px, w, h, Math.round(fX[i]), Math.round(fY[i]), c[0], c[1], c[2], k * 0.9f);
        }
    }

    /** O orbe: vidro escuro em superelipse, sombreado em pontilhado de fliperama, latitudes 4D e borda de néon. */
    private void desenharCorpo(int[] px, int w, int h, float cx, float cy, float a, float b, float inclinar,
                               boolean silhueta, float[] tinta, float opacidade) {
        float n = 2.6f;
        int x0 = (int) Math.floor(cx - a * 1.45f - 6);
        int x1 = (int) Math.ceil(cx + a * 1.45f + 6);
        int y0 = (int) Math.floor(cy - b - 6);
        int y1 = (int) Math.ceil(cy + b * 1.35f + 6);
        float menor = Math.min(a, b);
        float quarta = (float) Math.sin(tempo * 0.7f) * 0.5f + (modo == PlasmaEngine.Modo.PENSANDO ? tempo * 0.8f : tempo * 0.18f);
        float[] na = cor[0];
        float[] nb = cor[1];
        float[] base = cor[2];
        for (int yy = Math.max(0, y0); yy <= Math.min(h - 1, y1); yy++) {
            for (int xx = Math.max(0, x0); xx <= Math.min(w - 1, x1); xx++) {
                float ly = yy + 0.5f - cy;
                float lx = xx + 0.5f - cx - inclinar * ly;
                float u = lx / a;
                float v = ly / b;
                float sd = (float) Math.pow(Math.pow(Math.abs(u), n) + Math.pow(Math.abs(v), n), 1.0 / n) - 1f;
                float sdPx = sd * menor;
                // pés: dois propulsores arredondados embaixo
                float pe = pe(u, v, a, b);
                if (pe < sdPx) {
                    if (pe < 0.5f && !silhueta) {
                        float cobre = Math.min(1f, 0.5f - pe);
                        boolean borda = pe > -1.2f;
                        float[] c = borda ? na : base;
                        float kk = borda ? 0.8f : 1f;
                        misturar(px, w, xx, yy, c[0] * kk, c[1] * kk, c[2] * kk, cobre);
                    }
                    continue;
                }
                if (silhueta) {
                    if (sdPx < 0.5f) {
                        float cobre = Math.min(1f, 0.5f - sdPx);
                        float borda = sdPx > -1.6f ? 1f : 0.35f;
                        somar(px, w, h, xx, yy, tinta[0], tinta[1], tinta[2], cobre * borda * opacidade);
                    }
                    continue;
                }
                if (sdPx > 0.5f) {
                    float halo = (float) Math.exp(-sdPx / 2.6f) * (0.30f + 0.25f * nivel + 0.5f * flash);
                    float lado = Math.max(0f, Math.min(1f, 0.5f + 0.5f * (u - v)));
                    somar(px, w, h, xx, yy, na[0] + (nb[0] - na[0]) * lado, na[1] + (nb[1] - na[1]) * lado,
                            na[2] + (nb[2] - na[2]) * lado, halo);
                    continue;
                }
                float cobre = Math.min(1f, 0.5f - sdPx);
                float nz = (float) Math.sqrt(Math.max(0f, 1f - u * u * 0.85f - v * v * 0.85f));
                float difusa = Math.max(0f, -0.45f * u - 0.55f * v + 0.70f * nz);
                // pontilhado de Bayer: sombra em degraus, como um sprite de fliperama
                float limiar = (BAYER[(yy & 3) * 4 + (xx & 3)] + 0.5f) / 16f;
                float degraus = 5f;
                float sombreado = (float) Math.floor(difusa * degraus + limiar) / degraus;
                float luz = 0.45f + 0.95f * sombreado;
                float rr = base[0] * luz;
                float gg = base[1] * luz;
                float bb = base[2] * luz;
                // borda iluminada: néon A em cima/esquerda, néon B embaixo/direita
                float aro = (float) Math.pow(1f - nz, 3f) * 1.25f;
                float lado = Math.max(0f, Math.min(1f, 0.5f + 0.6f * (u - v)));
                rr += (na[0] + (nb[0] - na[0]) * lado) * aro;
                gg += (na[1] + (nb[1] - na[1]) * lado) * aro;
                bb += (na[2] + (nb[2] - na[2]) * lado) * aro;
                // latitudes da hiperesfera: a fatia 4D muda e as linhas correm por dentro
                float lat = v * 3.2f + quarta;
                float fl = lat - (float) Math.floor(lat);
                float linhaLat = Math.max(0f, 1f - Math.min(fl, 1f - fl) * b / 0.9f / 3.2f);
                float merid = (float) Math.asin(Math.max(-1f, Math.min(1f, u))) * 2.2f + quarta * 1.7f;
                float fm = merid - (float) Math.floor(merid);
                float linhaMer = Math.max(0f, 1f - Math.min(fm, 1f - fm) * a / 1.3f / 2.2f);
                float grade = (linhaLat * 0.30f + linhaMer * 0.16f) * nz;
                rr += na[0] * grade;
                gg += na[1] * grade;
                bb += na[2] * grade;
                // brilho especular em bloco (2x2) no alto à esquerda
                if (Math.abs(u + 0.42f) < 0.11f && Math.abs(v + 0.55f) < 0.08f) {
                    rr += 160f;
                    gg += 160f;
                    bb += 170f;
                }
                rr += 255f * flash * 0.25f;
                gg += 255f * flash * 0.25f;
                bb += 255f * flash * 0.25f;
                if (sdPx > -1.3f) {
                    // contorno de néon nítido
                    float lad = Math.max(0f, Math.min(1f, 0.5f + 0.6f * (u - v)));
                    rr = na[0] + (nb[0] - na[0]) * lad;
                    gg = na[1] + (nb[1] - na[1]) * lad;
                    bb = na[2] + (nb[2] - na[2]) * lad;
                }
                misturar(px, w, xx, yy, rr, gg, bb, cobre);
            }
        }
    }

    /** Distância (em pixels, negativa dentro) até um dos dois pés-propulsores. */
    private float pe(float u, float v, float a, float b) {
        float abre = andando ? 0.14f * Math.abs((float) Math.sin(faseDoPulo + Math.PI / 2)) : 0f;
        float melhor = Float.MAX_VALUE;
        for (int lado = -1; lado <= 1; lado += 2) {
            float pu = (u - lado * 0.44f) / 0.24f;
            float pv = (v - (0.98f + abre * (lado < 0 ? 1f : 0.4f))) / 0.16f;
            float d = ((float) Math.sqrt(pu * pu + pv * pv) - 1f) * 0.2f * Math.min(a, b);
            melhor = Math.min(melhor, d);
        }
        return melhor;
    }

    private void desenharRosto(int[] px, int w, int h, float cx, float cy, float a, float b, float inclinar) {
        // visor: faixa de vidro preto com reflexo que passa
        float visorY = -0.14f;
        float visorA = 0.80f;
        float visorB = 0.30f;
        for (int yy = (int) (cy + (visorY - visorB) * b) - 1; yy <= cy + (visorY + visorB) * b + 1; yy++) {
            for (int xx = (int) (cx - a) - 2; xx <= cx + a + 2; xx++) {
                if (xx < 0 || yy < 0 || xx >= w || yy >= h) {
                    continue;
                }
                float ly = yy + 0.5f - cy;
                float u = (xx + 0.5f - cx - inclinar * ly) / a;
                float v = ly / b;
                float dv = sq(sq(u / visorA)) + sq(sq((v - visorY) / visorB));
                if (dv >= 1f) {
                    continue;
                }
                float cobre = Math.min(1f, (1f - dv) * visorB * b * 1.2f);
                float reflexo = (u * 0.8f + v + tempo * 0.12f) % 1.3f;
                if (reflexo < 0) {
                    reflexo += 1.3f;
                }
                float sheen = reflexo < 0.10f ? 0.12f : 0f;
                float borda = dv > 0.78f ? 0.35f : 0f;
                float rr = 3f + 255f * sheen + cor[0][0] * borda;
                float gg = 3f + 255f * sheen + cor[0][1] * borda;
                float bb = 9f + 255f * sheen + cor[0][2] * borda;
                misturar(px, w, xx, yy, rr, gg, bb, cobre);
            }
        }

        float[] led = cor[3];
        float olhoCx = cx - inclinar * b * 0.14f;
        float olhoCy = cy + visorY * b;
        Expressao e = expressao();
        for (int lado = -1; lado <= 1; lado += 2) {
            float ox = olhoCx + lado * a * 0.33f + olharX * a * 0.12f;
            float oy = olhoCy + olharY * b * 0.07f;
            switch (e) {
                case FELIZ -> olhoFeliz(px, w, h, ox, oy, a * 0.15f, led);
                case CARREGANDO -> olhoCarregando(px, w, h, ox, oy, Math.max(2.2f, a * 0.14f), led, lado);
                default -> {
                    float ew = Math.max(2f, a * (e == Expressao.ATENTO ? 0.19f : 0.15f));
                    float eh = Math.max(2f, b * (e == Expressao.ATENTO ? 0.38f : (e == Expressao.FALANDO ? 0.24f : 0.30f)));
                    eh = Math.max(1f, eh * (1f - piscar));
                    olhoBloco(px, w, h, ox, oy, ew, eh, led, e == Expressao.ATENTO);
                }
            }
        }

        // boca: grade de LED (vira equalizador quando fala)
        int[] alturas = boca();
        float bocaY = cy + b * 0.42f;
        int largBarra = 2;
        int vao = 1;
        int total = BARRAS_DA_BOCA * largBarra + (BARRAS_DA_BOCA - 1) * vao;
        int bx0 = Math.round(cx - inclinar * b * 0.42f - total / 2f);
        boolean sorriso = modo == PlasmaEngine.Modo.OCIOSO && tempo >= comendoAte;
        int varre = (int) ((Math.sin(tempo * 5f) * 0.5f + 0.5f) * (BARRAS_DA_BOCA - 1) + 0.5f);
        for (int i = 0; i < BARRAS_DA_BOCA; i++) {
            int altura = alturas[i];
            int curva = sorriso ? ((i == 0 || i == BARRAS_DA_BOCA - 1) ? -1 : 0) : 0;
            float intensidade = modo == PlasmaEngine.Modo.PENSANDO ? (i == varre ? 1f : 0.3f) : 1f;
            int topo = Math.round(bocaY - altura / 2f) + curva;
            for (int yy = topo; yy < topo + altura; yy++) {
                for (int k = 0; k < largBarra; k++) {
                    int xx = bx0 + i * (largBarra + vao) + k;
                    somar(px, w, h, xx, yy, led[0], led[1], led[2], 0.95f * intensidade);
                    somar(px, w, h, xx, yy - 1, cor[0][0], cor[0][1], cor[0][2], 0.12f * intensidade);
                    somar(px, w, h, xx, yy + 1, cor[0][0], cor[0][1], cor[0][2], 0.12f * intensidade);
                }
            }
        }

        // ouvindo: ondas de som entrando pelos lados do visor, mais fortes com a voz
        if (modo == PlasmaEngine.Modo.OUVINDO) {
            for (int lado = -1; lado <= 1; lado += 2) {
                for (int onda = 0; onda < 3; onda++) {
                    float fase = (tempo * 1.6f + onda / 3f) % 1f;
                    float raio = a * (1.15f + 0.55f * (1f - fase));
                    float forca = (0.25f + 0.75f * nivel) * fase;
                    for (float ang = -0.55f; ang <= 0.55f; ang += 0.04f) {
                        float qx = cx + lado * (float) Math.cos(ang) * raio;
                        float qy = olhoCy + (float) Math.sin(ang) * raio;
                        acender(px, w, h, qx, qy, cor[0], forca * 0.6f);
                    }
                }
            }
        }
    }

    private void olhoBloco(int[] px, int w, int h, float ox, float oy, float ew, float eh, float[] led, boolean brilhoExtra) {
        int x0 = Math.round(ox - ew / 2f);
        int y0 = Math.round(oy - eh / 2f);
        int lw = Math.max(1, Math.round(ew));
        int lh = Math.max(1, Math.round(eh));
        for (int yy = y0 - 1; yy <= y0 + lh; yy++) {
            for (int xx = x0 - 1; xx <= x0 + lw; xx++) {
                boolean dentro = xx >= x0 && xx < x0 + lw && yy >= y0 && yy < y0 + lh;
                boolean canto = lh > 2 && lw > 2 && (xx == x0 || xx == x0 + lw - 1) && (yy == y0 || yy == y0 + lh - 1);
                if (dentro && !canto) {
                    somar(px, w, h, xx, yy, led[0], led[1], led[2], 1f);
                } else {
                    somar(px, w, h, xx, yy, cor[0][0], cor[0][1], cor[0][2], 0.30f);
                }
            }
        }
        if (brilhoExtra && lh > 3) {
            int bx = x0 + 1;
            int by = y0 + 1;
            if (bx >= 0 && by >= 0 && bx < w && by < h) {
                misturar(px, w, bx, by, 20f, 20f, 40f, 0.9f);   // reflexo escuro: olho "molhado"
            }
        }
    }

    private void olhoFeliz(int[] px, int w, int h, float ox, float oy, float tamanho, float[] led) {
        int t = Math.max(2, Math.round(tamanho));
        for (int i = -t; i <= t; i++) {
            int yy = Math.round(oy + Math.abs(i) - t / 2f);
            somar(px, w, h, Math.round(ox) + i, yy, led[0], led[1], led[2], 1f);
            somar(px, w, h, Math.round(ox) + i, yy + 1, led[0], led[1], led[2], 0.55f);
        }
    }

    private void olhoCarregando(int[] px, int w, int h, float ox, float oy, float raio, float[] led, int lado) {
        int pontos = 6;
        float giro = tempo * 7f * lado;
        for (int i = 0; i < pontos; i++) {
            float ang = giro + i * DOIS_PI / pontos;
            float idade = ((i - giro / (DOIS_PI / pontos)) % pontos + pontos) % pontos / pontos;
            float k = 0.25f + 0.75f * (1f - idade);
            somar(px, w, h, Math.round(ox + (float) Math.cos(ang) * raio), Math.round(oy + (float) Math.sin(ang) * raio),
                    led[0], led[1], led[2], k);
        }
    }

    private void desenharAneis(int[] px, int w, int h) {
        for (int i = 0; i < aneis; i++) {
            float t = aIdade[i] / 0.9f;
            float k = (1f - t) * (1f - t);
            if (aDoClique[i]) {
                // marca de clique: losango de pixels que se abre
                float raio = 3f + t * raio() * 1.4f;
                int lados = (int) (raio * 4);
                for (int s = 0; s < lados; s += 2) {
                    float p = s / (float) lados * 4f;
                    int q = (int) p;
                    float f = p - q;
                    float qx = q == 0 ? f : (q == 1 ? 1f - f : (q == 2 ? -f : f - 1f));
                    float qy = q == 0 ? f - 1f : (q == 1 ? f : (q == 2 ? 1f - f : -f));
                    somar(px, w, h, Math.round(aX[i] + qx * raio), Math.round(aY[i] + qy * raio), cor[1][0], cor[1][1], cor[1][2], k * 0.9f);
                }
                continue;
            }
            float raio = raio() * (0.3f + 2.2f * t);
            int pontos = (int) (raio * 5f);
            for (int s = 0; s < pontos; s++) {
                if ((s / 3) % 2 == 1) {
                    continue;
                }
                float ang = s * DOIS_PI / pontos;
                acender(px, w, h, aX[i] + (float) Math.cos(ang) * raio * 1.3f, aY[i] + (float) Math.sin(ang) * raio * 0.75f,
                        cor[0], k * (0.4f + 0.5f * nivel));
            }
        }
    }

    private void posProcessar(int[] px, int w, int h) {
        final float g = glitch / 0.16f;
        final int separacao = 1 + Math.round(2f * g);
        final float[] y0 = glitchY0.clone();
        final float[] y1 = glitchY1.clone();
        final float[] gdx = glitchDx.clone();
        IntStream.range(0, h).parallel().forEach(py -> {
            int[] linha = new int[w];
            System.arraycopy(px, py * w, linha, 0, w);
            float yn = py / (float) h;
            int deslocamento = 0;
            if (g > 0f) {
                for (int k = 0; k < y0.length; k++) {
                    if (yn >= y0[k] && yn <= y1[k]) {
                        deslocamento += Math.round(gdx[k] * w * g);
                    }
                }
            }
            float escuro = (py & 1) == 1 ? 0.86f : 1f;
            for (int xx = 0; xx < w; xx++) {
                int base = xx + deslocamento;
                int pr = linha[Math.max(0, Math.min(w - 1, base + separacao))];
                int pg = linha[Math.max(0, Math.min(w - 1, base))];
                int pb = linha[Math.max(0, Math.min(w - 1, base - separacao))];
                int r = (int) (((pr >> 16) & 0xFF) * escuro);
                int gr = (int) (((pg >> 8) & 0xFF) * escuro);
                int b = (int) ((pb & 0xFF) * escuro);
                px[py * w + xx] = 0xFF000000 | (r << 16) | (gr << 8) | b;
            }
        });
    }

    // --- Pincéis ----------------------------------------------------------------------------------------

    private static void acender(int[] px, int w, int h, float qx, float qy, float[] c, float forca) {
        int x0 = (int) Math.floor(qx);
        int y0 = (int) Math.floor(qy);
        float fx = qx - x0;
        float fy = qy - y0;
        somar(px, w, h, x0, y0, c[0], c[1], c[2], forca * (1 - fx) * (1 - fy));
        somar(px, w, h, x0 + 1, y0, c[0], c[1], c[2], forca * fx * (1 - fy));
        somar(px, w, h, x0, y0 + 1, c[0], c[1], c[2], forca * (1 - fx) * fy);
        somar(px, w, h, x0 + 1, y0 + 1, c[0], c[1], c[2], forca * fx * fy);
    }

    private static void somar(int[] px, int w, int h, int qx, int qy, float r, float g, float b, float k) {
        if (qx < 0 || qy < 0 || qx >= w || qy >= h || k <= 0f) {
            return;
        }
        int p = px[qy * w + qx];
        int ri = Math.min(255, ((p >> 16) & 0xFF) + (int) (r * k));
        int gi = Math.min(255, ((p >> 8) & 0xFF) + (int) (g * k));
        int bi = Math.min(255, (p & 0xFF) + (int) (b * k));
        px[qy * w + qx] = 0xFF000000 | (ri << 16) | (gi << 8) | bi;
    }

    private static void misturar(int[] px, int w, int qx, int qy, float r, float g, float b, float alfa) {
        int i = qy * w + qx;
        int p = px[i];
        float pr = (p >> 16) & 0xFF;
        float pg = (p >> 8) & 0xFF;
        float pb = p & 0xFF;
        px[i] = empacotar(pr + (r - pr) * alfa, pg + (g - pg) * alfa, pb + (b - pb) * alfa);
    }

    private static int empacotar(float r, float g, float b) {
        int ri = r > 255f ? 255 : (r < 0f ? 0 : (int) r);
        int gi = g > 255f ? 255 : (g < 0f ? 0 : (int) g);
        int bi = b > 255f ? 255 : (b < 0f ? 0 : (int) b);
        return 0xFF000000 | (ri << 16) | (gi << 8) | bi;
    }

    private static float hash01(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    private static float suave(float de, float ate, float valor) {
        float t = Math.max(0f, Math.min(1f, (valor - de) / (ate - de)));
        return t * t * (3f - 2f * t);
    }

    private static float sq(float v) {
        return v * v;
    }
}
