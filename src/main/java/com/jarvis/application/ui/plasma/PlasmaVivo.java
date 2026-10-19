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
    private static final float[] VELOCIDADE = {0.50f, 0.70f, 1.3f, 0.70f};
    private static final float[] AGITACAO = {0.30f, 0.34f, 0.56f, 0.34f};
    private static final float[] INTENSIDADE = {0.92f, 1.00f, 1.10f, 1.18f};
    private static final float[] GAMA = {1.30f, 1.05f, 0.95f, 0.85f};

    // Paletas ciberpunk: sombra (quase preto arroxeado), médio, claro e brilho (RGB 0..255). Duas cores de neon em cada
    // modo (sombras quentes, luzes frias) dão o contraste de néon de cidade chuvosa. Cada modo mantém a sua cor.
    private static final float[][][] PALETAS = {
            {{6, 0, 22}, {170, 10, 150}, {25, 215, 255}, {225, 255, 255}},    // OCIOSO: magenta nas sombras, ciano nas luzes
            {{0, 10, 10}, {0, 135, 105}, {150, 255, 45}, {235, 255, 200}},    // OUVINDO: verde tóxico e ácido
            {{10, 0, 30}, {105, 20, 215}, {255, 45, 205}, {255, 205, 255}},   // PENSANDO: ultravioleta e rosa choque
            {{22, 2, 0}, {175, 18, 42}, {255, 175, 30}, {255, 248, 205}}      // FALANDO: vermelho sódio e âmbar
    };

    // Neon das linhas (hipercubo e anéis): duas cores por modo
    private static final float[][][] NEONS = {
            {{30, 230, 255}, {255, 40, 190}},
            {{150, 255, 40}, {30, 240, 200}},
            {{150, 80, 255}, {255, 50, 200}},
            {{255, 190, 40}, {255, 50, 110}}
    };

    private static final int ISO_BANDAS = 9;
    private static final float DURACAO_DO_GLITCH = 0.16f;

    private int largura;
    private int altura;
    private float[] campo = new float[0];
    private final float[][] paletaAtual = new float[4][3];
    private final float[][] neonAtual = new float[2][3];
    // Cor do olho por modo: vermelho de máquina quando ocioso; as demais seguem o estado
    private static final float[][] OLHOS = {{255, 34, 44}, {70, 255, 130}, {205, 80, 255}, {255, 175, 35}};
    private static final float DURACAO_DO_PISCAR = 0.20f;
    private final float[] olhoAtual = {OLHOS[0][0], OLHOS[0][1], OLHOS[0][2]};
    private float proximoPiscar = 2.5f;
    private float piscarRestante;
    private final java.util.Random acaso = new java.util.Random(7);
    private float proximoGlitch = 3.5f;
    private float glitchRestante;
    private final float[] glitchY0 = new float[3];
    private final float[] glitchY1 = new float[3];
    private final float[] glitchDx = new float[3];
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
    private float cursorAlvoX;
    private float cursorAlvoY;
    private float cursorX;
    private float cursorY;
    private float presencaAlvo;
    private float ultimoCursorExterno = -100f;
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
        for (int i = 0; i < 2; i++) {
            System.arraycopy(NEONS[0][i], 0, neonAtual[i], 0, 3);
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
        this.ultimoCursorExterno = tempo;
    }

    public void cursorSaiu() {
        this.presencaAlvo = 0f;
        this.ultimoCursorExterno = -100f;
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

    public void avancar(double dtSegundos) {
        float dt = (float) Math.max(0, Math.min(0.25, dtSegundos));
        tempo += dt;
        tempoDesdeRespingo += dt;

        float taxa = nivelAlvo > nivel ? 3.5f : 1.6f;   // sobe e desce devagar: a voz não faz a massa tremer
        float antes = nivel;
        nivel += (nivelAlvo - nivel) * Math.min(1f, dt * taxa);

        float suave = Math.min(1f, dt * 2.2f);
        int m = modo.ordinal();
        velocidadeAtual += (VELOCIDADE[m] - velocidadeAtual) * suave;
        agitacaoAtual += (AGITACAO[m] - agitacaoAtual) * suave;
        intensidadeAtual += (INTENSIDADE[m] - intensidadeAtual) * suave;
        gamaAtual += (GAMA[m] - gamaAtual) * suave;
        fase += dt * (velocidadeAtual + 0.4f * nivel);

        // Sem ninguém guiando, ele se move sozinho: o "ponto de curiosidade" passeia pela tela num caminho que nunca repete
        if (tempo - ultimoCursorExterno > 2f) {
            cursorAlvoX = 0.80f * sen(fase * 0.29f) + 0.25f * sen(fase * 0.71f + 1.3f);
            cursorAlvoY = 0.60f * sen(fase * 0.23f + 2.0f) + 0.22f * sen(fase * 0.53f);
            presencaAlvo = 1f;
        }
        float segue = Math.min(1f, dt * (tempo - ultimoCursorExterno > 2f ? 1.2f : 6f));
        cursorX += (cursorAlvoX - cursorX) * segue;
        cursorY += (cursorAlvoY - cursorY) * segue;
        presenca += (presencaAlvo - presenca) * Math.min(1f, dt * 4f);

        // Uma sílaba mais forte (o nível dá um salto) estoura um respingo no centro da massa
        if (nivelAlvo - antes > 0.30f && nivelAlvo > 0.45f && tempoDesdeRespingo > 0.6f) {
            novoRespingo(coracaoX(), coracaoY(), 0.35f + 0.3f * nivelAlvo);
            tempoDesdeRespingo = 0f;
            if (acaso.nextFloat() < 0.35f) {
                iniciarGlitch();
            }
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
        for (int i = 0; i < 2; i++) {
            for (int c = 0; c < 3; c++) {
                neonAtual[i][c] += (NEONS[m][i][c] - neonAtual[i][c]) * passo;
            }
        }

        for (int c = 0; c < 3; c++) {
            olhoAtual[c] += (OLHOS[m][c] - olhoAtual[c]) * passo;
        }
        // O olho pisca sozinho (a placa de metal desce e sobe) e, às vezes, junto com uma falha
        piscarRestante = Math.max(0f, piscarRestante - dt);
        proximoPiscar -= dt;
        if (proximoPiscar <= 0f) {
            piscarRestante = DURACAO_DO_PISCAR;
            proximoPiscar = 3f + acaso.nextFloat() * 6f;
        }

        // Falha digital: de vez em quando (e num pico de voz, às vezes) algumas faixas escorregam por um instante
        glitchRestante = Math.max(0f, glitchRestante - dt);
        proximoGlitch -= dt;
        if (proximoGlitch <= 0f) {
            iniciarGlitch();
            proximoGlitch = 4f + acaso.nextFloat() * 7f;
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

    private void iniciarGlitch() {
        glitchRestante = DURACAO_DO_GLITCH;
        for (int k = 0; k < glitchY0.length; k++) {
            glitchY0[k] = acaso.nextFloat();
            glitchY1[k] = glitchY0[k] + 0.03f + 0.08f * acaso.nextFloat();
            glitchDx[k] = (acaso.nextFloat() - 0.5f) * 0.07f;
        }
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
        final float agit = agitacaoAtual + 0.25f * niv;
        final float curX = cursorX * asp;
        final float curY = cursorY;
        final float pres = presenca;
        final float respiracao = 1f + 0.10f * sen(f * 1.1f) + 0.06f * niv;
        final float quarta = 1.4f * sen(f * 0.21f) + 0.8f * sen(f * 0.13f + 2f);   // a "quarta coordenada" da fatia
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
                final float fl = f;

                float x = wx * 1.15f;
                float y = wy * 1.15f;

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
                    float empurrao = anel * 0.12f * sen(dist * 13f);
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

                float dx = wx - cx;
                float dy = wy - cy;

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
                        + sen((x + y) * 2.0f + fl * 0.4f) + sen(rho * 5.0f - fl * 1.2f - 0.6f * niv)) * 0.25f;
                float veia = 1f - Math.abs(soma);
                veia = veia * veia * veia;
                float nevoa = 0.5f + 0.5f * soma;
                float padrao = 0.30f * nevoa + 0.70f * veia;

                // Densidade: a massa, um núcleo mais denso que respira, as ondas de voz
                float nucleo = (float) Math.exp(-(rho * rho) * 3.2f / respiracao);
                float d = envelope * (0.22f + 0.95f * padrao) + 0.40f * nucleo * (0.5f + 0.5f * padrao)
                        + 0.30f * brilhoDeRespingo * (0.4f + envelope) + 0.05f * veia * (1f - envelope) * (1f - envelope);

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
        final float intensidade = intensidadeAtual + 0.07f * niv;
        final float gama = gamaAtual - 0.03f * niv;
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
                float cristaBrilho = difusa > plano ? (difusa - plano) * d * (0.5f + 0.35f * niv) : 0f;
                float excesso = v > 1f ? v - 1f : 0f;
                float realce = cristaBrilho * 1.2f + excesso * 0.8f;
                // Curvas de nível de néon, como um holograma de dados sobre a massa
                float bandas = v * ISO_BANDAS;
                float fr = bandas - (float) Math.floor(bandas);
                float distBanda = Math.min(fr, 1f - fr);
                if (distBanda < 0.08f) {
                    realce += (1f - distBanda / 0.08f) * Math.min(1f, v * 3f) * 0.55f;
                }
                r += cBriR * realce;
                g += cBriG * realce;
                b += cBriB * realce;

                // Escurecimento suave nas bordas da tela: o espaço em volta é preto
                float wx = ((px + 0.5f) / w * 2f - 1f);
                float vinheta = 1f - 0.45f * Math.min(1f, (wx * wx + wy * wy) * 0.55f);
                pixels[linha + px] = empacotar(r * vinheta, g * vinheta, b * vinheta);
            }
        });

        desenharOlho(pixels, w, h, (cx / asp + 1f) * 0.5f * w, (cy + 1f) * 0.5f * h, f, niv, asp);
        desenharHiperCubo(pixels, w, h, (cx / asp + 1f) * 0.5f * w, (cy + 1f) * 0.5f * h, f, niv, respiracao);
        desenharAneis(pixels, w, h, (cx / asp + 1f) * 0.5f * w, (cy + 1f) * 0.5f * h, f, niv);
        posProcessar(pixels, w, h, f, niv);
    }

    // --- O olho: uma lente de máquina com íris de lâminas, pupila que dilata com a voz e pálpebra de metal -------

    private void desenharOlho(int[] px, int w, int h, float cxp, float cyp, float f, float niv, float asp) {
        final float raio = 0.25f * h * (1f + 0.03f * niv);
        final int x0 = Math.max(0, (int) (cxp - raio * 1.7f));
        final int x1 = Math.min(w - 1, (int) (cxp + raio * 1.7f));
        final int y0 = Math.max(0, (int) (cyp - raio * 1.7f));
        final int y1 = Math.min(h - 1, (int) (cyp + raio * 1.7f));
        if (x1 < x0 || y1 < y0) {
            return;
        }
        final float olhaX = Math.max(-1f, Math.min(1f, cursorX / asp)) * presenca;
        final float olhaY = Math.max(-1f, Math.min(1f, cursorY)) * presenca;
        final float ox = olhaX * raio * 0.24f;
        final float oy = olhaY * raio * 0.24f;
        final float fechamento = piscarRestante > 0f ? sen((float) Math.PI * (1f - piscarRestante / DURACAO_DO_PISCAR)) : 0f;
        final float abertura = 1f - 0.97f * fechamento;
        final float pupila = raio * (0.16f + 0.07f * niv);
        final float irisFora = raio * 0.74f;
        final float giro = f * 0.5f;
        final float cr = olhoAtual[0];
        final float cg = olhoAtual[1];
        final float cb = olhoAtual[2];
        IntStream.rangeClosed(y0, y1).parallel().forEach(py -> {
            for (int pxl = x0; pxl <= x1; pxl++) {
                float dx = pxl + 0.5f - cxp;
                float dy = py + 0.5f - cyp;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                if (d > raio * 1.7f) {
                    continue;
                }
                float r;
                float g;
                float b;
                if (d >= raio) {   // brilho que vaza da lente para a massa
                    float halo = (float) Math.exp(-(d - raio) / (raio * 0.22f)) * 0.5f;
                    int p = px[py * w + pxl];
                    r = ((p >> 16) & 0xFF) + cr * halo;
                    g = ((p >> 8) & 0xFF) + cg * halo;
                    b = (p & 0xFF) + cb * halo;
                } else {
                    float dn = d / raio;
                    float ang = angulo(dy, dx);
                    if (dn > 0.90f) {   // o aro de metal, com parafusos e luz vinda de cima à esquerda
                        float luz = 0.42f + 0.38f * cos(ang - 0.8f);
                        float parafuso = sen(ang * 8f) > 0.94f ? 0.6f : 0f;
                        r = 62f * luz + 90f * parafuso;
                        g = 72f * luz + 95f * parafuso;
                        b = 88f * luz + 100f * parafuso;
                        if (dn > 0.96f) {
                            r += cr * 0.85f;
                            g += cg * 0.85f;
                            b += cb * 0.85f;
                        }
                    } else {
                        float ix = dx - ox;
                        float iy = dy - oy;
                        float di = (float) Math.sqrt(ix * ix + iy * iy);
                        float ai = angulo(iy, ix);
                        float vaza = 0.12f * (1f - dn);
                        r = 5f + cr * vaza;
                        g = 5f + cg * vaza;
                        b = 9f + cb * vaza;
                        if (di < irisFora) {
                            float t = Math.max(0f, Math.min(1f, (di - pupila) / (irisFora - pupila)));
                            float estrias = 0.55f + 0.45f * sen(ai * 22f + f * 1.2f);
                            float aneis = 0.75f + 0.25f * sen(di / raio * 60f - f * 3f);
                            float lamina = 0.50f + 0.50f * Math.abs(sen(3f * (ai - giro)));   // seis lâminas que giram
                            float brilho = (0.30f + 0.70f * (1f - t)) * estrias * aneis * lamina * 1.7f;
                            r = cr * brilho;
                            g = cg * brilho;
                            b = cb * brilho;
                            if (t > 0.93f) {
                                r += cr * 0.8f;
                                g += cg * 0.8f;
                                b += cb * 0.8f;
                            }
                        }
                        if (di < pupila) {   // pupila: preta, com um anel quente na borda
                            float quente = di > pupila * 0.78f ? 1.4f : 0f;
                            r = 2f + cr * quente;
                            g = 2f + cg * quente;
                            b = 3f + cb * quente;
                        }
                        float sx = ix + pupila * 0.45f;
                        float sy = iy + pupila * 0.45f;
                        if (sx * sx + sy * sy < pupila * pupila * 0.07f) {   // o reflexo na lente
                            r = 255f;
                            g = 255f;
                            b = 255f;
                        }
                        float varre = (float) Math.exp(-Math.pow(dy / raio - 0.9f * sen(f * 1.4f), 2) / 0.004) * 0.35f;
                        r += cr * varre * 0.7f;
                        g += cg * varre * 0.7f;
                        b += cb * varre * 0.7f;
                    }
                    float lid = Math.abs(dy) / (raio * 0.95f);
                    if (lid > abertura) {   // a pálpebra de metal
                        float borda = lid - abertura < 0.05f ? 1f : 0f;
                        r = 34f + cr * 0.9f * borda;
                        g = 40f + cg * 0.9f * borda;
                        b = 52f + cb * 0.9f * borda;
                    }
                }
                px[py * w + pxl] = empacotar(r, g, b);
            }
        });
    }

    // --- O hipercubo: um tesseract (cubo de 4 dimensões) girando nos planos que só existem na quarta ----------

    private static void girar(float[] v, int a, int b, float ang) {
        float c = cos(ang);
        float s = sen(ang);
        float x = v[a] * c - v[b] * s;
        float y = v[a] * s + v[b] * c;
        v[a] = x;
        v[b] = y;
    }

    private void desenharHiperCubo(int[] px, int w, int h, float centroX, float centroY, float f, float niv, float respiracao) {
        float[] sx = new float[16];
        float[] sy = new float[16];
        float[] sw = new float[16];
        float[] sz = new float[16];
        float giro = modo == PlasmaEngine.Modo.PENSANDO ? 2.4f : 1f;
        float a1 = f * 0.31f * giro;
        float a2 = f * 0.23f * giro;
        float a3 = f * 0.13f * giro;
        float escala = 0.145f * h * respiracao * (1f + 0.07f * niv);
        float[] v = new float[4];
        for (int i = 0; i < 16; i++) {
            v[0] = (i & 1) == 0 ? -1f : 1f;
            v[1] = (i & 2) == 0 ? -1f : 1f;
            v[2] = (i & 4) == 0 ? -1f : 1f;
            v[3] = (i & 8) == 0 ? -1f : 1f;
            girar(v, 0, 3, a1);   // planos com a quarta coordenada (w): é daqui que vem a "dobra" do cubo por dentro de si
            girar(v, 2, 3, a2);
            girar(v, 0, 1, a3);
            float p4 = 3.2f / (3.2f - v[3]);
            float x = v[0] * p4;
            float y = v[1] * p4;
            float z = v[2] * p4;
            float p3 = 5f / (5f - z);
            sx[i] = centroX + x * p3 * escala;
            sy[i] = centroY + y * p3 * escala;
            sw[i] = v[3];
            sz[i] = z;
        }
        float brilho = 0.62f + 0.35f * niv;
        for (int i = 0; i < 16; i++) {
            for (int bit = 0; bit < 4; bit++) {
                int j = i ^ (1 << bit);
                if (j < i) {
                    continue;
                }
                float dx = sx[j] - sx[i];
                float dy = sy[j] - sy[i];
                int passos = Math.max(2, (int) Math.sqrt(dx * dx + dy * dy));
                for (int k = 0; k <= passos; k++) {
                    float t = k / (float) passos;
                    float wv = sw[i] + (sw[j] - sw[i]) * t;
                    float zv = sz[i] + (sz[j] - sz[i]) * t;
                    float mistura = Math.max(0f, Math.min(1f, (wv + 1.4f) / 2.8f));
                    float fundo = 0.55f + 0.45f * Math.max(0f, Math.min(1f, (zv + 2f) / 4f));
                    acender(px, w, h, sx[i] + dx * t, sy[i] + dy * t, mistura, brilho * fundo, 1f);
                }
            }
        }
        for (int i = 0; i < 16; i++) {   // os vértices acendem mais
            float mistura = Math.max(0f, Math.min(1f, (sw[i] + 1.4f) / 2.8f));
            acender(px, w, h, sx[i], sy[i], mistura, 1.3f, 2.4f);
        }
    }

    /** Dois anéis tracejados que giram em sentidos opostos em volta do hipercubo, como a mira de um HUD. */
    private void desenharAneis(int[] px, int w, int h, float centroX, float centroY, float f, float niv) {
        for (int anel = 0; anel < 2; anel++) {
            float raio = (0.40f + 0.11f * anel) * h * (1f + 0.025f * niv);
            int pontos = 440;
            int deslocamento = (int) (f * (anel == 0 ? 3.2f : -2.4f));
            for (int i = 0; i < pontos; i++) {
                if ((((i / 12) + deslocamento) & 3) == 0) {
                    continue;   // o vão do tracejado
                }
                float ang = i * DOIS_PI / pontos;
                acender(px, w, h, centroX + cos(ang) * raio, centroY + sen(ang) * raio, anel == 0 ? 1f : 0f, 0.5f, 1f);
            }
        }
    }

    /** Soma luz de néon num ponto (com meio pixel de precisão) e um halo curto em volta. {@code mistura}: 0 = neon A, 1 = neon B. */
    private void acender(int[] px, int w, int h, float x, float y, float mistura, float forca, float raio) {
        float r = neonAtual[0][0] + (neonAtual[1][0] - neonAtual[0][0]) * mistura;
        float g = neonAtual[0][1] + (neonAtual[1][1] - neonAtual[0][1]) * mistura;
        float b = neonAtual[0][2] + (neonAtual[1][2] - neonAtual[0][2]) * mistura;
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        float fx = x - x0;
        float fy = y - y0;
        somar(px, w, h, x0, y0, r, g, b, forca * (1 - fx) * (1 - fy));
        somar(px, w, h, x0 + 1, y0, r, g, b, forca * fx * (1 - fy));
        somar(px, w, h, x0, y0 + 1, r, g, b, forca * (1 - fx) * fy);
        somar(px, w, h, x0 + 1, y0 + 1, r, g, b, forca * fx * fy);
        float halo = forca * 0.20f * raio;
        somar(px, w, h, x0 - 1, y0, r, g, b, halo);
        somar(px, w, h, x0 + 2, y0, r, g, b, halo);
        somar(px, w, h, x0, y0 - 1, r, g, b, halo);
        somar(px, w, h, x0, y0 + 2, r, g, b, halo);
        if (raio > 1.5f) {
            float grande = forca * 0.12f;
            somar(px, w, h, x0 - 1, y0 - 1, r, g, b, grande);
            somar(px, w, h, x0 + 2, y0 - 1, r, g, b, grande);
            somar(px, w, h, x0 - 1, y0 + 2, r, g, b, grande);
            somar(px, w, h, x0 + 2, y0 + 2, r, g, b, grande);
            somar(px, w, h, x0 + 1, y0 + 1, 255f, 255f, 255f, forca * 0.25f);   // miolo quase branco
        }
    }

    private static void somar(int[] px, int w, int h, int x, int y, float r, float g, float b, float k) {
        if (x < 0 || y < 0 || x >= w || y >= h || k <= 0f) {
            return;
        }
        int p = px[y * w + x];
        int ri = Math.min(255, ((p >> 16) & 0xFF) + (int) (r * k));
        int gi = Math.min(255, ((p >> 8) & 0xFF) + (int) (g * k));
        int bi = Math.min(255, (p & 0xFF) + (int) (b * k));
        px[y * w + x] = 0xFF000000 | (ri << 16) | (gi << 8) | bi;
    }

    // --- Acabamento de tela: linhas de varredura, canais de cor separados e falhas digitais ---------------------

    private void posProcessar(int[] px, int w, int h, float f, float niv) {
        final float g = glitchRestante / DURACAO_DO_GLITCH;
        final int separacao = Math.max(1, Math.round(w / 300f * (1f + 0.8f * niv))) + Math.round(3f * g * w / 300f);
        final float feixe = ((f * 0.06f) % 1f) * h;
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
            float escuro = (py & 1) == 1 ? 0.84f : 1f;
            float d = py - feixe;
            float brilhoFeixe = 1f + 0.20f * (float) Math.exp(-d * d / 18f);
            float mult = escuro * brilhoFeixe;
            for (int x = 0; x < w; x++) {
                int base = x + deslocamento;
                int pr = linha[Math.max(0, Math.min(w - 1, base + separacao))];
                int pg = linha[Math.max(0, Math.min(w - 1, base))];
                int pb = linha[Math.max(0, Math.min(w - 1, base - separacao))];
                int r = Math.min(255, (int) (((pr >> 16) & 0xFF) * mult));
                int gr = Math.min(255, (int) (((pg >> 8) & 0xFF) * mult));
                int b = Math.min(255, (int) ((pb & 0xFF) * mult));
                px[py * w + x] = 0xFF000000 | (r << 16) | (gr << 8) | b;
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
