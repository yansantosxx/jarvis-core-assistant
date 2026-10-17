"""Gera os diagramas do README (docs/imagens/*.png) com matplotlib.

Uso:  python docs/gerar_diagramas.py [pasta-de-saida]

Os diagramas descrevem o código como ele está; não são capturas de tela.
"""
import sys
from pathlib import Path

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.patches import FancyArrowPatch, FancyBboxPatch

FUNDO = "#060b17"
CAIXA = "#0d1a33"
BORDA = "#2f5fb3"
TEXTO = "#e6f0ff"
SUAVE = "#9db2d6"
CIANO = "#7fe3ff"
VERDE = "#2bd18a"
AMBAR = "#e0a030"
ROXO = "#a070ff"
VERMELHO = "#e06a6a"


def figura(largura, altura, titulo):
    fig, ax = plt.subplots(figsize=(largura, altura), dpi=120)
    fig.patch.set_facecolor(FUNDO)
    ax.set_facecolor(FUNDO)
    ax.set_xlim(0, largura * 10)
    ax.set_ylim(0, altura * 10)
    ax.axis("off")
    ax.text(largura * 5, altura * 10 - 3, titulo, ha="center", va="top", color=CIANO, fontsize=15, fontweight="bold")
    return fig, ax


def caixa(ax, x, y, w, h, titulo, linhas=(), cor=BORDA, tamanho=9.5):
    ax.add_patch(FancyBboxPatch((x, y), w, h, boxstyle="round,pad=0.4,rounding_size=2.2", fc=CAIXA, ec=cor, lw=1.6))
    topo = y + h - 2.6
    ax.text(x + w / 2, topo, titulo, ha="center", va="top", color=TEXTO, fontsize=tamanho + 1, fontweight="bold")
    for i, l in enumerate(linhas):
        ax.text(x + w / 2, topo - 4.2 - i * 3.3, l, ha="center", va="top", color=SUAVE, fontsize=tamanho - 1.5)


def seta(ax, x1, y1, x2, y2, cor=SUAVE, rotulo=None, curva=0.0):
    ax.add_patch(FancyArrowPatch((x1, y1), (x2, y2), arrowstyle="-|>", mutation_scale=14, color=cor, lw=1.6,
                                 connectionstyle=f"arc3,rad={curva}"))
    if rotulo:
        ax.text((x1 + x2) / 2, (y1 + y2) / 2 + 1.5, rotulo, ha="center", va="bottom", color=cor, fontsize=8)


def salvar(fig, pasta, nome):
    fig.savefig(pasta / nome, facecolor=FUNDO, bbox_inches="tight", pad_inches=0.3)
    plt.close(fig)
    print("gerado", nome)


def arquitetura(pasta):
    fig, ax = figura(17, 11, "Arquitetura do Jarvis")
    caixa(ax, 4, 88, 162, 14, "Interface JavaFX", ["plasma em malha · clique na tela para falar · orientação mínima (\"pesquisando na web...\") · menu", "prompt e conversa são opcionais (desligados por padrão)"], CIANO)
    caixa(ax, 4, 62, 162, 20, "JarvisApplicationService  (orquestra cada conversa)", [
        "1) comandos rápidos e pedidos por texto, sem modelo (ligar escuta, ensinar voz, aprovar exemplo)",
        "2) pesquisa na web: explícita ou sozinha (placar, cotação, ano, tendências)",
        "3) roteador escolhe os grupos de ferramentas  ·  4) General ou agentes respondem",
        "5) pós-processo: sem links, sem JSON de ferramenta, nova tentativa, fala natural"], BORDA)
    caixa(ax, 4, 30, 52, 26, "General + Tenentes", ["um modelo com só as", "ferramentas do assunto:", "Agenda, Demandas, GitHub,", "Memória, Pessoas, Ambiente,", "Lembretes, Arquivos, Web..."], VERDE)
    caixa(ax, 60, 30, 52, 26, "Coordenador + Agentes", ["Pesquisa · Casa e Agenda ·", "Memória e Pessoas", "(só quando o pedido toca", "em 2 ou mais assuntos)"], ROXO)
    caixa(ax, 116, 30, 50, 26, "Pesquisador persistente", ["busca, abre até 6 páginas,", "separa datas e valores,", "reformula e monta o dossiê", "(o modelo só escreve)"], AMBAR)
    caixa(ax, 4, 2, 78, 22, "Lâmpadas (uma acesa por peça)", ["Cérebro: Ollama qwen3:8b (padrão) · Claude · Groq", "Ouvido: whisper.cpp (CUDA) · Groq · OpenAI", "Voz: Piper · ElevenLabs", "modo privado: jarvis.privacidade.somente-local"], CIANO)
    caixa(ax, 88, 2, 78, 22, "Dados locais (data/privado, trancados)", ["memória · pessoas · diário (só palavras-chave)", "vozes conhecidas · ciclos · hábitos · finanças", "treino.jsonl (só o que você aprova)", "nenhum áudio é guardado"], VERDE)
    for x in (30, 86, 141):
        seta(ax, x, 62, x, 56.8)
    seta(ax, 43, 30, 43, 24.8)
    seta(ax, 127, 30, 127, 24.8)
    salvar(fig, pasta, "arquitetura.png")


def fluxo_de_voz(pasta):
    fig, ax = figura(17, 9, "Do clique à resposta falada")
    passos = [
        ("1  Clique", ["você fala; 1 s de", "silêncio envia"], CIANO),
        ("2  Whisper", ["whisper.cpp local", "vocabulário seu +", "correções de nomes"], BORDA),
        ("3  Quem falou?", ["dono · pessoa já", "apresentada · estranho", "só o dono ajusta", "o próprio perfil"], VERDE),
        ("4  Sem modelo", ["comandos rápidos", "ensinar voz", "pesquisa implícita"], AMBAR),
    ]
    x = 4
    for t, l, c in passos:
        caixa(ax, x, 56, 38, 24, t, l, c)
        x += 42
    seta(ax, 42.8, 68, 45.2, 68); seta(ax, 84.8, 68, 87.2, 68); seta(ax, 126.8, 68, 129.2, 68)
    passos2 = [
        ("5  Roteador", ["assunto → ferramentas", "1 assunto: General", "2+: agentes"], ROXO),
        ("6  Modelo", ["qwen3:8b local", "(/no_think)", "ou a lâmpada de nuvem"], BORDA),
        ("7  Pós-processo", ["tira links e JSON", "nova tentativa se", "vier vazio ou errado"], AMBAR),
        ("8  Fala natural", ["sem URL, markdown,", "emoji; Piper fala em", "trechos de 220 letras"], CIANO),
    ]
    x = 4
    for t, l, c in passos2:
        caixa(ax, x, 14, 38, 24, t, l, c)
        x += 42
    seta(ax, 42.8, 26, 45.2, 26); seta(ax, 84.8, 26, 87.2, 26); seta(ax, 126.8, 26, 129.2, 26)
    ax.plot([148, 148, 23], [56, 47, 47], color=SUAVE, lw=1.6)
    seta(ax, 23, 47, 23, 38.8)
    ax.text(85, 4, "escuta ambiente ligada: o microfone fica aberto e você chama por voz (\"Jarvis, ...\"); ruído como \"[Som de futebol]\" não conta como fala; o pedido sai em no máximo 25 s",
            ha="center", color=SUAVE, fontsize=8.5)
    salvar(fig, pasta, "fluxo-de-voz.png")


def agentes(pasta):
    fig, ax = figura(15, 9.5, "Agentes nativos e o Coordenador")
    caixa(ax, 50, 74, 50, 14, "Coordenador", ["decide: 1 assunto = resposta direta", "2 ou mais = agentes especialistas"], ROXO)
    caixa(ax, 4, 38, 44, 26, "Pesquisa", ["lê várias páginas e", "entrega o dado exato", "(web)"], AMBAR)
    caixa(ax, 53, 46, 44, 18, "Memória e Pessoas", ["memória · pessoas · documentos", "(em paralelo com a Pesquisa)"], VERDE)
    caixa(ax, 102, 38, 44, 26, "Casa e Agenda", ["agenda · lembretes · ambiente", "demandas · finanças · arquivos", "GitHub · pontes externas", "espera a Pesquisa"], CIANO)
    caixa(ax, 40, 6, 70, 22, "Resposta final", ["uma chamada sem ferramentas escreve a fala", "a partir dos relatórios dos agentes", "se um agente falha, a resposta diz o motivo"], BORDA)
    for x in (26, 75, 124):
        seta(ax, 75, 74, x, 64.8, SUAVE)
    seta(ax, 48.6, 41, 101.4, 41, AMBAR)
    ax.text(62, 42.3, "dado achado", ha="center", va="bottom", color=AMBAR, fontsize=8)
    seta(ax, 26, 38, 55, 28.8, SUAVE)
    seta(ax, 75, 46, 75, 28.8, SUAVE)
    seta(ax, 124, 38, 95, 28.8, SUAVE)
    ax.text(75, 1, "cada agente tem a própria memória curta (8 mensagens) e só as ferramentas do seu papel; nativo, sem framework externo",
            ha="center", color=SUAVE, fontsize=8.5)
    salvar(fig, pasta, "agentes.png")


def ajuste_fino(pasta):
    fig, ax = figura(17, 7.5, "Ajuste fino local (os dados não saem do computador)")
    passos = [
        ("Você conversa", ["\"essa resposta foi boa\"", "ou \"a resposta certa", "seria: ...\""], CIANO, "testado"),
        ("treino.jsonl", ["data/privado", "só o que você aprova", "(200 a 500 bons)"], VERDE, "testado"),
        ("preparar.py", ["tira duplicados", "90% treino · 10%", "validação"], VERDE, "testado"),
        ("treinar.py", ["Unsloth · QLoRA 4 bits", "Qwen3-4B (cabe em 8 GB)", "rank 16 · 2 épocas"], AMBAR, "nunca executado"),
        ("Ollama", ["GGUF → ollama create", "JARVIS_OLLAMA_MODEL", "comparar com o qwen3:8b"], BORDA, "a conferir"),
    ]
    x = 3
    for t, l, c, estado in passos:
        caixa(ax, x, 28, 30, 22, t, l, c, 9)
        ax.text(x + 15, 23, estado, ha="center", color=VERMELHO if "nunca" in estado else VERDE if estado == "testado" else AMBAR, fontsize=8.5)
        x += 33
    for i in range(4):
        seta(ax, 3 + 30 + 33 * i + 0.3, 39, 3 + 33 * (i + 1) - 0.3, 39)
    ax.text(85, 8, "ajuste fino molda estilo e formato; não substitui um modelo maior e não é bom para ensinar fatos (para isso: memória e pesquisa)",
            ha="center", color=SUAVE, fontsize=9)
    salvar(fig, pasta, "ajuste-fino.png")


if __name__ == "__main__":
    saida = Path(sys.argv[1] if len(sys.argv) > 1 else "docs/imagens")
    saida.mkdir(parents=True, exist_ok=True)
    arquitetura(saida)
    fluxo_de_voz(saida)
    agentes(saida)
    ajuste_fino(saida)
