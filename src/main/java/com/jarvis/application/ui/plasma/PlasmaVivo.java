package com.jarvis.application.ui.plasma;

import java.util.Random;
import java.util.stream.IntStream;

/**
 * O "ser vivo" que ocupa a tela toda: um campo de plasma fluido, dobrado várias vezes sobre si
 * mesmo (parece líquido em movimento), com um coração luminoso que flutua e respira, braços de
 * energia que saem dele, esporos de luz à deriva e <b>respingos</b>: ondas que explodem a partir
 * do coração a cada sílaba mais forte da voz e a cada clique.
 *
 * <p>Java puro, sem JavaFX (testável, e gera quadros sem janela). A imagem é opaca (ARGB com alfa
 * 255) e cobre o quadro inteiro; as coordenadas do cursor vão de -1 a 1 em cada eixo da tela.
 * Não é thread-safe: use sempre da mesma thread.
 */
public final class PlasmaVivo {

    private static final int ESPOROS = 150;
    private static final int MAX_RESPINGOS = 7;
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

    /** Ângulo (-π..π) sem usar atan2 (erro de ~0,07 rad, de sobra para desenhar braços). */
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

    // Ritmo e agitação de cada modo (mesma ordem de PlasmaEngine.Modo)
    private static final float[] VELOCIDADE = {0.55f, 0.9f, 1.8f, 1.1f};
    private static final float[] AGITACAO = {0.30f, 0.38f, 0.70f, 0.45f};

    // Paletas: fundo, médio, claro, brilho (RGB 0..255)
    private static final float[][][] PALETAS = {
            {{2, 6, 22}, {10, 70, 190}, {40, 190, 255}, {210, 245, 255}},     // OCIOSO: azul profundo e ciano
            {{0, 16, 16}, {0, 130, 105}, {40, 235, 165}, {215, 255, 235}},    // OUVINDO: verde-água
            {{14, 3, 32}, {105, 35, 195}, {215, 80, 245}, {255, 205, 255}},   // PENSANDO: violeta
            {{28, 9, 0}, {200, 92, 8}, {255, 182, 50}, {255, 246, 205}}       // FALANDO: âmbar
    };

    private int largura;
    private int altura;
    private final float[][] paletaAtual = new float[4][3];
    private final int[] tabelaDeCores = new int[256 * 3];

    private PlasmaEngine.Modo modo = PlasmaEngine.Modo.OCIOSO;
    private float tempo;
    private float fase;
    private float nivelAlvo;
    private float nivel;
    private float velocidadeAtual = VELOCIDADE[0];
    private float agitacaoAtual = AGITACAO[0];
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

    private final float[] eAngulo = new float[ESPOROS];
    private final float[] eRaio = new float[ESPOROS];
    private final float[] eVelocidade = new float[ESPOROS];
    private final float[] eTamanho = new float[ESPOROS];
    private final float[] eFase = new float[ESPOROS];

    public PlasmaVivo(int largura, int altura) {
        redimensionar(largura, altura);
        for (int i = 0; i < 4; i++) {
            System.arraycopy(PALETAS[0][i], 0, paletaAtual[i], 0, 3);
        }
        Random sorteio = new Random(11);
        for (int i = 0; i < ESPOROS; i++) {
            eAngulo[i] = sorteio.nextFloat() * DOIS_PI;
            eRaio[i] = 0.15f + sorteio.nextFloat() * 1.35f;
            float sentido = sorteio.nextBoolean() ? 1f : -1f;
            eVelocidade[i] = sentido * (0.05f + sorteio.nextFloat() * 0.35f);
            eTamanho[i] = 1.0f + sorteio.nextFloat() * 2.4f;
            eFase[i] = sorteio.nextFloat() * DOIS_PI;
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

    /** Posição do coração: flutua devagar e é levemente atraído pelo cursor. */
    private float coracaoX() {
        return aspecto() * (0.16f * sen(fase * 0.31f) + 0.10f * cursorX * presenca);
    }

    private float coracaoY() {
        return 0.12f * cos(fase * 0.23f) + 0.10f * cursorY * presenca;
    }

    public void avancar(double dtSegundos) {
        float dt = (float) Math.max(0, Math.min(0.25, dtSegundos));
        tempo += dt;
        tempoDesdeRespingo += dt;

        float taxa = nivelAlvo > nivel ? 18f : 4.5f;
        float antes = nivel;
        nivel += (nivelAlvo - nivel) * Math.min(1f, dt * taxa);

        float suave = Math.min(1f, dt * 2.5f);
        velocidadeAtual += (VELOCIDADE[modo.ordinal()] - velocidadeAtual) * suave;
        agitacaoAtual += (AGITACAO[modo.ordinal()] - agitacaoAtual) * suave;
        fase += dt * (velocidadeAtual + 1.8f * nivel);

        float segue = Math.min(1f, dt * 6f);
        cursorX += (cursorAlvoX - cursorX) * segue;
        cursorY += (cursorAlvoY - cursorY) * segue;
        presenca += (presencaAlvo - presenca) * Math.min(1f, dt * 4f);

        // Uma sílaba mais forte (o nível dá um salto) estoura um respingo no coração
        if (nivelAlvo - antes > 0.18f && nivelAlvo > 0.3f && tempoDesdeRespingo > 0.16f) {
            novoRespingo(coracaoX(), coracaoY(), 0.55f + 0.6f * nivelAlvo);
            tempoDesdeRespingo = 0f;
        }

        boolean mudou = false;
        float[][] alvo = PALETAS[modo.ordinal()];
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

        for (int i = 0; i < ESPOROS; i++) {
            eAngulo[i] += eVelocidade[i] * dt * (0.7f + velocidadeAtual + nivel);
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
        final float agit = agitacaoAtual + 0.9f * niv;
        final float curX = cursorX * asp;
        final float curY = cursorY;
        final float pres = presenca;
        final float respiracao = 1f + 0.10f * sen(f * 1.1f) + 0.35f * niv;
        final int nResp = respingos;
        final float[] rx = rX.clone();
        final float[] ry = rY.clone();
        final float[] ri = rIdade.clone();
        final float[] rf = rForca.clone();

        final float cMedR = paletaAtual[1][0], cMedG = paletaAtual[1][1], cMedB = paletaAtual[1][2];
        final float cLuzR = paletaAtual[2][0], cLuzG = paletaAtual[2][1], cLuzB = paletaAtual[2][2];
        final float cBriR = paletaAtual[3][0], cBriG = paletaAtual[3][1], cBriB = paletaAtual[3][2];
        final int[] cores = tabelaDeCores;

        IntStream.range(0, h).parallel().forEach(py -> {
            final float wy = ((py + 0.5f) / h * 2f - 1f);
            final int linha = py * w;
            for (int px = 0; px < w; px++) {
                final float wx = ((px + 0.5f) / w * 2f - 1f) * asp;
                float x = wx * 1.25f;
                float y = wy * 1.25f;

                // O cursor puxa o campo para perto dele
                float gx = curX - wx;
                float gy = curY - wy;
                float puxao = pres * 0.30f / (1f + (gx * gx + gy * gy) * 3f);
                x += gx * puxao;
                y += gy * puxao;

                // Respingos: anéis de energia que deformam o campo e acendem a borda da onda
                float brilhoDeRespingo = 0f;
                for (int k = 0; k < nResp; k++) {
                    float ox = wx - rx[k];
                    float oy = wy - ry[k];
                    float d = (float) Math.sqrt(ox * ox + oy * oy) + 1e-4f;
                    float frente = ri[k] * 1.5f;
                    float dist = d - frente;
                    float anel = (float) Math.exp(-Math.abs(dist) * 5.5f - ri[k] * 0.9f) * rf[k];
                    float empurrao = anel * 0.22f * sen(dist * 13f);
                    x += ox / d * empurrao;
                    y += oy / d * empurrao;
                    brilhoDeRespingo += anel;
                }

                // Dobra o espaço várias vezes: é isso que dá a aparência de líquido vivo
                float a = 0.55f + 0.55f * agit;
                for (int i = 0; i < 4; i++) {
                    float nx = x + a * sen(y * (1.5f + 0.9f * i) + f * (0.45f + 0.17f * i) + i * 1.3f);
                    float ny = y + a * sen(x * (1.7f + 0.8f * i) - f * (0.38f + 0.13f * i) + i * 2.1f);
                    x = nx;
                    y = ny;
                    a *= 0.74f;
                }

                float dx = wx - cx;
                float dy = wy - cy;
                float rho = (float) Math.sqrt(dx * dx + dy * dy);

                float soma = sen(x * 2.6f + f * 0.7f) + sen(y * 3.1f - f * 0.55f)
                        + sen((x + y) * 2.0f + f * 0.4f) + sen(rho * 5.0f - f * 1.2f - 2f * niv);
                soma *= 0.25f;                                  // -1..1
                float veia = 1f - Math.abs(soma);
                veia = veia * veia * veia;                      // fios de energia
                float v = 0.5f + 0.5f * soma;
                v = v * 0.55f + veia * 0.45f;

                // Braços de energia saindo do coração
                float ang = angulo(dy, dx);
                float bracos = sen(ang * 5f + f * 0.8f + rho * 5f - f * 0.6f);
                bracos = Math.max(0f, bracos);
                float alcance = (float) Math.exp(-rho * 0.9f);
                v += 0.20f * bracos * bracos * alcance * (0.5f + 1.3f * niv);

                // Densidade: rico perto do coração, ainda vivo até as bordas
                float coracao = (float) Math.exp(-(rho * rho) / (0.30f * respiracao));
                float fundoVivo = 0.50f + 0.50f * (float) Math.exp(-rho * rho * 0.35f);
                v = v * fundoVivo + coracao * 0.45f + 0.28f * brilhoDeRespingo;

                v = v < 0 ? 0 : (v > 1 ? 1 : v);
                int indice = (int) (v * 255f) * 3;
                float r = cores[indice];
                float g = cores[indice + 1];
                float b = cores[indice + 2];

                // Brilho do coração e das veias, com a cor clara da paleta
                float acento = veia * veia * (0.30f + 0.25f * niv) * fundoVivo + coracao * 0.7f;
                r += cLuzR * acento * 0.55f + cBriR * coracao * 0.22f;
                g += cLuzG * acento * 0.55f + cBriG * coracao * 0.22f;
                b += cLuzB * acento * 0.55f + cBriB * coracao * 0.22f;

                // Brilho perto do cursor
                if (pres > 0.01f) {
                    float luz = pres * 0.30f / (1f + (gx * gx + gy * gy) * 22f);
                    r += cBriR * luz;
                    g += cBriG * luz;
                    b += cBriB * luz;
                }

                // Respiração geral e vinheta suave (bordas um pouco mais escuras, nunca pretas)
                float vinheta = 1f - 0.34f * Math.min(1f, (wx * wx / (asp * asp) + wy * wy) * 0.5f);
                float ganho = (0.88f + 0.22f * niv) * vinheta;
                pixels[linha + px] = empacotar(r * ganho + cMedR * 0.03f, g * ganho + cMedG * 0.03f, b * ganho + cMedB * 0.03f);
            }
        });
        desenharEsporos(pixels, asp, cx, cy);
    }

    private void desenharEsporos(int[] pixels, float asp, float cx, float cy) {
        final int w = largura;
        final int h = altura;
        final float luzR = paletaAtual[3][0];
        final float luzG = paletaAtual[3][1];
        final float luzB = paletaAtual[3][2];
        for (int i = 0; i < ESPOROS; i++) {
            float expansao = 1f + 0.18f * nivel;
            float raio = eRaio[i] * expansao;
            float x = cx + raio * cos(eAngulo[i]) * asp * 0.75f;
            float y = cy + raio * sen(eAngulo[i]) * 0.9f + 0.05f * sen(tempo * 0.7f + eFase[i]);

            float gx = cursorX * asp - x;
            float gy = cursorY - y;
            float atracao = presenca * 0.35f / (1f + (gx * gx + gy * gy) * 1.6f);
            x += gx * atracao;
            y += gy * atracao;

            if (Math.abs(x) > asp || Math.abs(y) > 1f) {
                continue;
            }
            float brilho = 0.45f + 0.55f * sen(tempo * 1.9f + eFase[i]);
            float tamanho = eTamanho[i] * (h / 270f) * (1f + 0.6f * nivel);
            int pxc = Math.round((x / asp + 1f) * 0.5f * w);
            int pyc = Math.round((y + 1f) * 0.5f * h);
            int alcance = (int) Math.ceil(tamanho * 2.3f);
            for (int oy = -alcance; oy <= alcance; oy++) {
                int py = pyc + oy;
                if (py < 0 || py >= h) {
                    continue;
                }
                for (int ox = -alcance; ox <= alcance; ox++) {
                    int px = pxc + ox;
                    if (px < 0 || px >= w) {
                        continue;
                    }
                    float d2 = (ox * ox + oy * oy) / (tamanho * tamanho);
                    if (d2 > 5.5f) {
                        continue;
                    }
                    float intensidade = (float) Math.exp(-d2 * 1.3f) * brilho;
                    int atual = pixels[py * w + px];
                    pixels[py * w + px] = limitar(((atual >> 16) & 0xFF) + luzR * intensidade,
                            ((atual >> 8) & 0xFF) + luzG * intensidade, (atual & 0xFF) + luzB * intensidade);
                }
            }
        }
    }

    /** Ombro suave: os brilhos fortes se aproximam do branco sem estourar de uma vez. */
    private static float ombro(float c) {
        return c > 170f ? 170f + (c - 170f) * 0.42f : c;
    }

    private static int empacotar(float r, float g, float b) {
        return limitar(ombro(r), ombro(g), ombro(b));
    }

    private static int limitar(float r, float g, float b) {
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
