package com.jarvis.domain.voice;

/**
 * Transforma uma fala em voz de máquina, no estilo de um exterminador do futuro: grave (a taxa de reprodução já
 * vem mais baixa do Piper), metálica, dura e sem calor humano. Quatro passos sobre o PCM de 16 bits:
 * modulação em anel grave (o zumbido de motor), dois filtros em pente (a ressonância de lata), redução de
 * taxa e de bits (o grão digital) e saturação suave (a aspereza). Tudo em Java puro, sem biblioteca.
 */
public final class EfeitoRobotico {

    private static final double FREQUENCIA_DO_ANEL_HZ = 62.0;
    private static final double[] ATRASOS_DO_PENTE_MS = {9.0, 4.3};
    private static final double[] GANHOS_DO_PENTE = {0.52, 0.30};

    private final double intensidade;

    /** @param intensidade 0 (voz sem efeito) a 1 (máquina pura) */
    public EfeitoRobotico(double intensidade) {
        this.intensidade = Math.max(0, Math.min(1, intensidade));
    }

    public AudioFala aplicar(AudioFala fala) {
        if (intensidade <= 0) {
            return fala;
        }
        byte[] pcm = fala.pcm();
        int n = pcm.length / 2;
        double[] x = new double[n];
        double pico = 1;
        for (int i = 0; i < n; i++) {
            x[i] = (short) ((pcm[2 * i] & 0xFF) | (pcm[2 * i + 1] << 8));
            pico = Math.max(pico, Math.abs(x[i]));
        }
        int taxa = fala.taxaDeAmostragemHz();
        double[] y = new double[n];

        // 1) modulação em anel grave: mistura o sinal com ele mesmo multiplicado por uma onda lenta
        double mistura = 0.55 * intensidade;
        for (int i = 0; i < n; i++) {
            double onda = Math.sin(2 * Math.PI * FREQUENCIA_DO_ANEL_HZ * i / taxa);
            y[i] = x[i] * (1 - mistura) + x[i] * onda * mistura;
        }

        // 2) filtros em pente com realimentação: a ressonância metálica de uma voz dentro de uma lata
        for (int p = 0; p < ATRASOS_DO_PENTE_MS.length; p++) {
            int atraso = Math.max(1, (int) Math.round(taxa * ATRASOS_DO_PENTE_MS[p] / 1000.0));
            double ganho = GANHOS_DO_PENTE[p] * intensidade;
            double[] saida = new double[n];
            for (int i = 0; i < n; i++) {
                saida[i] = y[i] + (i >= atraso ? ganho * saida[i - atraso] : 0);
            }
            y = saida;
        }

        // 3) grão digital: segura cada amostra por duas (metade da taxa) e quantiza em menos bits
        int bits = (int) Math.round(16 - 7 * intensidade);   // 9 bits na intensidade máxima
        double passo = Math.pow(2, 16 - bits);
        for (int i = 0; i < n; i++) {
            double segurada = (i & 1) == 1 && intensidade > 0.3 ? y[i - 1] : y[i];
            y[i] = Math.round(segurada / passo) * passo;
        }

        // 4) saturação suave e normalização para o mesmo volume de antes
        double maior = 1;
        for (int i = 0; i < n; i++) {
            y[i] = Math.tanh(y[i] / (pico * 0.8)) * pico;
            maior = Math.max(maior, Math.abs(y[i]));
        }
        double ajuste = pico * 0.95 / maior;
        byte[] saida = new byte[pcm.length];
        for (int i = 0; i < n; i++) {
            int v = (int) Math.max(-32768, Math.min(32767, Math.round(y[i] * ajuste)));
            saida[2 * i] = (byte) (v & 0xFF);
            saida[2 * i + 1] = (byte) ((v >> 8) & 0xFF);
        }
        return new AudioFala(saida, taxa);
    }
}
