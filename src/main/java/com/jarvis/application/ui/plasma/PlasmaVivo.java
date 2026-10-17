package com.jarvis.application.ui.plasma;

import java.util.stream.IntStream;

/**
 * O "ser vivo" que flutua no escuro: uma massa de energia sem forma definida que muda o tempo todo,
 * como uma fatia de algo de quatro dimensões. O campo de densidade nasce de várias dobras do espaço
 * (cada uma girando de um jeito, com uma "quarta coordenada" que oscila devagar), o contorno da massa
 * é irregular e se deforma sozinho, e uma luz que gira desenha luz e sombra nas dobras. Em volta, o
 * preto. Cada estado (ocioso, ouvindo, pensando, falando) mantém a sua cor, mas muda a intensidade e
 * o gradiente. A voz e os cliques soltam respingos: anéis de energia que atravessam a massa.
 *
 * <p>Java puro, sem JavaFX (testável, e gera quadros sem janela). A imagem é opaca (ARGB com alfa
 * 255) e cobre o quadro inteiro; as coordenadas do cursor vão de -1 a 1 em cada eixo da tela.
 * Não é thread-safe: use sempre da mesma thread.
 */
public final class PlasmaVivo {

    private static final int MAX_RESPINGOS = 7;
    private static final int DOBRAS = 4;
    private static final float DOIS_PI = (float) (Math.PI * 2);

    private static final int TAM_TABELA = 4096;
    private static final float[] SENO = new float[TAM_TABELA];

    static {
        for (int i = 0; i < TAM_TABELA; i++) {
            SENO[i] = (float) Math.sin(i * Math.PI * 2 / TAM_TABELA);
        }
    }

    private static float sen(float x) {
        return SENO[(int) (x * (TAM_TABELA / DOIS_PI)) & (TAM_TABELA - 1)];
    }

    private static float cos(float x) {
        return sen(x + DOIS_PI / 4);
    }

    /** Ângulo (-π..π) sem usar atan2 (erro de ~0,07 rad, de sobra para desenhar contornos). */
    private static float angulo(float y, float x) {
        float ay = Math.abs(y) + 1e-6f;
        float r;
        float a;
        if (x >= 0) {
            r = (x - ay) / (x + ay);
            a = 0.1963f * r * r * r - 0.9817f * r + (float) (Math.PI / 4);
        } else {
            r = (x + ay) / (ay - x);
            a = 0.1963f * r * r * r - 0.9817f * r + (float) (3 * Math.PI / 4);
        }
        return y < 0 ? -a : a;
    }

    // Por modo (mesma ordem de PlasmaEngine.Modo): ritmo, agitação das dobras, intensidade e gradiente (gama < 1 = mais claro)
    private static final float[] VELOCIDADE = {0.50f, 0.85f, 1.7f, 1.05f};
    private static final float[] AGITACAO = {0.30f, 0.38f, 0.72f, 0.46f};
    private static final float[] INTENSIDADE = {0.92f, 1.00f, 1.10f, 1.18f};
    private static final float[] GAMA = {1.30f, 1.05f, 0.95f, 0.85f};

    // Buraco negro por modo: raio do horizonte, atraso do tempo perto dele (em radianos de fase) e giro do espaço
    private static final float[] HORIZONTE = {0.125f, 0.145f, 0.185f, 0.140f};
    private static final float[] ATRASO = {5.0f, 6.5f, 10.0f, 6.0f};
    private static final float[] GIRO = {1.1f, 1.5f, 2.6f, 1.7f};

    // Paletas: sombra, médio, claro, brilho (RGB 0..255). A cor de cada modo é a mesma; só a intensidade e o gradiente variam.
    private static final float[][][] PALETAS = {
            {{1, 3, 12}, {8, 62, 175}, {40, 185, 255}, {215, 246, 255}},      // OCIOSO: azul profundo e ciano
            {{0, 8, 8}, {0, 120, 98}, {40, 232, 165}, {218, 255, 236}},       // OUVINDO: verde-água
            {{7, 1, 16}, {100, 32, 190}, {215, 80, 245}, {255, 208, 255}},    // PENSANDO: violeta
            {{14, 4, 0}, {195, 88, 6}, {255, 180, 48}, {255, 247, 208}}       // FALANDO: âmbar
    };

    private int largura;
    private int altura;
    private float[] campo = new float[0];
    private final float[][] paletaAtual = new float[4][3];
    private final int[] tabelaDeCores = new int[256 * 3];

    private PlasmaEngine.Modo modo = PlasmaEngine.Modo.OCIOSO;
    private float tempo;
    private float fase;
    private float nivelAlvo;
    private float nivel;
    private float velocidadeAtual = VELOCIDADE[0];
    private float agitacaoAtual = AGITACAO[0];
    private float intensidadeAtual = INTENSIDADE[0];
    private float gamaAtual = GAMA[0];
    private float horizonteAtual = HORIZONTE[0];
    private float atrasoAtual = ATRASO[0];
    private float giroAtual = GIRO[0];
    private float cursorAlvoX;
    private float cursorAlvoY;
    private float cursorX;
    private float cursorY;
    private float presencaAlvo;
    private float presenca;
    private float tempoDesdeRespingo = 10f;

    private final float[] rX = new float[MAX_RESPINGOS];
    private final float[] rY = new float[MAX_RESPINGOS];
    private final float[] rIdade = new float[MAX_RESPINGOS];
    private final float[] rForca = new float[MAX_RESPINGOS];
    private int respingos;

    public PlasmaVivo(int largura, int altura) {
        redimensionar(largura, altura);
        for (int i = 0; i < 4; i++) {
            System.arraycopy(PALETAS[0][i], 0, paletaAtual[i], 0, 3);
        }
        reconstruirTabelaDeCores();
    }

    /** Muda a resolução interna do quadro (a janela foi redimensionada); a simulação continua. */
    public void redimensionar(int novaLargura, int novaAltura) {
        if (novaLargura < 16 || novaAltura < 16) {
            throw new IllegalArgumentException("O plasma precisa de pelo menos 16x16 pixels.");
        }
        this.largura = novaLargura;
        this.altura = novaAltura;
        this.campo = new float[novaLargura * novaAltura];
    }

    public int largura() {
        return largura;
    }

    public int altura() {
        return altura;
    }

    public void definirModo(PlasmaEngine.Modo novo) {
        this.modo = novo;
    }

    /** Volume da voz (microfone ou fala do Jarvis), de 0 a 1. */
    public void definirNivel(double nivelDeVoz) {
        this.nivelAlvo = (float) Math.max(0, Math.min(1, nivelDeVoz));
    }

    /** Cursor na tela: -1 (esquerda/topo) a 1 (direita/base). */
    public void definirCursor(double nx, double ny) {
        this.cursorAlvoX = (float) nx;
        this.cursorAlvoY = (float) ny;
        this.presencaAlvo = 1f;
    }

    public void cursorSaiu() {
        this.presencaAlvo = 0f;
    }

    /** Clique: um respingo nasce no ponto clicado. */
    public void pulso(double nx, double ny) {
        novoRespingo((float) nx * aspecto(), (float) ny, 1.0f);
    }

    public double nivelSuave() {
        return nivel;
    }

    /** Quantos respingos estão no ar agora (para testes). */
    public int respingosAtivos() {
        return respingos;
    }

    private float aspecto() {
        return largura / (float) altura;
    }

    private void novoRespingo(float x, float y, float forca) {
        if (respingos == MAX_RESPINGOS) {
            System.arraycopy(rX, 1, rX, 0, MAX_RESPINGOS - 1);
            System.arraycopy(rY, 1, rY, 0, MAX_RESPINGOS - 1);
            System.arraycopy(rIdade, 1, rIdade, 0, MAX_RESPINGOS - 1);
            System.arraycopy(rForca, 1, rForca, 0, MAX_RESPINGOS - 1);
            respingos--;
        }
        rX[respingos] = x;
        rY[respingos] = y;
        rIdade[respingos] = 0f;
        rForca[respingos] = forca;
        respingos++;
    }

    /** Centro da massa: flutua devagar pelo espaço e é levemente atraído pelo cursor. */
    private float coracaoX() {
        return aspecto() * (0.20f * sen(fase * 0.31f) + 0.10f * sen(fase * 0.13f + 1f) + 0.12f * cursorX * presenca);
    }

    private float coracaoY() {
        return 0.14f * cos(fase * 0.23f) + 0.08f * sen(fase * 0.41f) + 0.10f * cursorY * presenca;
    }

    /** Posição do buraco negro: gira devagar em volta do coração da massa e às vezes passa por cima dela. */
    private float buracoX() {
        return coracaoX() + aspecto() * 0.34f * cos(fase * 0.058f + 0.4f);
    }

    private float buracoY() {
        return coracaoY() + 0.30f * sen(fase * 0.075f + 1.1f);
    }

    /** Centro do buraco negro, em pixels do quadro (para testes e para quem quiser desenhar algo em volta). */
    public int[] pixelDoBuraco() {
        float px = (buracoX() / aspecto() + 1f) / 2f * largura;
        float py = (buracoY() + 1f) / 2f * altura;
        return new int[]{Math.round(px), Math.round(py)};
    }

    /** Raio do horizonte de eventos (em unidades de tela, -1 a 1 na altura); cresce um pouco com a voz. */
    public float raioDoHorizonte() {
        return horizonteAtual * (1f + 0.22f * nivel);
    }

    public void avancar(double dtSegundos) {
        float dt = (float) Math.max(0, Math.min(0.25, dtSegundos));
        tempo += dt;
        tempoDesdeRespingo += dt;

        float taxa = nivelAlvo > nivel ? 18f : 4.5f;
        float antes = nivel;
        nivel += (nivelAlvo - nivel) * Math.min(1f, dt * taxa);

        float suave = Math.min(1f, dt * 2.2f);
        int m = modo.ordinal();
        velocidadeAtual += (VELOCIDADE[m] - velocidadeAtual) * suave;
        agitacaoAtual += (AGITACAO[m] - agitacaoAtual) * suave;
        intensidadeAtual += (INTENSIDADE[m] - intensidadeAtual) * suave;
        gamaAtual += (GAMA[m] - gamaAtual) * suave;
        horizonteAtual += (HORIZONTE[m] - horizonteAtual) * suave;
        atrasoAtual += (ATRASO[m] - atrasoAtual) * suave;
        giroAtual += (GIRO[m] - giroAtual) * suave;
        fase += dt * (velocidadeAtual + 1.8f * nivel);

        float segue = Math.min(1f, dt * 6f);
        cursorX += (cursorAlvoX - cursorX) * segue;
        cursorY += (cursorAlvoY - cursorY) * segue;
        presenca += (presencaAlvo - presenca) * Math.min(1f, dt * 4f);

        // Uma sílaba mais forte (o nível dá um salto) estoura um respingo no centro da massa
        if (nivelAlvo - antes > 0.18f && nivelAlvo > 0.3f && tempoDesdeRespingo > 0.16f) {
            novoRespingo(coracaoX(), coracaoY(), 0.55f + 0.6f * nivelAlvo);
            tempoDesdeRespingo = 0f;
        }

        boolean mudou = false;
        float[][] alvo = PALETAS[m];
        float passo = Math.min(1f, dt * 3.5f);
        for (int i = 0; i < 4; i++) {
            for (int c = 0; c < 3; c++) {
                float a = paletaAtual[i][c];
                float d = a + (alvo[i][c] - a) * passo;
                if (Math.abs(d - a) > 0.001f) {
                    mudou = true;
                }
                paletaAtual[i][c] = d;
            }
        }
        if (mudou) {
            reconstruirTabelaDeCores();
        }

        int vivos = 0;
        for (int i = 0; i < respingos; i++) {
            rIdade[i] += dt;
            if (rIdade[i] < 2.8f) {
                rX[vivos] = rX[i];
                rY[vivos] = rY[i];
                rIdade[vivos] = rIdade[i];
                rForca[vivos] = rForca[i];
                vivos++;
            }
        }
        respingos = vivos;
    }

    /** Desenha o quadro. {@code pixels} deve ter {@code largura * altura} posições. */
    public void renderizar(int[] pixels) {
        final int w = largura;
        final int h = altura;
        if (pixels.length < w * h) {
            throw new IllegalArgumentException("Vetor de pixels pequeno demais.");
        }
        final float asp = aspecto();
        final float cx = coracaoX();
        final float cy = coracaoY();
        final float f = fase;
        final float niv = nivel;
        final float agit = agitacaoAtual + 0.9f * niv;
        final float curX = cursorX * asp;
        final float curY = cursorY;
        final float pres = presenca;
        final float respiracao = 1f + 0.12f * sen(f * 1.1f) + 0.22f * niv;
        final float quarta = 1.4f * sen(f * 0.21f) + 0.8f * sen(f * 0.13f + 2f);   // a "quarta coordenada" da fatia
        final float bx = buracoX();
        final float by = buracoY();
        final float horiz = raioDoHorizonte();
        final float horiz2 = horiz * horiz;
        final float giro = giroAtual;
        final float atraso = atrasoAtual + 2.2f * sen(f * 0.19f);
        final int nResp = respingos;
        final float[] rx = rX.clone();
        final float[] ry = rY.clone();
        final float[] ri = rIdade.clone();
        final float[] rf = rForca.clone();
        final float[] campoLocal = campo;

        // Rotação de cada dobra (muda devagar: a massa nunca repete a mesma forma)
        final float[] rc = new float[DOBRAS];
        final float[] rs = new float[DOBRAS];
        for (int i = 0; i < DOBRAS; i++) {
            float th = f * (0.11f + 0.05f * i) + i * 1.7f + 0.6f * sen(f * 0.17f + i);
            rc[i] = cos(th);
            rs[i] = sen(th);
        }

        // Passada 1: densidade da massa em cada ponto
        IntStream.range(0, h).parallel().forEach(py -> {
            final float wy = ((py + 0.5f) / h * 2f - 1f);
            final int linha = py * w;
            for (int px = 0; px < w; px++) {
                final float wx = ((px + 0.5f) / w * 2f - 1f) * asp;
                // Buraco negro: a luz faz a curva (o ponto visto vem de mais perto do centro), o espaço gira e o tempo atrasa
                float bxo = wx - bx;
                float byo = wy - by;
                float r2 = bxo * bxo + byo * byo + 1e-5f;
                float rb = (float) Math.sqrt(r2);
                float lente = 1f - horiz2 / (r2 + 0.004f);
                lente = lente < -0.6f ? -0.6f : lente;
                float proximo = horiz / (rb + 0.05f);                      // 1 no horizonte, tende a 0 longe
                float torcao = giro * (float) Math.pow(proximo, 1.25f) * (1f + 0.6f * sen(f * 0.37f)) + 0.35f * proximo * sen(f * 0.21f);
                float ct = cos(torcao);
                float st = sen(torcao);
                float lx0 = (bxo * ct - byo * st) * lente;
                float ly0 = (bxo * st + byo * ct) * lente;
                float sx = bx + lx0;                                   // onde esse pixel realmente olha, depois de curvar
                float sy = by + ly0;
                float dilatacao = proximo > 1f ? 1f : proximo;
                float fl = f - atraso * dilatacao * dilatacao;         // tempo atrasado: perto do horizonte vê-se o passado

                float x = sx * 1.15f;
                float y = sy * 1.15f;

                // O cursor puxa o campo para perto dele
                float gx = curX - wx;
                float gy = curY - wy;
                float puxao = pres * 0.28f / (1f + (gx * gx + gy * gy) * 3f);
                x += gx * puxao;
                y += gy * puxao;

                // Respingos: anéis de energia que deformam o campo e acendem a borda da onda
                float brilhoDeRespingo = 0f;
                for (int k = 0; k < nResp; k++) {
                    float ox = wx - rx[k];
                    float oy = wy - ry[k];
                    float d = (float) Math.sqrt(ox * ox + oy * oy) + 1e-4f;
                    float dist = d - ri[k] * 1.5f;
                    float anel = (float) Math.exp(-Math.abs(dist) * 5.5f - ri[k] * 0.9f) * rf[k];
                    float empurrao = anel * 0.22f * sen(dist * 13f);
                    x += ox / d * empurrao;
                    y += oy / d * empurrao;
                    brilhoDeRespingo += anel;
                }

                // Dobra o espaço várias vezes, girando entre uma dobra e outra
                float a = 0.60f + 0.55f * agit;
                for (int i = 0; i < DOBRAS; i++) {
                    float gx2 = x * rc[i] - y * rs[i];
                    float gy2 = x * rs[i] + y * rc[i];
                    x = gx2 + a * sen(gy2 * (1.4f + 0.8f * i) + fl * (0.50f + 0.17f * i) + i * 1.3f + quarta);
                    y = gy2 + a * sen(gx2 * (1.6f + 0.7f * i) - fl * (0.40f + 0.13f * i) + i * 2.1f - quarta);
                    a *= 0.72f;
                }

                float dx = sx - cx;
                float dy = sy - cy;

                // Contorno irregular que se deforma sozinho: a massa não tem formato definido
                float ang = angulo(dy, dx);
                float ex = dx / (asp * 0.80f);
                float ey = dy / 0.82f;
                float rho = (float) Math.sqrt(ex * ex + ey * ey);
                float forca = rho * 3f > 1f ? 1f : rho * 3f;   // perto do centro o contorno não importa (evita um "furo" no ponto)
                float modulacao = 1f + forca * (0.22f * sen(3f * ang + f * 0.50f) + 0.15f * sen(5f * ang - f * 0.80f + 1.7f)
                        + 0.10f * sen(2f * ang + f * 0.30f + quarta) + 0.08f * sen(7f * ang + f * 1.1f));
                float rr = rho / (modulacao * respiracao) + 0.16f * sen(x * 1.9f + y * 1.4f + f * 0.6f);
                float envelope = 1f - rr;
                envelope = envelope < 0f ? 0f : (envelope > 1f ? 1f : envelope);
                envelope = envelope * envelope * (3f - 2f * envelope);

                // Padrão interno: fios de energia sobre uma névoa mais suave
                float soma = (sen(x * 2.6f + fl * 0.7f) + sen(y * 3.1f - fl * 0.55f)
                        + sen((x + y) * 2.0f + fl * 0.4f) + sen(rho * 5.0f - fl * 1.2f - 2f * niv)) * 0.25f;
                float veia = 1f - Math.abs(soma);
                veia = veia * veia * veia;
                float nevoa = 0.5f + 0.5f * soma;
                float padrao = 0.30f * nevoa + 0.70f * veia;

                // Densidade: a massa, um núcleo mais denso que respira, as ondas de voz e uma sombra tênue ao redor
                float nucleo = (float) Math.exp(-(rho * rho) * 3.2f / respiracao);
                float d = envelope * (0.22f + 0.95f * padrao) + 0.40f * nucleo * (0.5f + 0.5f * padrao)
                        + 0.30f * brilhoDeRespingo * (0.4f + envelope) + 0.05f * veia * (1f - envelope) * (1f - envelope);

                // Anel de fótons (a luz que dá a volta), disco de acreção girando (mais claro de um lado) e o horizonte: preto absoluto
                float angB = angulo(byo, bxo);
                float foton = (float) Math.exp(-Math.abs(rb - horiz * 1.22f) * (95f / (horiz * 8f)));
                float disco = (float) Math.exp(-((rb - horiz * 2.1f) * (rb - horiz * 2.1f)) / (horiz2 * 0.9f))
                        * (0.45f + 0.55f * sen(3f * angB - f * 2.4f + 5f * proximo))
                        * (0.70f + 0.30f * cos(angB - 0.7f));
                d += 0.95f * foton + 0.55f * disco * (0.5f + padrao);
                float borda = (rb - horiz * 0.97f) / (horiz * 0.10f);
                borda = borda < 0f ? 0f : (borda > 1f ? 1f : borda);
                d *= borda * borda * (3f - 2f * borda);
                campoLocal[linha + px] = d;
            }
        });

        // Passada 2: luz e sombra a partir do relevo da densidade
        final float luzX = 0.75f * cos(f * 0.19f) + 0.55f * cursorX * pres;
        final float luzY = 0.75f * sen(f * 0.23f) + 0.55f * cursorY * pres;
        final float luzZ = 0.62f;
        final float tamanhoLuz = (float) Math.sqrt(luzX * luzX + luzY * luzY + luzZ * luzZ);
        final float lx = luzX / tamanhoLuz;
        final float ly = luzY / tamanhoLuz;
        final float lz = luzZ / tamanhoLuz;
        final float relevo = 3.4f * h / 252f;
        final float intensidade = intensidadeAtual + 0.22f * niv;
        final float gama = gamaAtual - 0.08f * niv;
        final float cBriR = paletaAtual[3][0], cBriG = paletaAtual[3][1], cBriB = paletaAtual[3][2];
        final int[] cores = tabelaDeCores;

        IntStream.range(0, h).parallel().forEach(py -> {
            final int acima = Math.max(0, py - 1) * w;
            final int abaixo = Math.min(h - 1, py + 1) * w;
            final int linha = py * w;
            final float wy = ((py + 0.5f) / h * 2f - 1f);
            for (int px = 0; px < w; px++) {
                float d = campoLocal[linha + px];
                float hx = campoLocal[linha + Math.min(w - 1, px + 1)] - campoLocal[linha + Math.max(0, px - 1)];
                float hy = campoLocal[abaixo + px] - campoLocal[acima + px];
                float nx = -hx * relevo;
                float ny = -hy * relevo;
                float tamanho = (float) Math.sqrt(nx * nx + ny * ny + 1f);
                float difusa = (nx * lx + ny * ly + lz) / tamanho;
                float plano = lz;                                    // luz sobre uma superfície sem relevo
                float luz = 0.55f + 1.7f * (difusa - plano);          // acima = iluminado, abaixo = sombra
                luz = luz < 0.12f ? 0.12f : (luz > 1.9f ? 1.9f : luz);

                float v = d * luz * intensidade;
                v = v < 0f ? 0f : (v > 1.4f ? 1.4f : v);
                float vg = (float) Math.pow(v > 1f ? 1f : v, gama);
                int indice = (int) (vg * 255f) * 3;
                float r = cores[indice];
                float g = cores[indice + 1];
                float b = cores[indice + 2];

                // Brilho nas cristas voltadas para a luz e no excesso de densidade
                float cristaBrilho = difusa > plano ? (difusa - plano) * d * (0.5f + 1.1f * niv) : 0f;
                float excesso = v > 1f ? v - 1f : 0f;
                float realce = cristaBrilho * 1.2f + excesso * 0.8f;
                r += cBriR * realce;
                g += cBriG * realce;
                b += cBriB * realce;

                // Escurecimento suave nas bordas da tela: o espaço em volta é preto
                float wx = ((px + 0.5f) / w * 2f - 1f);
                float vinheta = 1f - 0.45f * Math.min(1f, (wx * wx + wy * wy) * 0.55f);
                pixels[linha + px] = empacotar(r * vinheta, g * vinheta, b * vinheta);
            }
        });
    }

    /** Ombro suave: os brilhos fortes se aproximam do branco sem estourar de uma vez. */
    private static float ombro(float c) {
        return c > 170f ? 170f + (c - 170f) * 0.42f : c;
    }

    private static int empacotar(float r, float g, float b) {
        r = ombro(r);
        g = ombro(g);
        b = ombro(b);
        int ri = r > 255f ? 255 : (r < 0f ? 0 : (int) r);
        int gi = g > 255f ? 255 : (g < 0f ? 0 : (int) g);
        int bi = b > 255f ? 255 : (b < 0f ? 0 : (int) b);
        return 0xFF000000 | (ri << 16) | (gi << 8) | bi;
    }

    private void reconstruirTabelaDeCores() {
        for (int i = 0; i < 256; i++) {
            float posicao = i / 255f * 3f;
            int base = Math.min(2, (int) posicao);
            float fracao = posicao - base;
            for (int c = 0; c < 3; c++) {
                float valor = paletaAtual[base][c] + (paletaAtual[base + 1][c] - paletaAtual[base][c]) * fracao;
                tabelaDeCores[i * 3 + c] = Math.round(valor);
            }
        }
    }
}
