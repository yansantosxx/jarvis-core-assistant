package com.jarvis.application.ui.plasma;

import java.util.Random;

/**
 * Motor do plasma do Jarvis: um renderizador por software, em Java puro (sem JavaFX), que
 * desenha uma esfera de plasma em um vetor de pixels ARGB pré-multiplicado.
 *
 * <p>O plasma reage a três coisas: ao <b>modo</b> (cor e ritmo: ocioso, ouvindo, pensando,
 * falando), ao <b>nível de voz</b> (pulsa, fica mais turbulento e mais brilhante) e ao
 * <b>cursor</b> (o plasma é puxado na direção dele, a esfera se inclina, as faíscas se
 * aproximam e cliques soltam ondas). Por não depender de JavaFX, o mesmo motor gera as
 * imagens do README e é testado sem interface gráfica.
 *
 * <p>A imagem é "luz sobre transparente": o alfa é o maior canal de cor, então funciona em
 * qualquer fundo. Não é thread-safe: use sempre da mesma thread.
 */
public final class PlasmaEngine {

    public enum Modo {
        OCIOSO(0.6f, 0.25f),
        OUVINDO(0.95f, 0.35f),
        PENSANDO(1.9f, 0.65f),
        FALANDO(1.15f, 0.40f);

        private final float velocidade;
        private final float turbulencia;

        Modo(float velocidade, float turbulencia) {
            this.velocidade = velocidade;
            this.turbulencia = turbulencia;
        }
    }

    /** Metade do lado do quadro em unidades do mundo; a esfera tem raio 1. */
    private static final float MEIO_QUADRO = 1.5f;
    private static final int PARTICULAS = 64;
    private static final int MAX_ONDAS = 4;
    private static final float DOIS_PI = (float) (Math.PI * 2);

    // Tabela de seno (evita Math.sin por pixel)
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

    // Paletas: escuro, médio, claro, quente (RGB 0..255)
    private static final float[][][] PALETAS = {
            {{2, 10, 40}, {10, 90, 200}, {40, 200, 255}, {200, 245, 255}},      // OCIOSO: azul/ciano
            {{0, 25, 25}, {0, 150, 120}, {40, 240, 170}, {210, 255, 235}},      // OUVINDO: verde-água
            {{20, 5, 45}, {110, 40, 200}, {210, 80, 240}, {255, 200, 255}},     // PENSANDO: violeta
            {{40, 15, 0}, {210, 100, 10}, {255, 185, 50}, {255, 245, 200}}      // FALANDO: âmbar
    };

    private final int largura;
    private final int altura;
    private final float escala;     // unidades do mundo por pixel
    private final float[][] paletaAtual = new float[4][3];
    private final int[] tabelaDeCores = new int[256 * 3];   // r,g,b por índice (0..255)

    // Estado da simulação
    private Modo modo = Modo.OCIOSO;
    private float tempo;
    private float fase;              // tempo acelerado pela velocidade do modo
    private float nivelAlvo;
    private float nivel;
    private float cursorAlvoX;
    private float cursorAlvoY;
    private float cursorX;
    private float cursorY;
    private float presencaAlvo;
    private float presenca;
    private float velocidadeAtual = Modo.OCIOSO.velocidade;
    private float turbulenciaAtual = Modo.OCIOSO.turbulencia;

    private final float[] ondaX = new float[MAX_ONDAS];
    private final float[] ondaY = new float[MAX_ONDAS];
    private final float[] ondaIdade = new float[MAX_ONDAS];
    private int ondasAtivas;

    private final float[] pAngulo = new float[PARTICULAS];
    private final float[] pRaio = new float[PARTICULAS];
    private final float[] pVelocidade = new float[PARTICULAS];
    private final float[] pTamanho = new float[PARTICULAS];
    private final float[] pFase = new float[PARTICULAS];

    public PlasmaEngine(int largura, int altura) {
        if (largura < 16 || altura < 16) {
            throw new IllegalArgumentException("O plasma precisa de pelo menos 16x16 pixels.");
        }
        this.largura = largura;
        this.altura = altura;
        this.escala = MEIO_QUADRO / (Math.min(largura, altura) / 2f);
        for (int i = 0; i < 4; i++) {
            System.arraycopy(PALETAS[0][i], 0, paletaAtual[i], 0, 3);
        }
        Random sorteio = new Random(7);
        for (int i = 0; i < PARTICULAS; i++) {
            pAngulo[i] = sorteio.nextFloat() * DOIS_PI;
            pRaio[i] = 1.1f + sorteio.nextFloat() * 0.3f;
            float sentido = sorteio.nextBoolean() ? 1f : -1f;
            pVelocidade[i] = sentido * (0.18f + sorteio.nextFloat() * 0.6f);
            pTamanho[i] = 1.1f + sorteio.nextFloat() * 1.9f;
            pFase[i] = sorteio.nextFloat() * DOIS_PI;
        }
        reconstruirTabelaDeCores();
    }

    public int largura() {
        return largura;
    }

    public int altura() {
        return altura;
    }

    public Modo modo() {
        return modo;
    }

    /** Muda a cor e o ritmo do plasma; a transição é suave. */
    public void definirModo(Modo novo) {
        this.modo = novo;
    }

    /** Volume da voz (microfone ou fala do Jarvis), de 0 a 1. */
    public void definirNivel(double nivelDeVoz) {
        this.nivelAlvo = (float) Math.max(0, Math.min(1, nivelDeVoz));
    }

    /**
     * Posição do cursor relativa ao quadro: -1 (esquerda/topo) a 1 (direita/base), 0 no centro.
     * Valores fora do intervalo são aceitos (cursor fora da esfera, mas ainda perto).
     */
    public void definirCursor(double nx, double ny) {
        this.cursorAlvoX = (float) nx * MEIO_QUADRO;
        this.cursorAlvoY = (float) ny * MEIO_QUADRO;
        this.presencaAlvo = 1f;
    }

    /** O cursor saiu da área do plasma: a influência some aos poucos. */
    public void cursorSaiu() {
        this.presencaAlvo = 0f;
    }

    /** Clique: solta uma onda a partir do ponto (mesma convenção de {@link #definirCursor}). */
    public void pulso(double nx, double ny) {
        if (ondasAtivas == MAX_ONDAS) {
            System.arraycopy(ondaX, 1, ondaX, 0, MAX_ONDAS - 1);
            System.arraycopy(ondaY, 1, ondaY, 0, MAX_ONDAS - 1);
            System.arraycopy(ondaIdade, 1, ondaIdade, 0, MAX_ONDAS - 1);
            ondasAtivas--;
        }
        ondaX[ondasAtivas] = (float) nx * MEIO_QUADRO;
        ondaY[ondasAtivas] = (float) ny * MEIO_QUADRO;
        ondaIdade[ondasAtivas] = 0f;
        ondasAtivas++;
    }

    /** Nível suavizado atualmente em uso (para testes e depuração). */
    public double nivelSuave() {
        return nivel;
    }

    /** Avança a simulação em {@code dt} segundos. */
    public void avancar(double dtSegundos) {
        float dt = (float) Math.max(0, Math.min(0.25, dtSegundos));
        tempo += dt;

        // Voz: ataque rápido, queda lenta
        float taxa = nivelAlvo > nivel ? 18f : 5f;
        nivel += (nivelAlvo - nivel) * Math.min(1f, dt * taxa);

        // Ritmo e turbulência acompanham o modo
        float suave = Math.min(1f, dt * 3f);
        velocidadeAtual += (modo.velocidade - velocidadeAtual) * suave;
        turbulenciaAtual += (modo.turbulencia - turbulenciaAtual) * suave;
        fase += dt * (velocidadeAtual + 1.6f * nivel);

        // Cursor: segue com atraso (sensação de massa)
        float segue = Math.min(1f, dt * 7f);
        cursorX += (cursorAlvoX - cursorX) * segue;
        cursorY += (cursorAlvoY - cursorY) * segue;
        presenca += (presencaAlvo - presenca) * Math.min(1f, dt * 4f);

        // Cores migram para a paleta do modo
        boolean mudou = false;
        float[][] alvo = PALETAS[modo.ordinal()];
        float passo = Math.min(1f, dt * 4f);
        for (int i = 0; i < 4; i++) {
            for (int c = 0; c < 3; c++) {
                float antes = paletaAtual[i][c];
                float depois = antes + (alvo[i][c] - antes) * passo;
                if (Math.abs(depois - antes) > 0.001f) {
                    mudou = true;
                }
                paletaAtual[i][c] = depois;
            }
        }
        if (mudou) {
            reconstruirTabelaDeCores();
        }

        // Ondas de clique envelhecem
        int vivas = 0;
        for (int i = 0; i < ondasAtivas; i++) {
            ondaIdade[i] += dt;
            if (ondaIdade[i] < 2.5f) {
                ondaX[vivas] = ondaX[i];
                ondaY[vivas] = ondaY[i];
                ondaIdade[vivas] = ondaIdade[i];
                vivas++;
            }
        }
        ondasAtivas = vivas;

        for (int i = 0; i < PARTICULAS; i++) {
            pAngulo[i] += pVelocidade[i] * dt * (0.6f + velocidadeAtual * 0.7f + nivel);
        }
    }

    /** Desenha o quadro atual. {@code pixels} deve ter {@code largura * altura} posições. */
    public void renderizar(int[] pixels) {
        if (pixels.length < largura * altura) {
            throw new IllegalArgumentException("Vetor de pixels pequeno demais.");
        }
        final float centroX = cursorX * 0.05f * presenca;
        final float centroY = cursorY * 0.05f * presenca;
        final float raio = 1f + 0.035f * sen(fase * 1.3f) + 0.13f * nivel;
        final float turbulencia = turbulenciaAtual + 1.1f * nivel;
        final float giro = modo == Modo.PENSANDO ? 1.7f : 0.35f;
        final float fase1 = fase * 0.8f;
        final float fase2 = fase * 0.6f;
        final float fase3 = fase * 0.5f;
        final float fase4 = fase * 1.4f;
        final float ondaDeVoz = 0.9f * nivel;
        final float rotacaoDosAneis = fase * 0.35f;

        final float cor0r = paletaAtual[1][0], cor0g = paletaAtual[1][1], cor0b = paletaAtual[1][2];
        final float cor1r = paletaAtual[2][0], cor1g = paletaAtual[2][1], cor1b = paletaAtual[2][2];
        final float cor2r = paletaAtual[3][0], cor2g = paletaAtual[3][1], cor2b = paletaAtual[3][2];

        final float meioL = largura / 2f;
        final float meioA = altura / 2f;

        for (int py = 0; py < altura; py++) {
            final float wy = (py + 0.5f - meioA) * escala;
            final int linha = py * largura;
            for (int px = 0; px < largura; px++) {
                final float wx = (px + 0.5f - meioL) * escala;
                final float dx = wx - centroX;
                final float dy = wy - centroY;
                final float r = (float) Math.sqrt(dx * dx + dy * dy);

                float vermelho = 0, verde = 0, azul = 0;

                // Brilho que vaza para fora da esfera
                final float fora = r - raio;
                if (fora > -0.15f) {
                    float apagar = r < 1f ? 1f : Math.max(0f, (MEIO_QUADRO - r) / (MEIO_QUADRO - 1f));
                    float entrada = fora < 0f ? (fora + 0.15f) / 0.15f : 1f;   // sem degrau dentro da esfera
                    float halo = (float) Math.exp(-Math.max(fora, 0f) * 3.3f) * (0.42f + 0.5f * nivel) * apagar * entrada;
                    vermelho += cor0r * halo;
                    verde += cor0g * halo;
                    azul += cor0b * halo;
                }

                if (r < raio) {
                    // Gira as coordenadas (mais perto do centro, mais rápido)
                    float ang = giro * (1.25f - r);
                    float ca = cos(ang);
                    float sa = sen(ang);
                    float sx = dx * ca - dy * sa;
                    float sy = dx * sa + dy * ca;

                    // O cursor puxa o plasma na direção dele
                    float gx = cursorX - wx;
                    float gy = cursorY - wy;
                    float puxao = presenca * 0.38f / (1f + (gx * gx + gy * gy) * 2.4f);
                    sx += gx * puxao;
                    sy += gy * puxao;

                    float v = sen(sx * 3.9f + fase1 + turbulencia * sen(sy * 2.3f + fase2))
                            + sen(sy * 4.3f - fase3 + turbulencia * sen(sx * 1.9f + fase1))
                            + sen((sx + sy) * 3.0f + fase2)
                            + sen(r * 7f - fase4 + ondaDeVoz * 3f);
                    float soma = v * 0.25f;                  // -1..1
                    float veia = 1f - Math.abs(soma);        // 1 sobre as "veias" de energia
                    veia = veia * veia * veia;
                    v = 0.5f + soma * 0.5f;
                    v = v * 0.5f + veia * 0.5f;

                    for (int k = 0; k < ondasAtivas; k++) {
                        float ox = wx - ondaX[k];
                        float oy = wy - ondaY[k];
                        float od = (float) Math.sqrt(ox * ox + oy * oy);
                        float frente = ondaIdade[k] * 1.7f;
                        float distancia = od - frente;
                        float forca = (float) Math.exp(-Math.abs(distancia) * 5f - ondaIdade[k] * 1.1f);
                        v += 0.4f * sen(distancia * 14f) * forca;
                    }
                    v = v < 0 ? 0 : (v > 1 ? 1 : v);

                    int indice = (int) (v * 255f) * 3;
                    float pr = tabelaDeCores[indice];
                    float pg = tabelaDeCores[indice + 1];
                    float pb = tabelaDeCores[indice + 2];

                    // Mais claro no miolo, borda luminosa
                    float profundidade = 1f - r / raio;
                    float miolo = 0.62f + 0.45f * (float) Math.sqrt(profundidade);
                    float borda = r / raio;
                    borda = borda * borda;
                    borda = borda * borda * borda;
                    float aresta = Math.min(1f, (raio - r) / 0.035f);

                    float rr = pr * miolo + cor2r * borda * 0.45f;
                    float gg = pg * miolo + cor2g * borda * 0.45f;
                    float bb = pb * miolo + cor2b * borda * 0.45f;

                    // Reflexo na direção do cursor
                    if (presenca > 0.01f) {
                        float hx = wx - cursorX;
                        float hy = wy - cursorY;
                        float reflexo = presenca * 0.32f / (1f + (hx * hx + hy * hy) * 14f);
                        rr += cor2r * reflexo;
                        gg += cor2g * reflexo;
                        bb += cor2b * reflexo;
                    }

                    // Brilho extra pela voz
                    float ganho = 1f + 0.55f * nivel;
                    vermelho += rr * aresta * ganho;
                    verde += gg * aresta * ganho;
                    azul += bb * aresta * ganho;
                }

                // Anéis tracejados girando ao redor da esfera
                if (r > 1.1f && r < 1.5f) {
                    float[] aneis = ANEIS;
                    for (int k = 0; k < aneis.length; k += 3) {
                        float d = Math.abs(r - aneis[k] - 0.025f * nivel);
                        if (d < 0.022f) {
                            float angulo = (float) Math.atan2(dy, dx);
                            float tracos = sen(angulo * aneis[k + 1] + rotacaoDosAneis * aneis[k + 2]);
                            if (tracos > -0.15f) {
                                float forca = (1f - d / 0.022f) * Math.min(1f, (tracos + 0.15f) * 4f) * (0.5f + 0.4f * nivel);
                                vermelho += cor1r * forca;
                                verde += cor1g * forca;
                                azul += cor1b * forca;
                            }
                        }
                    }
                }

                pixels[linha + px] = empacotar(vermelho, verde, azul);
            }
        }
        desenharFaiscas(pixels, centroX, centroY, raio);
    }

    /** {raio, quantidade de traços, sentido/velocidade} de cada anel (todos dentro do quadro). */
    private static final float[] ANEIS = {1.18f, 18f, 1f, 1.30f, 30f, -1.4f, 1.41f, 9f, 0.7f};

    private void desenharFaiscas(int[] pixels, float centroX, float centroY, float raio) {
        float luzR = paletaAtual[3][0];
        float luzG = paletaAtual[3][1];
        float luzB = paletaAtual[3][2];
        for (int i = 0; i < PARTICULAS; i++) {
            float expansao = 1f + 0.1f * nivel;
            float bx = centroX + pRaio[i] * expansao * cos(pAngulo[i]);
            float by = centroY + pRaio[i] * expansao * sen(pAngulo[i]);

            // Perto do cursor, a faísca é atraída
            float gx = cursorX - bx;
            float gy = cursorY - by;
            float atracao = presenca * 0.42f / (1f + (gx * gx + gy * gy) * 1.6f);
            float x = bx + gx * atracao;
            float y = by + gy * atracao;

            float margem = Math.max(0f, Math.min(1f, (MEIO_QUADRO - Math.max(Math.abs(x), Math.abs(y))) / 0.2f));
            float brilho = (0.55f + 0.45f * sen(tempo * 2.2f + pFase[i])) * margem;
            float tamanho = pTamanho[i] * (largura / 320f) * (1f + 0.5f * nivel);
            int cx = Math.round(x / escala + largura / 2f);
            int cy = Math.round(y / escala + altura / 2f);
            int alcance = (int) Math.ceil(tamanho * 2.2f);
            for (int oy = -alcance; oy <= alcance; oy++) {
                int py = cy + oy;
                if (py < 0 || py >= altura) {
                    continue;
                }
                for (int ox = -alcance; ox <= alcance; ox++) {
                    int px = cx + ox;
                    if (px < 0 || px >= largura) {
                        continue;
                    }
                    float d2 = (ox * ox + oy * oy) / (tamanho * tamanho);
                    if (d2 > 5f) {
                        continue;
                    }
                    float intensidade = (float) Math.exp(-d2 * 1.2f) * brilho;
                    int atual = pixels[py * largura + px];
                    float r = ((atual >> 16) & 0xFF) + luzR * intensidade;
                    float g = ((atual >> 8) & 0xFF) + luzG * intensidade;
                    float b = (atual & 0xFF) + luzB * intensidade;
                    pixels[py * largura + px] = empacotar(r, g, b);
                }
            }
        }
    }

    private static int empacotar(float r, float g, float b) {
        int ri = r > 255f ? 255 : (r < 0f ? 0 : (int) r);
        int gi = g > 255f ? 255 : (g < 0f ? 0 : (int) g);
        int bi = b > 255f ? 255 : (b < 0f ? 0 : (int) b);
        int alfa = Math.max(ri, Math.max(gi, bi));
        return (alfa << 24) | (ri << 16) | (gi << 8) | bi;
    }

    /** Interpola escuro→médio→claro→quente em 256 passos. */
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
