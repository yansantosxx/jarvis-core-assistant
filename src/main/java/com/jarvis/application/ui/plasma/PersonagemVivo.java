package com.jarvis.application.ui.plasma;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * O rosto do Jarvis: um drone de rua cyberpunk que é uma fatia de um ser de quatro dimensões.
 *
 * <p>Uma cabeça blindada e angular (metal preto, placas, costuras de luz, faixa de alerta, aletas e antenas), com uma
 * fenda de visor em V e um único olho de varredura que corre por ela, e uma grade de vocoder no queixo que vira onda
 * quando ele fala. Um HUD em letras de pixel mostra o estado. Quando ele corre aparecem ecos coloridos (as outras
 * fatias). Voa com dois bocais de propulsão, deixa um rastro de falha digital e absorve "bits" (os que caem onde o
 * usuário clica e os que caem do céu). Um clique em cima dele trava a mira.
 *
 * <p>A forma 4D de antes ({@link PlasmaVivo}: massa de energia e tesseract) em miniatura só aparece dentro do corpo, no
 * centro, enquanto o Jarvis pensa; nos outros estados ela fica escondida. Cada estado tem também o seu cenário
 * (carros voadores, espectro do microfone, neurônios, refletores e ON AIR, páginas da web e radar), com troca suave.
 *
 * <p>Java puro, sem JavaFX (testável e gera quadros sem janela). Coordenadas em pixels do quadro interno; o clique
 * chega de -1 a 1 em cada eixo. Não é thread-safe: use sempre da mesma thread.
 */
public final class PersonagemVivo {

    /** Como o olho está agora (ALVO = mira travada depois de um clique em cima dele). */
    public enum Expressao { NORMAL, ATENTO, CARREGANDO, PESQUISANDO, ALVO, FALANDO }

    private static final float DOIS_PI = (float) (Math.PI * 2);

    // Cores por modo (mesma ordem de PlasmaEngine.Modo): néon A (luzes), néon B (sombras quentes), corpo e LED
    private static final float[][][] CORES = {
            {{30, 230, 255}, {255, 40, 190}, {20, 6, 46}, {200, 255, 255}},     // OCIOSO: ciano e magenta
            {{150, 255, 40}, {30, 240, 200}, {6, 30, 26}, {225, 255, 190}},     // OUVINDO: verde ácido
            {{150, 80, 255}, {255, 50, 200}, {26, 6, 52}, {245, 210, 255}},     // PENSANDO: ultravioleta
            {{255, 190, 40}, {255, 50, 110}, {44, 10, 16}, {255, 245, 200}},    // FALANDO: âmbar e vermelho
            {{50, 150, 255}, {0, 255, 170}, {6, 16, 44}, {205, 235, 255}}       // PESQUISANDO: azul de rede e verde-água
    };
    private static final int CENAS = 5;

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
    private float compEscala = 1f;
    private float compDentro;          // 0 = escondido, 1 = inteiro dentro do corpo (só aparece quando ele pensa)
    private float proximoBitDoCeu = 4f;

    // Cenário (refeito quando o tamanho muda)
    private int[] predios = new int[0];
    private float[] estrelaX = new float[0];
    private float[] estrelaY = new float[0];
    private float[] estrelaFase = new float[0];
    private float[] chuvaX = new float[0];
    private float[] chuvaVelocidade = new float[0];
    private float[] chuvaFase = new float[0];
    private float rolagemDoChao;
    private float[][] letreiros = new float[0][];
    private float[][] gotas = new float[0][];

    // Estado geral
    private PlasmaEngine.Modo modo = PlasmaEngine.Modo.OCIOSO;
    private boolean pesquisando;
    /** Peso de cada cenário (ocioso, ouvindo, pensando, falando, pesquisando); troca suave quando o estado muda. */
    private final float[] cena = new float[CENAS];
    private int cenaAnterior;
    private float tChuva;
    private float tDados;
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
    private float travadoAte = -1f;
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
        cena[0] = 1f;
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

    /** Pensando e ao mesmo tempo buscando na web: o cenário vira o de pesquisa. Só vale enquanto o modo é PENSANDO. */
    public void definirPesquisando(boolean buscando) {
        pesquisando = buscando;
    }

    private boolean buscando() {
        return pesquisando && modo == PlasmaEngine.Modo.PENSANDO;
    }

    /** Qual dos cenários vale agora (0 ocioso, 1 ouvindo, 2 pensando, 3 falando, 4 pesquisando). */
    private int indiceDaCena() {
        return buscando() ? 4 : modo.ordinal();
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
            travadoAte = tempo + 1.2f;
            esticarVelocidade += 1.6f;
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

    /** Quanto da forma 4D está à mostra dentro do corpo: 0 escondida (sempre, menos pensando) a 1 inteira. */
    public float companheiroVisivel() {
        return compDentro;
    }

    /** Peso do cenário do estado (0 a 1), para os testes; índices: 0 ocioso, 1 ouvindo, 2 pensando, 3 falando, 4 pesquisando. */
    public float pesoDoCenario(int indice) {
        return cena[indice];
    }

    public Expressao expressao() {
        if (tempo < travadoAte) {
            return Expressao.ALVO;
        }
        return switch (modo) {
            case OUVINDO -> Expressao.ATENTO;
            case PENSANDO -> buscando() ? Expressao.PESQUISANDO : Expressao.CARREGANDO;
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
            if (modo == PlasmaEngine.Modo.FALANDO) {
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
        int m = indiceDaCena();
        if (m != cenaAnterior) {
            cenaAnterior = m;
            iniciarGlitch();      // a troca de estado vem com uma falha na imagem
            flash = Math.max(flash, 0.4f);
        }
        float passo = Math.min(1f, dt * 3.5f);
        for (int i = 0; i < CENAS; i++) {
            cena[i] += ((i == m ? 1f : 0f) - cena[i]) * Math.min(1f, dt * 2.6f);
        }
        // o tempo da chuva e da chuva de dados corre diferente em cada cenário
        tChuva += dt * (cena[0] + 0.30f * cena[1] + 0.55f * cena[2] + 0.12f * cena[3] + 1.5f * cena[4]);
        tDados += dt * (cena[0] + 0.5f * cena[1] + 3.2f * cena[2] + cena[3] + 2.2f * cena[4]);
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
            esticarVelocidade += 0.5f * nivel;
        }

        // mola do achatamento (pulos, sustos, mordidas)
        esticarVelocidade += (-esticar * 140f - esticarVelocidade * 9f) * dt;
        esticar += esticarVelocidade * dt;
        esticar = Math.max(-0.35f, Math.min(0.35f, esticar));
        flash = Math.max(0f, flash - dt * 3f);

        rolagemDoChao += dt * (cena[2] * 0.9f + cena[4] * 1.8f + (cena[0] + cena[1] + cena[3]) * (0.22f + 0.6f * nivel));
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
                    andando = false;   // sem pulinhos: ele só flutua (às vezes rente ao chão)
                    alvoX = largura * (0.14f + 0.72f * acaso.nextFloat());
                    alvoY = acaso.nextFloat() < 0.3f ? chao() - r * 2.2f : altura * (0.18f + 0.40f * acaso.nextFloat());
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
        } else if (buscando()) {
            lx = 0.9f * (float) Math.sin(tempo * 2.3f);
            ly = -0.2f + 0.3f * (float) Math.sin(tempo * 1.4f);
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
        // a forma 4D só aparece quando ele pensa: nasce no centro do corpo e some assim que o pensamento acaba
        boolean pensandoFundo = modo == PlasmaEngine.Modo.PENSANDO && !buscando();
        float dentroAlvo = pensandoFundo ? 1f : 0f;
        compDentro += (dentroAlvo - compDentro) * Math.min(1f, dt * (pensandoFundo ? 3.5f : 6f));
        compEscala += ((pensandoFundo ? 0.85f : 0.6f) - compEscala) * Math.min(1f, dt * 3f);
        if (compDentro > 0.01f) {
            companheiro.definirModo(modo);
            companheiro.definirNivel(nivel);
            companheiro.avancar(dt);
        }

        // ocioso, caem bits do céu para o personagem caçar
        if (modo == PlasmaEngine.Modo.OCIOSO) {
            proximoBitDoCeu -= dt;
            if (proximoBitDoCeu <= 0f) {
                novoBit(largura * (0.1f + 0.8f * acaso.nextFloat()), altura * 0.12f, (acaso.nextFloat() - 0.5f) * 30f, 25f);
                proximoBitDoCeu = 5f + acaso.nextFloat() * 5f;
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
                    comendoAte = tempo + 0.18f;
                    flash = 0.35f;
                    if (acaso.nextFloat() < 0.25f) {
                        iniciarGlitch();
                    }
                    esticarVelocidade -= 0.8f;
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
                alto = (int) (altura * (0.05f + 0.15f * r.nextFloat() * r.nextFloat() + (r.nextFloat() < 0.12f ? 0.12f : 0f)));
            }
            predios[i] = alto;
        }
        // letreiros de néon nas fachadas: verticais (estreitos e altos) e horizontais
        int nLetreiros = Math.max(3, largura / 40);
        letreiros = new float[nLetreiros][];
        for (int i = 0; i < nLetreiros; i++) {
            int bloco = r.nextInt(blocos);
            float topo = horizonte() - predios[bloco];
            boolean vertical = r.nextBoolean();
            float lw = vertical ? 2 : 6 + r.nextInt(6);
            float lh = vertical ? 6 + r.nextInt(10) : 2;
            float ly = topo + 2 + r.nextFloat() * Math.max(1f, predios[bloco] - lh - 4);
            letreiros[i] = new float[]{bloco * 5f + r.nextInt(3), ly, lw, lh, r.nextInt(3), r.nextFloat() * 10f};
        }
        // chuva inclinada sobre a cena inteira
        int nGotas = Math.max(20, largura * altura / 900);
        gotas = new float[nGotas][];
        for (int i = 0; i < nGotas; i++) {
            gotas[i] = new float[]{r.nextFloat() * (largura + altura * 0.3f), r.nextFloat() * altura, altura * (0.9f + 0.6f * r.nextFloat()),
                    3 + r.nextInt(5)};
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

    // --- Cenário de cada estado -------------------------------------------------------------------------

    /**
     * O que o mundo faz em cada estado, misturado pelo peso {@link #cena} para a troca ser suave: ocioso tem carros
     * voadores cruzando o céu; ouvindo, um espectro do microfone no horizonte e a onda da voz chegando de lado;
     * pensando, uma rede de neurônios mandando pulsos para ele; falando, refletores, ON AIR e o espectro da voz no
     * chão; pesquisando, páginas da web voando, um radar e uma linha de varredura.
     */
    private void desenharCenario(int[] px, int w, int h, float cx, float cy) {
        if (cena[0] > 0.02f) {
            carrosVoadores(px, w, h, cena[0]);
        }
        if (cena[1] > 0.02f) {
            cenarioOuvindo(px, w, h, cx, cy, cena[1]);
        }
        if (cena[2] > 0.02f) {
            cenarioPensando(px, w, h, cx, cy, cena[2]);
        }
        if (cena[3] > 0.02f) {
            cenarioFalando(px, w, h, cx, cena[3]);
        }
        if (cena[4] > 0.02f) {
            cenarioPesquisando(px, w, h, cx, cy, cena[4]);
        }
    }

    private void carrosVoadores(int[] px, int w, int h, float peso) {
        float hor = horizonte();
        for (int i = 0; i < 3; i++) {
            float ciclo = 9f + 4f * i;
            float fase = ((tempo + i * 5.3f) % ciclo) / ciclo;
            boolean paraDireita = (i & 1) == 0;
            float xx = (paraDireita ? fase : 1f - fase) * (w * 2f) - w * 0.5f;
            float yy = hor * (0.16f + 0.2f * i) + (float) Math.sin(tempo * 0.8f + i) * 2f;
            float[] c = i == 1 ? AMARELO : cor[0];
            int sentido = paraDireita ? 1 : -1;
            for (int s = 0; s < 16; s++) {
                somar(px, w, h, Math.round(xx) - sentido * s, Math.round(yy), c[0], c[1], c[2], peso * 0.9f * (1f - s / 16f));
            }
            somar(px, w, h, Math.round(xx), Math.round(yy), 255f, 255f, 255f, peso);
            somar(px, w, h, Math.round(xx) - sentido * 3, Math.round(yy) + 1, cor[1][0], cor[1][1], cor[1][2], peso * 0.8f);
        }
    }

    /** Ouvindo: espectro do microfone no horizonte e a onda da voz entrando dos dois lados até a cabeça. */
    private void cenarioOuvindo(int[] px, int w, int h, float cx, float cy, float peso) {
        float hor = horizonte();
        int barras = w / 4;
        for (int i = 0; i < barras; i++) {
            float onda = 0.5f + 0.5f * (float) (Math.sin(tempo * 7f + i * 0.7f) * Math.sin(tempo * 3.1f + i * 1.3f));
            float envelope = 0.35f + 0.65f * (float) Math.exp(-sq((i - barras / 2f) / (barras * 0.38f)));
            float alto = 2f + (0.08f + 0.92f * nivel) * onda * envelope * hor * 0.34f;
            int xx = i * 4 + 1;
            for (int d = 0; d < 2; d++) {
                for (int k = 0; k < (int) alto; k++) {
                    float f = k / alto;
                    float[] c = f > 0.6f ? cor[3] : (f > 0.3f ? cor[0] : cor[1]);
                    somar(px, w, h, xx + d, (int) hor - k, c[0], c[1], c[2], peso * 0.40f * (1f - 0.5f * f));
                }
            }
        }
        for (int xx = 0; xx < w; xx++) {
            float distancia = Math.abs(xx - cx);
            float envelope = Math.min(1f, distancia / (w * 0.28f));
            float amplitude = (1f + nivel * 13f) * envelope;
            float lado = xx < cx ? 1f : -1f;
            float yy = cy + (float) Math.sin(xx * 0.11f + lado * tempo * 9f) * amplitude;
            acender(px, w, h, xx, yy, cor[0], peso * 0.55f);
            acender(px, w, h, xx, yy + 1f, cor[1], peso * 0.18f);
        }
    }

    /** Pensando: neurônios espalhados pelo céu mandando pulsos de luz para o centro do corpo. */
    private void cenarioPensando(int[] px, int w, int h, float cx, float cy, float peso) {
        float hor = horizonte();
        int neuronios = 16;
        for (int i = 0; i < neuronios; i++) {
            float nx = 6f + hash01(i, 1) * (w - 12f);
            float ny = 6f + hash01(i, 2) * (hor - 6f);
            float dx = cx - nx;
            float dy = cy - ny;
            float distancia = (float) Math.hypot(dx, dy);
            if (distancia < raio() * 2f) {
                continue;
            }
            for (float s = 0; s < distancia - raio() * 1.3f; s += 3f) {
                float f = s / distancia;
                acender(px, w, h, nx + dx * f, ny + dy * f, cor[0], peso * 0.22f);
            }
            float pulso = (tempo * (0.55f + 0.3f * hash01(i, 3)) + hash01(i, 4)) % 1f;
            float alvo = (distancia - raio() * 1.3f) / distancia;
            for (int cauda = 0; cauda < 5; cauda++) {
                float f = Math.max(0f, pulso * alvo - cauda * 0.012f);
                float[] c = cauda == 0 ? cor[3] : cor[1];
                acender(px, w, h, nx + dx * f, ny + dy * f, c, peso * 1.3f * (1f - cauda / 5f));
            }
            boolean aceso = hash01(i, (int) (tempo * 3f)) < 0.6f;
            int ix = Math.round(nx);
            int iy = Math.round(ny);
            float[] c = aceso ? cor[0] : cor[1];
            somar(px, w, h, ix, iy, c[0], c[1], c[2], peso);
            somar(px, w, h, ix - 1, iy, c[0], c[1], c[2], peso * 0.5f);
            somar(px, w, h, ix + 1, iy, c[0], c[1], c[2], peso * 0.5f);
            somar(px, w, h, ix, iy - 1, c[0], c[1], c[2], peso * 0.5f);
            somar(px, w, h, ix, iy + 1, c[0], c[1], c[2], peso * 0.5f);
        }
    }

    /** Falando: dois refletores varrendo o palco, o letreiro ON AIR e o espectro da voz no chão. */
    private void cenarioFalando(int[] px, int w, int h, float cx, float peso) {
        float chaoY = chao();
        for (int luz = 0; luz < 2; luz++) {
            float origemX = luz == 0 ? w * 0.10f : w * 0.90f;
            float destinoX = cx + (float) Math.sin(tempo * 0.9f + luz * 2.4f) * w * 0.14f;
            float forca = peso * 0.045f * (0.8f + 0.7f * nivel);
            for (int yy = 0; yy < chaoY; yy++) {
                float f = yy / chaoY;
                float centro = origemX + (destinoX - origemX) * f;
                int meia = 1 + Math.round(f * w * 0.035f);
                for (int dx = -meia; dx <= meia; dx++) {
                    float borda = 1f - Math.abs(dx) / (float) (meia + 1);
                    somar(px, w, h, Math.round(centro) + dx, yy, cor[3][0], cor[3][1], cor[3][2], forca * borda);
                }
            }
            for (int dx = -2; dx <= 2; dx++) {
                somar(px, w, h, Math.round(destinoX) + dx, (int) chaoY, cor[0][0], cor[0][1], cor[0][2], peso * 0.4f * (1f - Math.abs(dx) / 3f));
            }
        }
        int barras = w / 4;
        for (int i = 0; i < barras; i++) {
            float onda = 0.5f + 0.5f * (float) (Math.sin(tempo * 8.5f + i * 0.55f) * Math.sin(tempo * 4.3f + i * 0.21f));
            float envelope = (float) Math.exp(-sq((i - barras / 2f) / (barras * 0.32f)));
            float alto = 2f + (0.12f + 0.88f * nivel) * onda * (0.25f + 0.75f * envelope) * h * 0.2f;
            for (int k = 0; k < (int) alto; k++) {
                float f = k / alto;
                float[] c = f > 0.65f ? cor[3] : (f > 0.3f ? cor[0] : cor[1]);
                for (int d = 0; d < 2; d++) {
                    somar(px, w, h, i * 4 + 1 + d, h - 1 - k, c[0], c[1], c[2], peso * 0.5f);
                }
            }
        }
        boolean aceso = hash01(5, (int) (tempo * 2f)) > 0.08f;
        float[] vermelho = {255f, 40f, 60f};
        int sx = w - 30;
        int sy = 6;
        float k = peso * (aceso ? 0.9f : 0.2f);
        for (int dx = -2; dx < 26; dx++) {
            somar(px, w, h, sx + dx, sy - 2, vermelho[0], vermelho[1], vermelho[2], k * 0.7f);
            somar(px, w, h, sx + dx, sy + 7, vermelho[0], vermelho[1], vermelho[2], k * 0.7f);
        }
        for (int dy = -2; dy < 8; dy++) {
            somar(px, w, h, sx - 2, sy + dy, vermelho[0], vermelho[1], vermelho[2], k * 0.7f);
            somar(px, w, h, sx + 25, sy + dy, vermelho[0], vermelho[1], vermelho[2], k * 0.7f);
        }
        texto(px, w, h, "ON AIR", sx, sy, vermelho, k, 0);
    }

    /** Pesquisando: páginas da web voando pelo céu, radar girando no personagem e uma linha de varredura. */
    private void cenarioPesquisando(int[] px, int w, int h, float cx, float cy, float peso) {
        float hor = horizonte();
        for (int i = 0; i < 7; i++) {
            float cw = 22f + hash01(i, 11) * 16f;
            float ch = 15f + hash01(i, 12) * 8f;
            float velocidade = (7f + hash01(i, 13) * 24f) * (i % 2 == 0 ? 1f : -1f);
            float volta = w + cw * 2f;
            float cardX = ((hash01(i, 14) * volta + tempo * velocidade) % volta + volta) % volta - cw;
            float cardY = 6f + hash01(i, 15) * (hor * 0.8f - ch);
            float profundidade = 0.45f + 0.55f * hash01(i, 16);
            int x0 = Math.round(cardX);
            int y0 = Math.round(cardY);
            int iw = Math.round(cw);
            int ih = Math.round(ch);
            float k = peso * profundidade * 1.5f;
            for (int dx = 0; dx < iw; dx++) {
                somar(px, w, h, x0 + dx, y0, cor[0][0], cor[0][1], cor[0][2], k * 0.6f);
                somar(px, w, h, x0 + dx, y0 + ih, cor[0][0], cor[0][1], cor[0][2], k * 0.6f);
                somar(px, w, h, x0 + dx, y0 + 1, cor[1][0], cor[1][1], cor[1][2], k * 0.35f);
                somar(px, w, h, x0 + dx, y0 + 2, cor[1][0], cor[1][1], cor[1][2], k * 0.35f);
            }
            for (int dy = 0; dy <= ih; dy++) {
                somar(px, w, h, x0, y0 + dy, cor[0][0], cor[0][1], cor[0][2], k * 0.6f);
                somar(px, w, h, x0 + iw, y0 + dy, cor[0][0], cor[0][1], cor[0][2], k * 0.6f);
            }
            int lido = (int) ((tempo * 1.6f + i) % 3f);
            for (int linha = 0; linha < 3; linha++) {
                int comprimento = Math.round((iw - 6) * (0.45f + 0.5f * hash01(i * 3 + linha, 17)));
                float[] c = linha == lido ? cor[3] : cor[0];
                float kl = k * (linha == lido ? 0.8f : 0.3f);
                for (int dx = 0; dx < comprimento; dx++) {
                    somar(px, w, h, x0 + 3 + dx, y0 + 5 + linha * 3, c[0], c[1], c[2], kl);
                }
            }
        }
        // radar: um feixe que gira com cauda, saindo do personagem
        float giro = tempo * 2.6f;
        float alcance = h * 0.55f;
        for (int fatia = 0; fatia < 22; fatia++) {
            float ang = giro - fatia * 0.045f;
            float forca = peso * 0.32f * (1f - fatia / 22f);
            float ux = (float) Math.cos(ang);
            float uy = (float) Math.sin(ang) * 0.6f;
            for (float s = raio() * 1.4f; s < alcance; s += 1.5f) {
                acender(px, w, h, cx + ux * s, cy + uy * s, cor[1], forca * (1f - s / alcance));
            }
        }
        // linha de varredura que desce pela cena inteira
        float varre = ((tempo * 0.45f) % 1f) * (h + 16f) - 8f;
        for (int xx = 0; xx < w; xx++) {
            for (int rastro = 0; rastro < 9; rastro++) {
                somar(px, w, h, xx, Math.round(varre) - rastro, cor[0][0], cor[0][1], cor[0][2], peso * 0.28f * (1f - rastro / 9f));
            }
        }
        boolean cursor = ((int) (tempo * 2.5f) & 1) == 0;
        texto(px, w, h, cursor ? "QUERY>WWW_" : "QUERY>WWW", 6, 6, cor[0], peso * 0.9f, 0);
        texto(px, w, h, "HITS:" + String.format("%03d", (int) (tempo * 13f) % 1000), 6, 13, AMARELO, peso * 0.8f, 0);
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

        desenharFundo(pixels, w, h, cx, cy - pulo, r);
        desenharCenario(pixels, w, h, cx, cy);
        desenharRastro(pixels, w, h);
        desenharSombra(pixels, w, h, cx, cy + b, a);
        desenharBits(pixels, w, h);
        desenharEcos(pixels, w, h, a, b, inclinar);
        desenharFagulhas(pixels, w, h);
        desenharCorpo(pixels, w, h, cx, cy, a, b, inclinar, false, null, 1f);
        if (compDentro > 0.05f) {
            desenharCompanheiroDentro(pixels, w, h, cx, cy, a, b);
        }
        desenharRosto(pixels, w, h, cx, cy, a, b, inclinar);
        desenharAneis(pixels, w, h);
        posProcessar(pixels, w, h);
    }

    private void desenharFundo(int[] px, int w, int h, float cx, float cy, float r) {
        final float hor = horizonte();
        final float[] na = cor[0];
        final float[] nb = cor[1];
        final float cidade = 1f - 0.40f * cena[2] - 0.30f * cena[4] - 0.15f * cena[1];   // a cidade apaga quando ele se concentra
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
                if (yc < hor) {
                    vinheta *= cidade;
                }
                px[linha + pxi] = empacotar(rr * vinheta, gg * vinheta, bb * vinheta);
            }
        });
        // letreiros de néon: magenta, ciano ou amarelo, piscando de vez em quando como lâmpada velha
        for (float[] l : letreiros) {
            float[] c = l[4] == 0 ? nb : l[4] == 1 ? na : AMARELO;
            boolean falhando = hash01((int) l[5], (int) (t * 7f)) < 0.07f;
            float k = falhando ? 0.1f : 0.75f + 0.2f * (float) Math.sin(t * 2f + l[5]);
            for (int yy = (int) l[1]; yy < l[1] + l[3]; yy++) {
                for (int xx = (int) l[0]; xx < l[0] + l[2]; xx++) {
                    somar(px, w, h, xx, yy, c[0], c[1], c[2], k);
                    somar(px, w, h, xx - 1, yy, c[0], c[1], c[2], k * 0.15f);
                    somar(px, w, h, xx + 1, yy, c[0], c[1], c[2], k * 0.15f);
                }
            }
            // reflexo do letreiro no chão molhado
            int ry = Math.round(2 * hor - l[1] - l[3]);
            for (int yy = ry; yy < ry + l[3] * 2 && yy < h; yy += 2) {
                somar(px, w, h, (int) l[0], yy, c[0], c[1], c[2], k * 0.12f);
            }
        }
        // chuva inclinada
        for (float[] g : gotas) {
            float yy = (g[1] + tChuva * g[2]) % (h + 10f) - 5f;
            float xx = (g[0] - yy * 0.30f) % (w + 20f) - 10f;
            for (int k = 0; k < (int) g[3]; k++) {
                somar(px, w, h, Math.round(xx - k * 0.30f), Math.round(yy - k), 150f, 210f, 255f, 0.10f * (1f - k / g[3]));
            }
        }
        // estrelas que piscam e chuva de dados no céu
        for (int i = 0; i < estrelaX.length; i++) {
            float brilho = 0.25f + 0.25f * (float) Math.sin(t * 1.3f + estrelaFase[i]);
            somar(px, w, h, (int) estrelaX[i], (int) estrelaY[i], 200f, 200f, 255f, brilho);
        }
        for (int i = 0; i < chuvaX.length; i++) {
            float cabeca = (chuvaFase[i] + tDados * chuvaVelocidade[i]) % (hor + 30f);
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
                somar(px, w, h, gx, gy + 1, AMARELO[0], AMARELO[1], AMARELO[2], k * 0.5f);
                continue;
            }
            float idade = rIdade[i] / VIDA_DO_RASTRO;
            float k = (float) Math.pow(1f - idade, 1.5f);
            // rastro de falha digital: blocos que escorregam para os lados e mudam de cor conforme envelhecem
            int gx = Math.round(rX[i] / 2f) * 2;
            int gy = Math.round(rY[i] / 2f) * 2 + (int) (idade * 5f);
            int escorrega = Math.round((hash01(i, (int) (tempo * 12f)) - 0.5f) * 6f * idade);
            int largura = idade < 0.3f ? 3 : (hash01(i, 7) < 0.3f ? 4 : 1);
            float cr = cor[0][0] + (cor[1][0] - cor[0][0]) * idade;
            float cg = cor[0][1] + (cor[1][1] - cor[0][1]) * idade;
            float cb = cor[0][2] + (cor[1][2] - cor[0][2]) * idade;
            for (int dx = 0; dx < largura; dx++) {
                somar(px, w, h, gx + dx + escorrega, gy, cr, cg, cb, k * 0.85f);
            }
            if (idade < 0.3f) {
                somar(px, w, h, gx + escorrega, gy + 1, cr, cg, cb, k * 0.6f);
            }
            if (hash01(i, (int) (tempo * 20f)) < 0.05f) {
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

    /** Os bits são dados de verdade: um 0 ou um 1 de néon que troca de valor e pisca. */
    private void desenharBits(int[] px, int w, int h) {
        for (int i = 0; i < bits; i++) {
            float some = Math.min(1f, (VIDA_DO_BIT - bIdade[i]) / 2f);
            float pisca = 0.7f + 0.3f * (float) Math.sin(tempo * 9f + i * 1.7f);
            float k = some * pisca;
            int gx = Math.round(bX[i]) - 1;
            int gy = Math.round(bY[i]) - 2;
            float[] c = (i & 1) == 0 ? cor[0] : AMARELO;
            char digito = hash01(i, (int) (tempo * 3f + i)) < 0.5f ? '0' : '1';
            caractere(px, w, h, digito, gx, gy, c, k);
            for (int d = -2; d <= 4; d++) {
                somar(px, w, h, gx + d, gy + 6, c[0], c[1], c[2], k * 0.12f);
                somar(px, w, h, gx + d, gy - 2, c[0], c[1], c[2], k * 0.06f);
            }
        }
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

    private void desenharFagulhas(int[] px, int w, int h) {
        for (int i = 0; i < fagulhas; i++) {
            float k = 1f - fIdade[i] / 0.42f;
            float[] c = k > 0.6f ? cor[3] : (k > 0.3f ? cor[0] : cor[1]);
            somar(px, w, h, Math.round(fX[i]), Math.round(fY[i]), c[0], c[1], c[2], k * 0.9f);
        }
    }

    /**
     * O chassi: cabeça de drone blindada, angular, com queixo afilado. Preto fosco com placas, costuras onde corre luz
     * de dados, uma faixa de alerta, a faixa de varredura que corta a fatia 4D e borda de néon nítida.
     */
    private void desenharCorpo(int[] px, int w, int h, float cx, float cy, float a, float b, float inclinar,
                               boolean silhueta, float[] tinta, float opacidade) {
        int x0 = (int) Math.floor(cx - a * 1.6f - 6);
        int x1 = (int) Math.ceil(cx + a * 1.6f + 6);
        int y0 = (int) Math.floor(cy - b * 1.7f - 6);
        int y1 = (int) Math.ceil(cy + b * 1.35f + 6);
        float menor = Math.min(a, b);
        float[] na = cor[0];
        float[] nb = cor[1];
        float[] base = cor[2];
        float varredura = -1.1f + 2.2f * (float) (((tempo * (modo == PlasmaEngine.Modo.PENSANDO ? 0.9f : 0.35f)) % 1.4f) / 1.4f);
        for (int yy = Math.max(0, y0); yy <= Math.min(h - 1, y1); yy++) {
            for (int xx = Math.max(0, x0); xx <= Math.min(w - 1, x1); xx++) {
                float ly = yy + 0.5f - cy;
                float lx = xx + 0.5f - cx - inclinar * ly;
                float u = lx / a;
                float v = ly / b;
                float sdPx = chassi(u, v) * menor;
                float aleta = aletas(u, v) * menor;
                float pe = pe(u, v, a, b);
                float peca = Math.min(aleta, pe);
                if (peca < sdPx) {
                    if (peca < 0.5f && !silhueta) {
                        float cobre = Math.min(1f, 0.5f - peca);
                        boolean borda = peca > -1.1f;
                        float rr = borda ? na[0] : 10f;
                        float gg = borda ? na[1] : 9f;
                        float bb = borda ? na[2] : 16f;
                        // ponta das aletas: luz vermelha de aviso que pisca
                        if (aleta < pe && (v < -1.30f || Math.abs(u) > 1.30f) && ((int) (tempo * 2.5f) & 1) == 0) {
                            rr = 255f;
                            gg = 30f;
                            bb = 50f;
                        }
                        misturar(px, w, xx, yy, rr, gg, bb, cobre);
                    }
                    continue;
                }
                if (silhueta) {
                    if (sdPx < 0.5f) {
                        float cobre = Math.min(1f, 0.5f - sdPx);
                        float borda = sdPx > -1.6f ? 1f : 0.3f;
                        somar(px, w, h, xx, yy, tinta[0], tinta[1], tinta[2], cobre * borda * opacidade);
                    }
                    continue;
                }
                if (sdPx > 0.5f) {
                    float halo = (float) Math.exp(-sdPx / 2.2f) * (0.32f + 0.25f * nivel + 0.6f * flash);
                    float lado = Math.max(0f, Math.min(1f, 0.5f + 0.5f * (u - v)));
                    somar(px, w, h, xx, yy, na[0] + (nb[0] - na[0]) * lado, na[1] + (nb[1] - na[1]) * lado,
                            na[2] + (nb[2] - na[2]) * lado, halo);
                    continue;
                }
                float cobre = Math.min(1f, 0.5f - sdPx);
                // facetas: testa, faces laterais e queixo com tons duros (sem degradê redondo)
                float tom;
                if (v < -0.62f) {
                    tom = 1.25f;
                } else if (v > 0.55f) {
                    tom = 0.55f;
                } else if (Math.abs(u) > 0.70f - 0.2f * v) {
                    tom = u < 0 ? 0.95f : 0.62f;
                } else {
                    tom = 0.85f;
                }
                float limiar = (BAYER[(yy & 3) * 4 + (xx & 3)] + 0.5f) / 16f;
                tom += (limiar - 0.5f) * 0.12f;
                float rr = (8f + base[0] * 0.35f) * tom;
                float gg = (8f + base[1] * 0.35f) * tom;
                float bb = (12f + base[2] * 0.35f) * tom;
                // costuras das placas, com luz de dados correndo por elas
                float costura = costura(u, v);
                if (costura < 0.045f) {
                    float pulso = (float) ((tempo * (0.8f + nivel) + (u + v) * 0.9f) % 1.0);
                    if (pulso < 0) {
                        pulso += 1f;
                    }
                    float corre = pulso > 0.82f ? (pulso - 0.82f) / 0.18f : 0f;
                    rr = rr * 0.35f + na[0] * (0.18f + 0.9f * corre);
                    gg = gg * 0.35f + na[1] * (0.18f + 0.9f * corre);
                    bb = bb * 0.35f + na[2] * (0.18f + 0.9f * corre);
                }
                // trilhas de circuito na testa
                if (v < -0.62f && v > -0.95f && Math.abs(u) < 0.55f) {
                    int gx = (int) Math.floor((u + 1f) * a / 2f);
                    int gy = (int) Math.floor((v + 1f) * b / 2f);
                    if (hash01(gx, gy * 7 + 3) < 0.30f && ((xx + yy) & 1) == 0) {
                        float acende = 0.25f + 0.75f * Math.max(0f, (float) Math.sin(tempo * 3f + gx * 0.9f));
                        rr += nb[0] * 0.35f * acende;
                        gg += nb[1] * 0.35f * acende;
                        bb += nb[2] * 0.35f * acende;
                    }
                }
                // faixa de alerta amarela e preta na bochecha direita
                if (u > 0.30f && u < 0.66f && v > 0.18f && v < 0.36f) {
                    boolean amarelo = (((int) Math.floor((u * a + v * b) / 2.0f)) & 1) == 0;
                    if (amarelo) {
                        rr = 230f * tom;
                        gg = 190f * tom;
                        bb = 10f;
                    }
                }
                // a varredura: a fatia 4D sendo lida, uma linha de néon que atravessa o chassi
                float dv = Math.abs(v - varredura);
                if (dv < 0.05f) {
                    float k = (1f - dv / 0.05f) * 0.75f;
                    rr += nb[0] * k;
                    gg += nb[1] * k;
                    bb += nb[2] * k;
                }
                // reflexo duro no alto da testa
                if (v < -0.80f && v > -0.88f && u > -0.62f && u < -0.20f) {
                    rr += 90f;
                    gg += 95f;
                    bb += 110f;
                }
                rr += 255f * flash * 0.3f;
                gg += 255f * flash * 0.3f;
                bb += 255f * flash * 0.3f;
                if (sdPx > -1.2f) {
                    float lad = Math.max(0f, Math.min(1f, 0.5f + 0.6f * (u - v)));
                    rr = na[0] + (nb[0] - na[0]) * lad;
                    gg = na[1] + (nb[1] - na[1]) * lad;
                    bb = na[2] + (nb[2] - na[2]) * lad;
                }
                misturar(px, w, xx, yy, rr, gg, bb, cobre);
            }
        }
    }

    /** Distância (em raios, negativa dentro) até o chassi: octógono chanfrado com o queixo mais estreito. */
    private static float chassi(float u, float v) {
        float uu = Math.abs(u) * (v > 0f ? 1f + 0.42f * v : 1f);
        float vv = Math.abs(v);
        return Math.max(Math.max(uu, vv * 0.98f), (uu + vv) * 0.74f) - 1f;
    }

    /** As duas aletas em cima da cabeça, como chifres de antena (distância em raios). */
    private static float aletas(float u, float v) {
        float melhor = Float.MAX_VALUE;
        for (int lado = -1; lado <= 1; lado += 2) {
            // lâmina fina varrida para fora e para trás, mais uma antena reta curta no topo
            melhor = Math.min(melhor, triangulo(u * lado, v, 0.55f, -0.86f, 1.42f, -1.30f, 0.80f, -0.72f));
            melhor = Math.min(melhor, triangulo(u * lado, v, 0.16f, -0.96f, 0.22f, -1.38f, 0.26f, -0.94f));
        }
        return melhor;
    }

    private static float triangulo(float px, float py, float ax, float ay, float bx, float by, float qx, float qy) {
        float d1 = lado(px, py, ax, ay, bx, by);
        float d2 = lado(px, py, bx, by, qx, qy);
        float d3 = lado(px, py, qx, qy, ax, ay);
        return Math.max(d1, Math.max(d2, d3));
    }

    /** Distância com sinal até a reta AB (positivo à direita de A→B quando o triângulo é anti-horário). */
    private static float lado(float px, float py, float ax, float ay, float bx, float by) {
        float ex = bx - ax;
        float ey = by - ay;
        float n = (float) Math.sqrt(ex * ex + ey * ey);
        return ((px - ax) * ey - (py - ay) * ex) / n;
    }

    /** Distância até a costura mais próxima das placas (testa, queixo e as diagonais das faces). */
    private static float costura(float u, float v) {
        float testa = Math.abs(v + 0.62f);
        float queixo = v > 0.40f ? Math.abs(u) : 9f;
        float face = Math.abs(Math.abs(u) - (0.70f - 0.2f * v)) * 0.8f;
        float boca = v > 0.25f ? Math.abs(v - 0.55f) : 9f;
        return Math.min(Math.min(testa, queixo), Math.min(face, boca));
    }

    /** Distância (em pixels, negativa dentro) até um dos dois propulsores: blocos angulares sob o queixo. */
    /** Distância (em pixels, negativa dentro) até um dos dois bocais de propulsão: trapézios estreitos embaixo do queixo. */
    private float pe(float u, float v, float a, float b) {
        float melhor = Float.MAX_VALUE;
        for (int lado = -1; lado <= 1; lado += 2) {
            float altura = v - 1.02f;
            float largura = 0.13f - 0.06f * Math.max(0f, altura / 0.16f);   // afina para baixo
            float pu = Math.abs(u - lado * 0.30f) - largura;
            float pv = Math.abs(altura) - 0.16f;
            melhor = Math.min(melhor, Math.max(pu, pv) * Math.min(a, b));
        }
        return melhor;
    }

    /** A linha central do visor em V (bordas mais altas que o meio: o olhar fica bravo). */
    private static float linhaDoVisor(float u) {
        return -0.08f - 0.20f * Math.abs(u);
    }

    private void desenharRosto(int[] px, int w, int h, float cx, float cy, float a, float b, float inclinar) {
        // visor: fenda de vidro preto em V, com linhas de varredura
        float meia = 0.13f;
        for (int yy = (int) (cy - 0.45f * b) - 1; yy <= cy + 0.10f * b + 1; yy++) {
            for (int xx = (int) (cx - a) - 2; xx <= cx + a + 2; xx++) {
                if (xx < 0 || yy < 0 || xx >= w || yy >= h) {
                    continue;
                }
                float ly = yy + 0.5f - cy;
                float u = (xx + 0.5f - cx - inclinar * ly) / a;
                float v = ly / b;
                if (Math.abs(u) > 0.84f) {
                    continue;
                }
                float dv = Math.abs(v - linhaDoVisor(u)) / meia;
                float pontas = (Math.abs(u) - 0.70f) / 0.14f;
                float forma = Math.max(dv, pontas);
                if (forma >= 1f) {
                    continue;
                }
                float cobre = Math.min(1f, (1f - forma) * meia * b * 1.5f);
                float borda = forma > 0.72f ? 0.45f : 0f;
                float listra = (yy & 1) == 0 ? 6f : 0f;
                misturar(px, w, xx, yy, 2f + listra + cor[1][0] * borda, 2f + listra + cor[1][1] * borda, 5f + listra + cor[1][2] * borda, cobre);
            }
        }

        float[] olho = olhoQuente();
        Expressao e = expressao();
        // um olho só: um segmento de luz que corre pela fenda do visor, como um scanner
        float centro;
        float meiaLarguraDoOlho;
        float brilho = 1f;
        switch (e) {
            case ATENTO -> {
                centro = olharX * 0.15f;
                meiaLarguraDoOlho = 0.20f + 0.08f * nivel;
            }
            case CARREGANDO -> {
                centro = 0.60f * (float) Math.sin(tempo * 5.5f);
                meiaLarguraDoOlho = 0.10f;
            }
            case PESQUISANDO -> {
                // varre a fenda toda de um lado ao outro, rápido, como quem folheia páginas
                centro = 0.72f * (float) Math.sin(tempo * 9f);
                meiaLarguraDoOlho = 0.07f;
                brilho = 1.15f;
            }
            case FALANDO -> {
                centro = olharX * 0.25f;
                meiaLarguraDoOlho = 0.12f + 0.12f * nivel;
                brilho = 0.7f + 0.6f * nivel;
            }
            case ALVO -> {
                centro = Math.max(-0.55f, Math.min(0.55f, olharX * 0.6f));
                meiaLarguraDoOlho = 0.07f;
            }
            default -> {
                centro = Math.max(-0.6f, Math.min(0.6f, olharX * 0.55f + 0.22f * (float) Math.sin(tempo * 1.1f)));
                meiaLarguraDoOlho = 0.11f;
            }
        }
        float espessura = Math.max(0.02f, 0.10f * (1f - piscar));
        for (float u = -0.72f; u <= 0.72f; u += 0.5f / a) {
            float d = Math.abs(u - centro);
            float nucleo = Math.max(0f, 1f - d / meiaLarguraDoOlho);
            // rastro do scanner: brilho fraco ao longo da fenda, mais forte perto do olho
            float rastro = e == Expressao.CARREGANDO || e == Expressao.PESQUISANDO || e == Expressao.NORMAL ? 0.12f * Math.max(0f, 1f - d / 0.6f) : 0.05f;
            float k = (nucleo > 0f ? (float) Math.pow(nucleo, 0.6f) : 0f) * brilho + rastro;
            if (k <= 0.01f) {
                continue;
            }
            float vc = linhaDoVisor(u);
            int xx = Math.round(cx + u * a - inclinar * vc * b);
            int yc = Math.round(cy + vc * b + olharY * b * 0.03f);
            int meiaAltura = Math.max(0, Math.round(espessura * b / 2f));
            for (int dy = -meiaAltura; dy <= meiaAltura; dy++) {
                somar(px, w, h, xx, yc + dy, olho[0], olho[1], olho[2], k);
            }
            if (nucleo > 0.6f) {
                somar(px, w, h, xx, yc, 255f, 255f, 255f, (nucleo - 0.6f) * 2f * brilho);   // miolo branco quente
            }
            somar(px, w, h, xx, yc - meiaAltura - 1, olho[0], olho[1], olho[2], 0.3f * k);
            somar(px, w, h, xx, yc + meiaAltura + 1, olho[0], olho[1], olho[2], 0.3f * k);
        }
        if (e == Expressao.ALVO) {
            // travou no alvo: uma mira em cruz sobre o olho, tremendo
            float vc = linhaDoVisor(centro);
            int ox = Math.round(cx + centro * a - inclinar * vc * b) + (hash01(1, (int) (tempo * 30f)) < 0.3f ? 1 : 0);
            int oy = Math.round(cy + vc * b);
            int braco = Math.max(4, Math.round(a * 0.30f));
            for (int k = 2; k <= braco; k++) {
                somar(px, w, h, ox - k, oy, 255f, 255f, 255f, 0.9f);
                somar(px, w, h, ox + k, oy, 255f, 255f, 255f, 0.9f);
                somar(px, w, h, ox, oy - k, olho[0], olho[1], olho[2], 0.9f);
                somar(px, w, h, ox, oy + k, olho[0], olho[1], olho[2], 0.9f);
            }
        }

        // boca de vocoder: uma linha serrilhada que vira onda com a voz
        int[] alturas = boca();
        float bocaY = cy + b * 0.40f;
        int meiaLargura = Math.max(4, Math.round(a * 0.34f));
        int bx = Math.round(cx - inclinar * b * 0.40f);
        for (int dx = -meiaLargura; dx <= meiaLargura; dx++) {
            float t = (dx + meiaLargura) / (float) (2 * meiaLargura) * (BARRAS_DA_BOCA - 1);
            int i0 = Math.min(BARRAS_DA_BOCA - 2, (int) t);
            float amp = alturas[i0] + (alturas[i0 + 1] - alturas[i0]) * (t - i0);
            float dente = ((dx & 1) == 0 ? 1f : -1f);
            int topo;
            int fundo;
            {
                float pico = (amp - 1f) * 0.5f;
                int deslocamento = Math.round(dente * pico);
                topo = Math.round(bocaY) + Math.min(0, deslocamento);
                fundo = Math.round(bocaY) + Math.max(0, deslocamento);
                if (modo == PlasmaEngine.Modo.OCIOSO && hash01(dx, (int) (tempo * 6f)) < 0.04f) {
                    topo -= 1;   // falha de sinal: um dente que pula
                }
            }
            float absorvendo = tempo < comendoAte ? 1f : 0f;   // ao absorver um bit, o vocoder pisca em branco
            float k = absorvendo > 0f ? 1.4f : modo == PlasmaEngine.Modo.PENSANDO
                    ? 0.25f + 0.9f * Math.max(0f, 1f - Math.abs(dx - (float) Math.sin(tempo * 4f) * meiaLargura) / 2.5f)
                    : 0.95f;
            for (int yy = topo; yy <= fundo; yy++) {
                somar(px, w, h, bx + dx, yy, olho[0], olho[1], olho[2], k);
            }
            somar(px, w, h, bx + dx, topo - 1, cor[1][0], cor[1][1], cor[1][2], 0.18f * k);
            somar(px, w, h, bx + dx, fundo + 1, cor[1][0], cor[1][1], cor[1][2], 0.18f * k);
        }

        // ouvindo: ondas de captação entrando pelos lados, mais fortes com a voz
        if (modo == PlasmaEngine.Modo.OUVINDO) {
            for (int lado = -1; lado <= 1; lado += 2) {
                for (int onda = 0; onda < 3; onda++) {
                    float fase = (tempo * 1.6f + onda / 3f) % 1f;
                    float raio = a * (1.15f + 0.55f * (1f - fase));
                    float forca = (0.25f + 0.75f * nivel) * fase;
                    for (float ang = -0.5f; ang <= 0.5f; ang += 0.12f) {
                        float qx = cx + lado * (float) Math.cos(ang) * raio;
                        float qy = cy - 0.15f * b + (float) Math.sin(ang) * raio;
                        acender(px, w, h, qx, qy, cor[0], forca * 0.8f);
                        acender(px, w, h, qx + lado, qy, cor[0], forca * 0.5f);
                    }
                }
            }
        }
        desenharHud(px, w, h, cx, cy, a, b);
    }

    /** A cor dos olhos e da boca: o LED do estado puxado para o néon quente (vermelho, rosa, âmbar). */
    private float[] olhoQuente() {
        return new float[]{Math.min(255f, cor[1][0] * 0.55f + cor[3][0] * 0.5f), Math.min(255f, cor[1][1] * 0.55f + cor[3][1] * 0.35f),
                Math.min(255f, cor[1][2] * 0.55f + cor[3][2] * 0.4f)};
    }

    // --- HUD: textos em pixel e mira em volta do personagem ------------------------------------------------------

    private static final String[] NOMES_DO_ESTADO = {"IDLE", "LISTEN", "THINK", "TX", "SEARCH"};

    private void desenharHud(int[] px, int w, int h, float cx, float cy, float a, float b) {
        float[] na = cor[0];
        float[] nb = cor[1];
        boolean esquerda = false;
        int hx = esquerda ? Math.round(cx - a * 1.55f) - 32 : Math.round(cx + a * 1.55f);
        int hy = Math.round(cy - b * 1.15f);
        boolean falha = glitch > 0f && hash01((int) (tempo * 40f), 9) < 0.5f;
        texto(px, w, h, "JARVIS", hx, hy, na, 0.9f, falha ? 1 : 0);
        String estado = "[" + (tempo < travadoAte ? "LOCK" : NOMES_DO_ESTADO[indiceDaCena()]) + "]";
        texto(px, w, h, estado, hx, hy + 7, nb, 0.85f + 0.15f * (float) Math.sin(tempo * 6f), 0);
        texto(px, w, h, "DATA:" + String.format("%03d", bitsComidos % 1000), hx, hy + 14, AMARELO, 0.7f, 0);
        // um fio ligando o rótulo ao chassi
        for (int k = 0; k < 6; k++) {
            somar(px, w, h, esquerda ? hx + 30 + k : hx - 2 - k, hy + 2 + k, na[0], na[1], na[2], 0.35f);
        }
        if (modo == PlasmaEngine.Modo.OUVINDO || modo == PlasmaEngine.Modo.FALANDO || tempo < travadoAte) {
            // mira: quatro cantos que respiram em volta da cabeça
            float folga = 1.35f + 0.06f * (float) Math.sin(tempo * 5f);
            int ex = Math.round(a * folga);
            int ey = Math.round(b * folga);
            int perna = Math.max(3, Math.round(a * 0.3f));
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sy = -1; sy <= 1; sy += 2) {
                    int qx = Math.round(cx) + sx * ex;
                    int qy = Math.round(cy) + sy * ey;
                    for (int k = 0; k < perna; k++) {
                        somar(px, w, h, qx - sx * k, qy, nb[0], nb[1], nb[2], 0.7f);
                        somar(px, w, h, qx, qy - sy * k, nb[0], nb[1], nb[2], 0.7f);
                    }
                }
            }
        }
    }

    private static final float[] AMARELO = {250f, 210f, 20f};

    /** Fonte de 3x5 pixels: cada caractere são 5 linhas de 3 bits (o da esquerda é o bit mais alto). */
    private static final Map<Character, int[]> FONTE = new HashMap<>();

    static {
        String[] def = {
                "A010101111101101", "B110101110101110", "C011100100100011", "D110101101101110", "E111100110100111",
                "F111100110100100", "G011100101101011", "H101101111101101", "I111010010010111", "J001001001101010",
                "K101101110101101", "L100100100100111", "M101111111101101", "N110101101101101", "O010101101101010",
                "P110101110100100", "Q010101101110011", "R110101110101101", "S011100010001110", "T111010010010010",
                "U101101101101111", "V101101101101010", "W101101111111101", "X101101010101101", "Y101101010010010",
                "Z111001010100111", "0111101101101111", "1010110010010111", "2110001010100111", "3110001010001110",
                "4101101111001001", "5111100110001110", "6011100111101111", "7111001010010010", "8111101111101111",
                "9111101111001110", ":000010000010000", ".000000000000010", "/001001010100100", "-000000111000000",
                "[110100100100110", "]011001001001011", ">100010001010100", "_000000000000111"};
        for (String d : def) {
            int[] linhas = new int[5];
            for (int i = 0; i < 5; i++) {
                linhas[i] = Integer.parseInt(d.substring(1 + i * 3, 4 + i * 3), 2);
            }
            FONTE.put(d.charAt(0), linhas);
        }
    }

    private static void texto(int[] px, int w, int h, String t, int x, int y, float[] c, float k, int deslocamento) {
        for (int i = 0; i < t.length(); i++) {
            caractere(px, w, h, t.charAt(i), x + i * 4 + (i % 2 == 0 ? deslocamento : 0), y, c, k);
        }
    }

    private static void caractere(int[] px, int w, int h, char ch, int x, int y, float[] c, float k) {
        int[] linhas = FONTE.get(Character.toUpperCase(ch));
        if (linhas == null) {
            return;
        }
        for (int ly = 0; ly < 5; ly++) {
            for (int lx = 0; lx < 3; lx++) {
                if ((linhas[ly] >> (2 - lx) & 1) != 0) {
                    somar(px, w, h, x + lx, y + ly, c[0], c[1], c[2], k);
                }
            }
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
