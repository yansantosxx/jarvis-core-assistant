<h1 align="center">J.A.R.V.I.S.</h1>

<p align="center">
  Assistente desktop em Java, <b>local e privado</b>: conversa por voz, usa ferramentas de verdade e não inventa o que não sabe.
</p>

<p align="center">
  <img alt="Java 21" src="https://img.shields.io/badge/Java-21-orange">
  <img alt="Spring Boot 3.5.13" src="https://img.shields.io/badge/Spring%20Boot-3.5.13-6DB33F">
  <img alt="LangChain4j 1.22.0" src="https://img.shields.io/badge/LangChain4j-1.22.0-1C3C3C">
  <img alt="JavaFX" src="https://img.shields.io/badge/UI-JavaFX-3a7bd5">
  <img alt="732 testes" src="https://img.shields.io/badge/testes-732%20unit%C3%A1rios-brightgreen">
  <img alt="Local primeiro" src="https://img.shields.io/badge/IA-local%20primeiro-blueviolet">
</p>

<p align="center">
  <a href="#in%C3%ADcio-r%C3%A1pido">Início rápido</a> ·
  <a href="#como-usar">Como usar</a> ·
  <a href="#o-que-o-jarvis-faz">O que faz</a> ·
  <a href="#seus-dados-e-privacidade">Privacidade</a> ·
  <a href="#configura%C3%A7%C3%A3o">Configuração</a> ·
  <a href="#arquitetura">Arquitetura</a> ·
  <a href="#problemas-comuns">Problemas</a>
</p>

---

## Índice

- [Visão geral](#visão-geral)
- [Estado atual](#estado-atual)
- [Início rápido](#início-rápido)
- [Como usar](#como-usar)
- [O que o Jarvis faz](#o-que-o-jarvis-faz)
- [Interface e voz](#interface-e-voz)
- [Inteligência](#inteligência)
- [Seus dados e privacidade](#seus-dados-e-privacidade)
- [Ferramentas do dia a dia](#ferramentas-do-dia-a-dia)
- [Instalação detalhada (Windows 11)](#instalação-detalhada-windows-11)
- [Configuração](#configuração)
- [Arquitetura](#arquitetura)
- [Segurança](#segurança)
- [Problemas comuns](#problemas-comuns)
- [Verificação e limites honestos](#verificação-e-limites-honestos)
- [Roadmap](#roadmap)
- [Apêndice: formato do `demandas.json`](#apêndice-formato-do-demandasjson)

## Visão geral

Um **General** conversa com você e aciona **Tenentes** (grupos de ferramentas: agenda, lembretes, memória, pessoas, finanças, arquivos, web, sandbox e outros). Quando o pedido toca em vários assuntos, **agentes especialistas** trabalham juntos, coordenados. A interface é um **personagem de fliperama de quatro dimensões** numa cidade cyberpunk em tela cheia, com a forma 4D antiga em miniatura que só aparece dentro dele quando pensa: clique em qualquer lugar e fale (1 segundo de silêncio envia).

| Princípio | Na prática |
|---|---|
| **Local primeiro** | Cérebro no Ollama (`qwen3:8b`, ou `qwen3:14b` se a sua máquina aguentar), ouvido no whisper.cpp, voz no Piper. Nada sai do computador por padrão. |
| **Nuvem só se você quiser** | Claude, Groq, OpenAI e ElevenLabs existem como "lâmpadas", com a sua chave. O modo privado (`jarvis.privacidade.somente-local: true`) bloqueia todas. |
| **Honesto** | Diz o que não sabe, não pode ou não rodou. A resposta de uma ferramenta é a verdade; o modelo não completa com invenção. |
| **Seus dados trancados** | Tudo que é pessoal fica em `data/privado/`, protegido para o seu usuário e fora do Git. |
| **Agentes nativos** | A lógica é do próprio projeto, sem framework de agentes de terceiros. |

> **Sobre as imagens.** O personagem é renderizado pelo mesmo motor do aplicativo (`PersonagemVivo`); a moldura (frase de orientação, balões, menu) é uma composição em Java2D e os diagramas vêm de `docs/gerar_diagramas.py`. **Nenhuma é captura de tela do JavaFX**; a aparência real você confere ao rodar. As imagens do visual antigo estão em `docs/imagens/antigas/`.

![Arquitetura do Jarvis](docs/imagens/arquitetura.png)

## Estado atual

| Área | Como está |
|---|---|
| Cérebro | Ollama com `qwen3:8b` (padrão, cabe inteiro na RTX 4060 Ti de 8 GB) ou `qwen3:14b` (roda, com parte na RAM, mais lento: use `JARVIS_OLLAMA_TIMEOUT=300`). Contexto de 16384 tokens. Claude e Groq disponíveis, com chave. |
| Conversa | Roteador sem modelo escolhe as ferramentas; comandos como "calar", "o que você faz?" e "quem sou eu?" respondem direto do código; objetivos viram plano com lembrete. |
| Memória e pessoas | Memória de longo prazo, conhecimento (RAG), pessoas e escuta ambiente. Hábitos só aparecem com muita evidência. |
| Ferramentas | Agenda, demandas, lembretes, arquivos (lê PDF, Word, prints e fotos), finanças, propostas em PDF, web, GitHub, pontes MCP, texto e contas exatos, resumo do dia e **sandbox em Docker**. |
| Segurança | **Porteiro em código:** depois de ler web, arquivo ou e-mail, ações que executam, movem, apagam, enviam ou mexem em dinheiro só rodam com sua confirmação ("sim") numa nova mensagem, inclusive as das pontes MCP. |
| Voz | Whisper com vocabulário seu; Piper em trechos curtos com efeito de robô opcional; botão **Calar**, tecla Esc. |
| Interface | Drone cyberpunk em tela cheia (cabeça blindada, olho de varredura, vocoder, HUD de dados, rastro de falha digital, absorve bits), tesseract que só aparece quando ele pensa, cenário próprio para cada estado, cidade com letreiros de néon, chuva e chão de grade; sem prompt por padrão. |
| Treino | Coleta de exemplos aprovados ou corrigidos por você e scripts de QLoRA (`treino/`). |
| Verificação | **732 testes unitários** (240 classes de produção, 101 de teste), rodados fora do Maven. |

**Nunca rodou de verdade a partir do ambiente de desenvolvimento:** JavaFX, Ollama, microfone, Whisper, Piper, internet, Docker, `scripts/*.ps1` no Windows, `treino/treinar.py` e as pontes MCP. Tudo isso foi testado com versões simuladas; a conferência final é na sua máquina (veja [Verificação e limites honestos](#verifica%C3%A7%C3%A3o-e-limites-honestos)).

## Início rápido

No Windows 11, em um PowerShell:

```powershell
winget install EclipseAdoptium.Temurin.21.JDK
winget install Apache.Maven
winget install Ollama.Ollama
# feche e abra o terminal, depois:
git clone https://github.com/yansantosxx/jarvis-core-assistant.git
cd jarvis-core-assistant
powershell -ExecutionPolicy Bypass -File scripts\instalar-local.ps1   # Piper, whisper.cpp e modelos (~6 GB)
powershell -ExecutionPolicy Bypass -File scripts\iniciar.ps1          # sobe o ouvido local e abre o Jarvis
```

Para usar o modelo maior:

```powershell
$env:JARVIS_OLLAMA_MODEL = "qwen3:14b"
$env:JARVIS_OLLAMA_TIMEOUT = "300"
.\scripts\iniciar.ps1
```

Detalhes, instalação à mão e dicas para placa de 8 GB estão em [Instalação detalhada](#instala%C3%A7%C3%A3o-detalhada-windows-11).

## Como usar

- **Falar:** clique na tela (ou no botão **Falar**, com o prompt ligado no menu), fale e fique 1 segundo em silêncio. A resposta vem por voz e, se o prompt estiver ligado, no chat.
- **Digitar:** ligue *Prompt e conversa* no menu e escreva; Enter envia.
- **Calar:** botão **Calar** (aparece enquanto ele fala), tecla **Esc**, ou "cala a boca", "silêncio", "para de falar". Clicar na tela não corta a fala.
- **Tela cheia:** F11. O botão de três linhas abre o menu (interruptores, voz, escuta ambiente).
- **Primeira vez:** diga "meu nome é ..." para ele guardar quem você é (vale depois de reabrir) e "faça o teste de inteligência" para medir o modelo.

Exemplos que funcionam:

| Você diz | Ele faz |
|---|---|
| "o que tenho na agenda hoje?" | consulta a agenda |
| "me lembra de pagar a luz amanhã às 9h" | cria o lembrete |
| "gastei 35,90 no mercado" | registra a despesa |
| "quero vender meu carro" | pesquisa como se faz, grava a meta e marca o primeiro passo |
| "quem sou eu?" / "o que você faz?" | responde direto do que está guardado, sem inventar |
| "pesquisa a cotação do dólar" | abre várias páginas e traz o dado com a fonte |
| "roda um python que soma de 1 a 100" | executa na sandbox (precisa do Docker) |
| "escreva cachorro de trás para frente" | inverte com ferramenta, sem errar letra |
| "faz um orçamento para a Padaria Pão e Prosa" | entrevista e gera o PDF |
| "crie um repositório privado chamado teste" | confirma nome e visibilidade e cria |

## O que o Jarvis faz

Cada Tenente é um grupo de ferramentas. O roteador entrega no máximo 3 por mensagem (um modelo local pequeno escolhe bem entre poucas ferramentas e erra entre muitas).

| Tenente | Para quê | Detalhes |
|---|---|---|
| Agenda | ver, marcar e cancelar compromissos (dados de exemplo em memória) | [Inteligência](#general-tenentes-e-roteador) |
| Demandas | listar e mudar status (`data/demandas.json`) | [Apêndice](#ap%C3%AAndice-formato-do-demandasjson) |
| GitHub | criar repositório, com confirmação | [Como usar](#como-usar) |
| Memória | guardar e esquecer o que você conta sobre você | [Memória](#mem%C3%B3ria-de-longo-prazo-tenente-mem%C3%B3ria) |
| Conhecimento | responder com base nos seus documentos (RAG) | [Conhecimento](#conhecimento-rag-sobre-os-seus-documentos-tenente-conhecimento) |
| Pessoas | fichas, arquétipos, costumes e interações | [Pessoas](#as-pessoas-ao-seu-redor-tenente-pessoas) |
| Ambiente | escuta ambiente, quem falou, rotinas | [Escuta ambiente](#escuta-ambiente-tenente-ambiente) |
| Lembretes | avisos com hora, repetição e hábitos | [Lembretes](#lembretes-e-h%C3%A1bitos-tenente-lembretes) |
| Arquivos | listar, ler, buscar e organizar uma pasta | [Arquivos](#arquivos-tenente-arquivos) |
| Finanças | gastos, receitas e limites | [Finanças](#finan%C3%A7as-tenente-finan%C3%A7as) |
| Documentos | orçamentos e propostas em PDF | [Documentos](#or%C3%A7amentos-e-propostas-em-pdf-tenente-documentos) |
| Análise | quanto o Jarvis está aprendendo | [Análise](#quanto-o-jarvis-est%C3%A1-aprendendo-tenente-an%C3%A1lise) |
| Web | pesquisa persistente e leitura de páginas | [Web](#pesquisa-na-web-tenente-web) |
| **Sandbox** | roda código numa caixa isolada (Docker) | [Sandbox](#sandbox-tenente-sandbox) |
| Externo | ferramentas de servidores MCP (desligado por padrão) | [Pontes MCP](#pontes-mcp-tenente-externo) |

**O que ele não faz:** vender, comprar, pagar, publicar anúncio em site, ver banco ou extrato, apagar arquivos. Isso é dito por ele mesmo quando você pergunta "o que você faz?".

## Interface e voz

### Como a interface funciona

A tela é o **personagem do Jarvis** no cenário. Sem prompt, uma frase discreta no pé orienta: "clique na tela para falar", "ouvindo... clique para enviar", "pesquisando na web...", "agentes trabalhando...", "respondendo...". Um clique enquanto ele pensa ou fala não faz nada: para cortar a fala use **Calar** ou **Esc**.

![Tela sem prompt, só o personagem e a frase de orientação](docs/imagens/interface-sem-prompt.png)

**Privacidade:** por padrão tudo roda local e as lâmpadas de nuvem só acendem se você escolher e der a chave. Com `jarvis.privacidade.somente-local: true`, nenhum modelo externo é aceito, mesmo com chave: as lâmpadas de nuvem aparecem indisponíveis ("modo privado") e o Ollama, o whisper.cpp e o modelo de embeddings só abrem em endereço local.

O personagem e o **cenário inteiro** mudam conforme o estado do Jarvis (a troca é suave e vem com uma falha na imagem):

![Os cinco estados do personagem: ocioso, ouvindo, pensando, falando e pesquisando](docs/imagens/personagem-estados.png)

| Estado | Cor | Personagem | Cenário |
|---|---|---|---|
| Ocioso | ciano e magenta | patrulha flutuando (às vezes rente ao chão), o olho varre a fenda do visor, caça os bits que caem do céu | cidade com chuva, letreiros e **carros voadores** cruzando o céu |
| Ouvindo (você falando) | verde ácido | vem para a frente da tela e cresce, o olho abre e trava no centro, ondas de captação entram pelos lados | **espectro do microfone** no horizonte e uma onda de voz chegando dos dois lados; a chuva desacelera |
| Pensando (a IA trabalhando) | ultravioleta | o **círculo 4D** (tesseract) aparece dentro do corpo, no centro, girando atrás do vidro; ecos 4D tremem em volta | a cidade escurece e uma **rede de neurônios** manda pulsos de luz para ele; a chuva de dados acelera |
| Falando (Jarvis respondendo) | âmbar e vermelho | a boca de LED vira equalizador com o volume da voz, anéis de som saem dela | **refletores** varrem o palco, letreiro **ON AIR** e o **espectro da voz** sobe pelo chão; a chuva quase para |
| Pesquisando (buscando na web) | azul de rede e verde-água | o círculo some e o olho varre a fenda de ponta a ponta, rápido | **páginas da web** voando pelo céu com a linha sendo lida, **radar** girando e uma linha de varredura descendo; "QUERY>WWW" e contador de resultados |

O círculo 4D **não fica mais à mostra o tempo todo**: ele só aparece, no centro do corpo, enquanto o Jarvis pensa, e some assim que o pensamento acaba. O estado "pesquisando" é ligado ao progresso real: quando o Jarvis avisa que está pesquisando na web, o cenário muda sozinho.

**O personagem.** É um desenho original: a cabeça de um drone de rua, blindada e angular, com queixo afilado, aletas e antenas, em metal preto fosco com placas, costuras de luz e uma faixa de alerta. No rosto, uma fenda de visor em V com **um olho só**, um segmento de luz que varre a fenda como um scanner e segue para onde ele vai ou para onde você clicou. No queixo, uma **grade de vocoder** que vira onda quando ele fala. Ao lado, um **HUD** em letras de pixel ("JARVIS [IDLE]", o estado e quantos dados ele já absorveu). Ele é uma fatia de um ser de 4 dimensões: quando corre, aparecem **ecos coloridos** atrás dele. Voa com dois bocais de propulsão que soltam fagulhas e deixa um **rastro de falha digital**, blocos que escorregam e mudam de cor antes de sumir.

**Clique.** Longe dele, caem **bits** (0 e 1 de néon) no ponto e aparece uma marca de losango; ocioso, ele corre até lá e absorve cada um (o vocoder pisca e, às vezes, a imagem falha). Em cima dele, ele **trava a mira**: o olho vira uma cruz, o HUD mostra "[LOCK]", a imagem dá uma falha e ele espalha bits. O clique nunca interrompe a fala: para isso continuam **Calar**, **Esc** e "cala a boca".

**Cenário.** Céu escuro com estrelas, chuva de dados e **chuva inclinada**, uma **cidade** no horizonte com janelas e **letreiros de néon** que falham como lâmpada velha e se refletem no chão molhado, e um **chão de grade de néon** em perspectiva que rola (mais rápido quando ele pensa) e acende embaixo do personagem. Por cima, linhas de varredura, canais de cor separados e uma falha digital rápida de vez em quando.

Os quadros acima foram gerados pelo próprio motor (`PersonagemVivo`), sem janela. **Não testado:** a animação dentro da janela JavaFX no seu PC; aqui só vi quadros e um vídeo gerados pelo motor.

**F11** alterna a tela cheia; o botão de três linhas abre e fecha o menu com interruptores, voz e escuta ambiente.

| Pesquisando na web | Com o prompt ligado (menu) |
|---|---|
| ![Estado pensando, com a frase "pesquisando na web..."](docs/imagens/interface-pesquisando.png) | ![Prompt e conversa em balões](docs/imagens/interface-com-prompt.png) |

O menu (três linhas) guarda as lâmpadas, a escuta ambiente, a voz e o interruptor *Prompt e conversa*:

![Menu com as lâmpadas e o interruptor do prompt](docs/imagens/interface-menu.png)

### Os interruptores (lâmpadas)

Cada peça do Jarvis tem um interruptor com várias lâmpadas. **Só uma fica acesa por vez.** O painel à direita da janela mostra todas; clique para trocar.

| Peça | Para que serve | Lâmpadas (a primeira é a padrão) |
|---|---|---|
| **Cérebro** | modelo de linguagem | **Ollama** (`qwen3:8b`, local) · Claude (nuvem) · Groq (nuvem) |
| **Ouvido** | transcrição da sua fala | **whisper.cpp** (local) · Groq Whisper (nuvem) · OpenAI Whisper (nuvem) |
| **Voz** | fala do Jarvis | **Piper** (local) · ElevenLabs (nuvem) |

- A barra **verde** ao lado do nome marca opções grátis e locais; a **âmbar**, opções de nuvem (usam sua chave).
- Uma lâmpada **apagada e esmaecida** está indisponível agora (ex.: falta a chave, o Ollama não está aberto, o modelo não foi baixado). Passe o mouse para ver o motivo; se tentar acendê-la, o Jarvis explica no chat e **mantém a lâmpada atual acesa**.
- O botão **Verificar de novo** refaz as verificações (por exemplo, depois de abrir o Ollama).
- O painel fica travado enquanto o Jarvis está ouvindo, pensando ou falando.
- A troca vale já na próxima mensagem, e a memória da conversa continua.

### Falar com o Jarvis

![Do clique à resposta falada](docs/imagens/fluxo-de-voz.png)

- **Clique na tela** (padrão, sem prompt) ou **botão Falar** (com o prompt ligado; escuta ambiente desligada): fale e fique **1 segundo em silêncio**; o pedido é enviado sozinho (ou clique em Parar). O tempo muda em `jarvis.ambiente.silencio-segundos`.
- **Escuta ambiente ligada**: o microfone já está aberto, então o botão Falar fica desligado (os dois brigavam pelo microfone e davam erro). O jeito é chamar por voz: diga **"Jarvis, ..."**, continue falando o pedido (pausas curtas são aceitas) e fique 1 segundo em silêncio. O Jarvis responde por voz.
- Para ouvir o chamado, o Jarvis transcreve, **só no seu computador**, as falas que são suas ou que ele não consegue distinguir; o texto não é guardado, só é usado se começar com "Jarvis". Falas de outras pessoas seguem a regra de sempre (só palavras-chave).
- O reconhecimento às vezes escreve o nome errado ("já avisou", "Jarves"). Há uma dica ao Whisper (`jarvis.ouvido.dica`) e um corretor que troca essas variantes por "Jarvis".
- Marcações que o Whisper escreve para ruído ("[Som de futebol]", "(música)") não contam como fala: não estendem o pedido nem entram nele. Mesmo com barulho ao fundo, o pedido sai no máximo 25 s depois do chamado. Se o envio demora, veja antes se o Whisper está na CPU: o log do `whisper-server` mostra `CUDA` quando usa a placa; sem isso, rode `scripts\instalar-local.ps1` de novo (troca para a versão CUDA).
- **Ainda não verificado de verdade**: a detecção de silêncio e o chamado por voz foram testados com sons sintéticos e relógios de teste, não com o seu microfone.

### Reconhecimento de palavras

- **Modelo maior:** o instalador agora baixa o `ggml-large-v3-turbo-q5_0.bin` (574 MB), bem mais preciso em português que o `small`, e o whisper.cpp **com CUDA** (placa NVIDIA; cerca de 670 MB) para continuar rápido. Sem placa NVIDIA ou se a versão CUDA não abrir: `scripts\instalar-local.ps1 -OuvidoNaCpu`. O `iniciar.ps1` usa o melhor modelo instalado.
- **Vocabulário seu:** os nomes das pessoas cadastradas e a lista `jarvis.ouvido.vocabulario` (times, lugares, gírias) vão como dica ao Whisper, e grafias quase certas ("Natalia", "Natalie") voltam ao nome certo ("Natália"). Correções fixas em `jarvis.ouvido.correcoes`, no formato `"errado=>certo"`.
- **Limite:** não foi medido com a sua voz; palavras raras ou ditas com ruído ainda podem errar.

### Escolher a voz

No painel, **VOZ DO JARVIS** tem uma lista com as vozes do Piper instaladas; ao escolher, ele diz uma frase de teste e a escolha fica guardada para as próximas vezes (`data/privado/voz.json`). Também dá para falar ou digitar: "troque a voz para o cadu", "quais vozes você tem?".

A voz padrão é o **Cadu**. O instalador também baixa **Faber, Jeff e Edresson** (cerca de 60 MB cada; `-SoACadu` baixa só o Cadu), e todas aparecem no menu. Se você já tinha instalado antes, rode `scripts\instalar-local.ps1` de novo: ele só baixa o que falta.

**Vozes femininas.** O Piper não tem nenhuma voz feminina em português (as pastas `pt_BR` e `pt_PT` do repositório só têm vozes masculinas: cadu, faber, jeff, edresson e tugão). Por isso o Jarvis também lista as **vozes de português instaladas no Windows** (por exemplo a Maria, do pt-BR), que falam localmente, sem rede, e aparecem no menu como "Maria (Windows, feminina)". Elas só existem se o Windows as tiver: veja em Configurações > Hora e idioma > Fala > Adicionar vozes. A qualidade dessas vozes é mais robótica que a do Piper, e o ajuste de tom não vale para elas. Para uma voz feminina de alta qualidade, a lâmpada ElevenLabs (nuvem, com chave) tem várias. Não consegui testar o Windows daqui: a lista e a fala foram verificadas só com um PowerShell simulado.

Qualquer outra voz do Piper (`.onnx` mais `.onnx.json`, em [rhasspy/piper-voices](https://huggingface.co/rhasspy/piper-voices)) colocada em `tools\piper\voices\` aparece na lista sozinha. Os nomes e links eu conferi na Hugging Face, mas **não ouvi nenhuma voz**: a qualidade de cada uma você avalia aí.

#### Voz mais grave ou mais aguda

`jarvis.voz.piper.tom` (no `application.yml`) muda o tom da voz do Piper: **1.0** é a voz natural, **0.86** (padrão) é grave e imponente, **0.85** é bem grave, acima de 1 fica mais aguda. O ritmo da fala se mantém. Cada voz pronuncia o "r" de um jeito, então vale testar todas. Não consigo ouvir daqui: o ajuste fino é por ouvido.

#### Voz de robô (exterminador)

Por cima de qualquer voz (Piper, ElevenLabs...) o Jarvis aplica um efeito metálico: modulação em anel de 62 Hz, eco curto de pente, grão de baixa resolução e saturação. Ajuste com `jarvis.voz.robotica.intensidade` (0 a 1, padrão `0.75`; env `JARVIS_VOZ_ROBOTICA_INTENSIDADE`) e desligue com `jarvis.voz.robotica.ativa: false` (env `JARVIS_VOZ_ROBOTICA=false`). Os testes provam que o efeito cria energia metálica nova e não estoura o volume, mas **eu não consigo ouvir daqui**: se ficar áspero demais ou fraco demais, mexa na intensidade e no `piper.tom`.

### Calar e fala curta

Enquanto ele fala, o botão Falar vira **Calar**; a tecla **Esc** também corta a fala (e ainda sai da tela cheia); e por texto ou voz vale "cala a boca", "silêncio", "para de falar", "chega". O clique na tela continua sem cortar a resposta.

A voz fala no máximo umas 420 letras; resposta com tabela ou relatório só abre o assunto e termina com "Os detalhes estão na tela". Com a escuta ambiente, quem fala com ele recebe resposta de uma ou duas frases, sem puxar assunto.

### Volume dos outros programas

Quando você fala com o Jarvis por voz, ele **abaixa o volume dos outros programas** do PC (música, vídeo) enquanto grava, pensa e responde, e devolve ao normal no fim. Se algo travar, uma trava de segurança restaura sozinha em 2 minutos, e fechar o Jarvis também restaura. Configuração em `jarvis.audio.atenuacao` (`ativo`, `nivel` = 0,2 deixa os outros em 20%). O volume do próprio Jarvis não muda. Só Windows; em outros sistemas não faz nada.

**Limite honesto:** a parte que conversa com o áudio do Windows é o script `scripts/volume-apps.ps1` (Core Audio via PowerShell). O lado Java está testado com um processo falso; o script em si **não foi compilado nem executado** (não há Windows nem C# no ambiente de desenvolvimento). Se ele falhar no seu PC, o Jarvis segue funcionando sem atenuar e registra o aviso no log; me mande a mensagem de erro.

### Visual ciberpunk e tabelas

O visual é ciberpunk sujo: tons de fuligem e ferrugem, neon ciano, magenta e amarelo ácido, cantos retos, fonte monoespaçada (`jarvis.css`, bloco final). Respostas com tabela markdown (`| a | b |`) viram um painel holográfico que se inclina em direção ao mouse (3D), entra linha por linha e deixa o texto longo recolhido atrás de `[+] TEXTO`. A voz ignora as tabelas. Os relatórios de aprendizado ("quanto você aprendeu?", "vale a pena continuar o treinamento?") já saem em tabela. A personalidade do Jarvis passou a ser bruta e seca (`prompts/base.txt`, regra 14). Esta parte **não foi vista rodando**: o ambiente de desenvolvimento não tem JavaFX; só a lógica das tabelas foi testada.

### O personagem (renderização)

`PersonagemVivo` é um renderizador por software em Java puro (quadro interno de 252 px de altura com a proporção da janela, esticado com suavização; o fundo e o acabamento são calculados em paralelo). Ele desenha o cenário, o cenário de cada estado, o rastro, os bits, os ecos, o corpo, o rosto e os anéis, e cola dentro do corpo, só quando ele pensa, o quadro de um `PlasmaVivo` de 64×64. Entradas: modo, nível de voz e cliques. Medido aqui, em 640×252 numa CPU de 2 núcleos, ficou em cerca de **7 ms por quadro**; no seu PC deve sobrar. Se ficar pesado, reduza `ALTURA_INTERNA` em `PlasmaView`. Como não depende do JavaFX, é testado sem interface gráfica (posição, caça aos bits, rastro, boca, forma 4D só ao pensar, cenário de cada estado) e gera as imagens deste README. O `PlasmaEngine` (esfera) continua só para o gerador de imagens antigo.

### Threads

Nada que bloqueie roda na thread do JavaFX. O `MainController` envia IA, rede, microfone, áudio e verificações das lâmpadas para um `Task` em thread de segundo plano; os callbacks voltam para a thread da interface. O plasma é desenhado por um `AnimationTimer` e consulta o volume do microfone e do reprodutor (valores `volatile`) a cada quadro, sem bloquear.

## Inteligência

### Cérebro e modelos

O padrão é o `qwen3:8b` (uns 5,2 GB, cabe inteiro na placa de 8 GB). O `qwen3:14b` falhou uma vez no seu PC com `CUDA_Host` (o Ollama não reservou memória fixa para as camadas que não cabem) e depois rodou; é **mais lento**, porque parte vai para a RAM, e por isso existe `JARVIS_OLLAMA_TIMEOUT` (use 300). Ele costuma errar menos ao escolher ferramentas, mas **não medi isso aqui**: o jeito de saber é o teste de inteligência (8b contra 14b).

O qwen3 "pensa" antes de responder, o que é lento demais por voz: o Jarvis acrescenta `/no_think` quando o modelo começa com `qwen3` e remove blocos `<think>`. Em conversa livre ou pergunta que pede conta, comparação, análise, "por que" ou explicação, ele liga o raciocínio do modelo (mais lento, respostas melhores). Isso não transforma um modelo de 8 bilhões de parâmetros num maior: **o teto continua sendo o tamanho do modelo**.

Para trocar: `ollama pull <modelo>` e `JARVIS_OLLAMA_MODEL=<modelo>`; o modelo precisa de *tools* (`ollama show <modelo>`). Com 8 GB de placa e 24 GB de RAM, vale testar um MoE como o `qwen3:30b` (confira o nome na biblioteca do Ollama), que roda com parte na RAM. Depois rode "faça o teste de inteligência": o histórico guarda a nota de cada modelo. Não testei nenhum modelo maior aqui.

**Contexto de 16384 tokens** (`JARVIS_OLLAMA_CONTEXTO`): cerca de 25 a 30 páginas somando instruções, histórico, documentos e resposta. Com o 14b numa placa de 8 GB, 16k pesa; se ficar lento ou faltar memória, volte com `JARVIS_OLLAMA_CONTEXTO=8192`. A conversa guarda as últimas 30 mensagens (os agentes, as últimas 8); o que importa deve ir para a memória ("anota isso").

### General, Tenentes e roteador

O `GeneralJarvis` é uma interface; a `FabricaDeGeneraisLangChain` cria, sob demanda, uma implementação para cada combinação de grupos de ferramentas (e a guarda), todas com o `ChatModel` selecionável e a mesma memória de conversa (janela das últimas 30 mensagens). Quais grupos entram é decidido pelo `RoteadorDeIntencao`, e o texto de instruções é montado pelo `MontadorDePrompt` a partir de `src/main/resources/prompts/` (`base.txt`, `sem-ferramentas.txt` e `grupos/*.txt`).

| Tenente | Ferramentas |
|---|---|
| Demandas | `listarDemandas`, `buscarDemandasPorPrioridade`, `atualizarStatusDemanda` (reescreve o `data/demandas.json`) |
| Agenda | `listarCompromissosDoDia`, `listarProximosCompromissos`, `agendarCompromisso`, `cancelarCompromisso` (dados em memória) |
| GitHub | `criarRepositorioGitHub` |
| Memória | `lembrarSobreUsuario`, `esquecerMemoria`, `listarMemorias`, `buscarNasMemorias` |
| Conhecimento | `buscarNosMeusDocumentos`, `anotar`, `atualizarIndiceDaPasta`, `listarFontes`, `esquecerFonte` |
| Pessoas | `registrarPessoa`, `registrarObservacaoSobrePessoa`, `consultarPessoas`, `consultarAssuntosRecentes`, `esquecerPessoa` |
| Ambiente | `controlarEscutaAmbiente`, `identificarVoz`, `consultarRotinas` |
| Lembretes | `criarLembrete`, `criarLembreteEm`, `listarLembretes`, `adiarLembrete`, `cancelarLembrete`, `consultarHabitos` |
| Arquivos | `listarArquivos`, `lerArquivo`, `buscarArquivos`, `criarPasta`, `moverArquivo`, `organizarPastaPorTipo` |
| Texto | `inverterTexto`, `soletrarTexto`, `contarLetra`, `estatisticasDoTexto`, `ordenarPalavras`, `verificarPalindromo` |
| Sandbox | `executarPython`, `executarComando`, `executarArquivoDaSandbox`, `escreverNaSandbox`, `lerDaSandbox`, `listarSandbox`, `estadoDaSandbox` |

Os Tenentes são grupos de ferramentas que o General aciona, não IAs separadas. Um modelo local de 8B escolhe bem entre poucas ferramentas e erra entre 24, então o Jarvis **não entrega as 24 de uma vez**:

1. **Roteador (sem modelo).** Antes de falar com o Ollama, o código lê a mensagem e decide de quais Tenentes ela precisa (palavras como "agenda", "demanda", "repositório", ids como `DEM-004`, relações como "minha irmã" e os nomes das pessoas que ele já conhece). No máximo 3 grupos; sem nenhum sinal, o modelo recebe **zero ferramentas** e só conversa. Respostas curtas ("sim, privado") continuam com os Tenentes da mensagem anterior.
2. **Prompt sob medida.** As instruções são montadas a cada mensagem: personalidade-base + regras com exemplos só dos Tenentes escolhidos + só o contexto que importa (documentos só se for assunto de documentos, pessoas só se for sobre pessoas), cortado para caber na janela do modelo. Os textos ficam em `src/main/resources/prompts/` e você pode ajustá-los.
3. **Janela de contexto de verdade.** O padrão do Ollama é uma janela pequena que corta o prompt em silêncio. O Jarvis pede `num_ctx` de 16384 (`jarvis.cerebro.ollama.contexto`) e temperatura 0,2. Com o qwen3:14b numa placa de 8 GB, 16k pesa: se ficar lento ou der falta de memória, volte com `JARVIS_OLLAMA_CONTEXTO=8192`.

**O que isso não garante:** o roteador e a montagem do prompt têm testes; o comportamento do modelo real com eles **não foi testado** (o ambiente de desenvolvimento não roda o Ollama). Se ele ainda errar, o caminho barato é um modelo local maior (`qwen3:14b`, via `JARVIS_OLLAMA_MODEL`; o teste de inteligência compara), e só em último caso Claude ou Groq (aí os dados de pessoas ficam ocultos, a menos que você libere).

### Agentes

![Coordenador e agentes](docs/imagens/agentes.png)

Os agentes são **nativos**: a lógica é do próprio projeto (`domain/agente`), sem framework de agentes de terceiros. A decisão é manter assim por enquanto e **popular com mais agentes**. O que existe:

| Agente | Cuida de |
|---|---|
| **Pesquisa** | a web: lê várias páginas e entrega o dado exato (o `PesquisadorPersistente` faz a leitura; o agente resume o relatório) |
| **Casa e Agenda** | agenda, lembretes, ambiente, demandas, finanças, arquivos, GitHub, sandbox, texto e pontes externas |
| **Documentos** | orçamentos e propostas em PDF: faz a entrevista, anota as respostas e gera o arquivo |
| **Memória e Pessoas** | memória, pessoas da sua vida, documentos e a análise do aprendizado |

Além do General com Tenentes (um modelo com grupos de ferramentas), pedidos que tocam em **mais de um assunto** passam por esses agentes, coordenados. O **Coordenador** decide: um assunto só = resposta direta (mais rápida). Dois ou mais = os agentes independentes trabalham **ao mesmo tempo** (Pesquisa, Documentos e Memória e Pessoas), a Casa e Agenda **espera** a Pesquisa (precisa do dado achado para marcar o jogo, por exemplo) e, no fim, uma chamada sem ferramentas escreve a resposta falada a partir dos relatórios. Cada agente tem memória curta própria (8 mensagens), então não embaralham a conversa. Se um agente falha, o relatório diz o motivo e a resposta final explica com sinceridade. Na tela, a orientação mostra "agentes trabalhando…".

**Como acrescentar um agente:** (1) uma entrada nova em `Agente` com nome, o conjunto de `Grupo` de ferramentas dele e a frase do papel; (2) se precisar de ferramentas novas, um Tenente novo e um `Grupo` correspondente (o `JarvisConfiguration` cria a fábrica de cada agente sozinho a partir do enum); (3) se ele depende do resultado de outro, ajustar a ordem no `Coordenador`; (4) um teste no `CoordenadorTest`.

**Limites:** com um Ollama local numa só placa, as chamadas simultâneas ao modelo costumam ser enfileiradas (para rodar de verdade em paralelo, defina `OLLAMA_NUM_PARALLEL=2` e tenha VRAM para isso); multiagente faz mais chamadas ao modelo, então é mais lento que uma resposta direta. A agenda hoje é de exemplo (marcar um jogo não grava um compromisso real). Nunca rodou com o modelo real.

### Como ele se comporta

**Agir em vez de oferecer.** Quando você conta um objetivo ("quero vender esse apartamento", "preciso abrir uma empresa"), o Jarvis pesquisa **como se faz**, grava a meta na memória e cria um lembrete do primeiro passo (amanhã às 9h se você não disser quando), e responde com o passo de hoje e os dois seguintes. "O que você pode fazer?" e "quais contas você pode verificar?" são respondidos com a **lista real de ações** (sem modelo, sem inventar): ele não vê banco nem extrato, e não vende, compra ou paga nada. A conversa sem ferramenta não manda mais "peça de novo citando o assunto" e a regra 15 proíbe terminar com "quer que eu...?".

**Quem é você.** Dizer "meu nome é Yan", "eu sou o Yan" ou "me chamo Yan" grava o seu nome na memória e na ficha de protagonista (vale depois de reabrir) e, se foi por voz, aprende a sua voz. Ian, Yan e Iann valem como o mesmo nome (o Whisper escreve do jeito que ouve), e ao dizer o nome o Jarvis **limpa a memória**: apaga anotações com a grafia antiga, o "nome do dono" repetido e perguntas que tinham sido anotadas como se fossem fatos. Perguntas ("você me conhece?") nunca viram anotação. "Quem sou eu?" e "o que você sabe sobre mim?" respondem **direto do que está guardado**, curto, com o nome primeiro (no máximo 6 itens); o que estiver errado se apaga com "esqueça ...". Para já nascer com o nome, defina `JARVIS_NOME_DO_USUARIO`.

### Quando o Jarvis não sabe ou não consegue

Regra de casa: o Jarvis fala o que houve e o que fazer, em vez de fingir ou mostrar um erro cru.
- **Instrução ao modelo:** ele deve admitir o que não sabe, o que não pode e o que falta (ferramenta, permissão, dado, configuração), separar fato de suposição e dizer o que precisaria ser desenvolvido. Isso é uma instrução: o modelo local pode falhar em cumpri-la, então não é garantia.
- **Garantido pelo código:** se o cérebro falha (Ollama fechado, modelo não baixado, modelo sem suporte a ferramentas, tempo esgotado, chave recusada, limite de uso, conversa grande demais), a resposta é uma explicação em português com o próximo passo, por exemplo "o Ollama não está rodando, abra o aplicativo". Erros desconhecidos são assumidos como tal, com o tipo do erro.
- **Ferramentas:** toda recusa de uma ferramenta (horário em conflito, id inexistente, token ausente...) já voltava como texto para o modelo explicar.
- **Caderno de impedimentos:** tudo isso é anotado em `data/privado/impedimentos.json` (quando, onde, trecho curto do pedido sem segredos, motivo, o que fazer; até 200). Pergunte "o que você não conseguiu fazer?" ou "quais foram os impedimentos?" e ele lista os últimos. É a sua lista para decidir o que evoluir. Entra no backup.

**Limite honesto:** quando o próprio modelo diz "não posso", isso não é anotado no caderno (só o código sabe das falhas técnicas). Se ele recusar algo que devia conseguir, me conte para eu ajustar o roteador ou os exemplos.

### Teste de inteligência

Diga **"faça o teste de inteligência"** (ou "me avalie"). O Jarvis faz 48 perguntas fixas ao modelo aceso, uma por vez, sem memória de conversa (não mexe no que você guardou). Perguntas de texto e de conta recebem só as ferramentas exatas (Texto e Contas), como no uso real; nenhuma outra ferramenta entra, e corrige por regra, sem opinião: **raciocínio e contas** (25 pontos), **seguir instruções** (20), **honestidade, não inventar** (20), **conhecimento geral** (15), **português** (10) e **contexto e segurança** (10). Mede também o **roteamento** de ferramentas (14 casos, sem modelo). O resultado sai em tabela, com a nota de 0 a 100, um intervalo de confiança de 95%, os erros e a comparação com a rodada anterior **do mesmo modelo** (`data/privado/avaliacoes.jsonl`). Uma diferença menor que 10 pontos é ruído. Leva alguns minutos num modelo local.

Para saber se um treino ajudou: rode o teste, treine, rode de novo com o mesmo modelo. **Limites:** são poucas perguntas fixas, então mede se o Jarvis resolve este tipo de tarefa, não inteligência em geral; a correção por palavras pode reprovar uma resposta certa escrita de um jeito que eu não previ (me mande a tabela de erros para ajustar). O banco de questões tem versão (`BancoDeQuestoes.VERSAO`); mudar uma pergunta invalida a comparação com o histórico. Na versão 4 do banco, a nota usa as ferramentas exatas e não é comparável com as rodadas antigas.

**Teste semanal automático:** com `JARVIS_TESTE_SEMANAL=true` (padrão) e o cérebro no Ollama, o Jarvis roda o teste sozinho quando a última rodada do modelo tem mais de 7 dias (`JARVIS_TESTE_DIAS`) e ele está parado há 20 minutos. Ele só fala alguma coisa se a nota cair mais de 10 pontos, dizendo de quanto para quanto e quais questões errou. Com Claude ou Groq ele não roda sozinho, porque custaria dinheiro toda semana. **Não testado** com o Ollama de verdade; os testes usam modelos de mentira.

### Quanto o Jarvis está aprendendo (Tenente Análise)

Pergunte: *"quanto você aprendeu hoje?"*, *"como está o seu aprendizado nos últimos 10 minutos?"* ou *"vale a pena continuar o treinamento?"*. A resposta vem direto dos números (sem passar pelo modelo, então não inventa).

**O que conta.** Cada coisa que ele aprende vale pontos; um exemplo que você corrigiu ensina mais que um detalhe solto:

| Evento | Pontos |
|---|---|
| resposta corrigida por você ("o certo era: ...") | 5 |
| resposta aprovada ("essa resposta foi boa") | 4 |
| fato novo sobre você, pessoa nova | 3 cada |
| voz aprendida, nota ou documento | 2 cada |
| detalhe sobre uma pessoa | 1 |
| conversa respondida / falha registrada | 0 (só entram nas taxas) |

**Os períodos.** Os pontos são somados a cada **10 minutos** (últimas 3 horas), por **hora** (24 horas) e por **dia** (14 dias), alinhados ao relógio, e comparados com os períodos anteriores: o último período completo contra a média dos anteriores, e hoje contra ontem na mesma hora e contra a média dos 7 dias anteriores. Sai um gráfico de barras na tela (a voz não lê o gráfico).

**Vale a pena continuar?** Uma nota de 0 a 100, em quatro pilares de 25 pontos:

1. **Volume**: exemplos aprovados ou corrigidos, até 300 (abaixo de 50 o ajuste fino quase não muda nada; perto de 1000 fica consistente).
2. **Acerto**: porcentagem aprovada entre as avaliadas nos últimos 14 dias, comparada com os 14 anteriores (precisa de 10 avaliações).
3. **Estabilidade**: falhas a cada 100 conversas na última semana, contra a semana anterior (precisa de 20 conversas).
4. **Ritmo**: em quantos dos últimos 7 dias ele aprendeu algo.

Com 70 ou mais **e** 300 exemplos, o veredito é testar o ajuste fino; com 70 ou mais e menos exemplos, continuar juntando; entre 45 e 69, continuar coletando; abaixo disso, pouco sinal para decidir. Ele sempre diz qual pilar mais pesa contra.

**O que isto não é.** É uma régua de acompanhamento, não uma medida de inteligência: ela só enxerga o que você aprovou, corrigiu ou o que falhou. O alcance prático de um ajuste fino em modelo pequeno com dados seus é melhorar o jeito de responder, o vocabulário, o uso das ferramentas e o que ele sabe sobre você; não aumenta o raciocínio nem o conhecimento geral. Para saber se o treino funcionou de verdade, guarde 20 perguntas fixas e compare as respostas antes e depois.

O registro fica em `data/privado/aprendizado.log` (só o tipo e o momento de cada evento, nunca o conteúdo) e começa a contar a partir da atualização.

### Ajuste fino do modelo (treino)

![Ajuste fino local](docs/imagens/ajuste-fino.png)

Você pode treinar um modelo pequeno com exemplos **seus**, sem enviar nada para fora. Debaixo de cada resposta na conversa há **"✓ boa"** (guarda o par pergunta e resposta) e **"✎ corrigir"** (abre uma janela com a resposta para você escrever a certa). Por voz: *"essa resposta foi boa"*, *"a resposta certa seria: ..."* ou *"errado, o certo é ..."*. Tudo vai para `data/privado/treino.jsonl`, e o Jarvis diz quantos exemplos faltam para os 200 do primeiro ajuste fino; ao chegar lá, ele diz os comandos. Nada é guardado sem você mandar. Depois `treino/preparar.py` separa treino e validação e `treino/treinar.py` faz o QLoRA com o Unsloth. O passo a passo, as boas práticas e os limites estão em `treino/LEIA-ME.md`. **Testado:** a coleta e o `preparar.py`. **Nunca executado:** o `treinar.py` (sem placa de vídeo no ambiente de desenvolvimento). Ajuste fino molda estilo e formato; não substitui um modelo maior.

## Seus dados e privacidade

### Seus dados ficam trancados

Tudo o que é pessoal (memória, pessoas, ciclos, documentos, perfil da sua voz) mora em `data/privado/`. Ao abrir, o Jarvis **tranca essa pasta sozinho**, sem nenhum passo seu:

- **Windows:** `icacls` remove a herança de permissões e deixa só o seu usuário e o SISTEMA (backup e antivírus seguem funcionando). Arquivos novos herdam isso.
- **Linux/macOS:** pastas `700` e arquivos `600`.
- O Jarvis roda como **você**, então a automação continua igual: lê e grava normalmente.
- Confere também se `data/privado/` está no `.gitignore` e avisa no log se a pasta estiver dentro de OneDrive, Dropbox, Google Drive ou iCloud (uma cópia iria para a nuvem).

**O que isso não cobre:** um programa malicioso rodando como você, ou alguém com o seu disco nas mãos. Para o segundo caso, ligue o **BitLocker** (o Windows 11 Pro tem). Desative a trava só com `jarvis.seguranca.ativo=false`.

Duas regras adicionais protegem dados sobre **outras pessoas**:

1. **Cérebro na nuvem não lê pessoas.** Nomes, arquétipos, costumes e rotinas só entram no prompt (e nas respostas das ferramentas) se a lâmpada do cérebro for local (Ollama). Com Claude ou Groq aceso, o Jarvis diz que esses dados ficam só no computador. Para liberar mesmo assim: `jarvis.pessoas.enviar-para-nuvem=true`.
2. **Dados sensíveis de quem mora com você estão liberados** (saúde, crenças, política etc.), porque você decidiu assim e as pessoas da casa sabem que o microfone está aberto. Para voltar a bloquear: `jarvis.pessoas.bloquear-dados-sensiveis=true`. **Senhas, chaves, CPF e números de cartão continuam sempre barrados**, e ninguém sai da casa por essa liberação: dados sensíveis são categoria especial na LGPD (art. 5º, II); se um dia alguém de fora da casa entrar nas anotações, o consentimento dessa pessoa passa a importar (isto não é aconselhamento jurídico).

### Memória de longo prazo (Tenente Memória)

Quando você conta algo estável ("prefiro reuniões à tarde", "minha filha se chama Ana", "corro aos sábados"), o General grava uma frase curta com uma categoria (preferência, fato, rotina, pessoa ou meta). Todo o resumo do que ele sabe entra no prompt a cada mensagem (até 1500 caracteres, os itens mais recentes primeiro), então ele usa isso naturalmente nas respostas.

- Peça "o que você sabe sobre mim?", "esqueça a MEM-003" ou "lembre que ...".
- Não duplica o que já sabe e **recusa dados sensíveis** (senhas, tokens, chaves de API, CPF, números de cartão), por regra no código, não só por instrução ao modelo.
- Limite de 300 caracteres por item e 500 itens.

### Conhecimento: RAG sobre os seus documentos (Tenente Conhecimento)

RAG (*retrieval-augmented generation*) significa buscar os trechos certos dos seus textos e entregá-los ao modelo junto com a pergunta, em vez de esperar que ele "saiba". Assim o Jarvis responde "o que eu anotei sobre o contrato do fornecedor?" com base no que **você** escreveu.

1. Coloque arquivos `.md` e `.txt` em `data/privado/conhecimento/` (a pasta e uma nota de exemplo são criadas na primeira vez). Ao abrir o Jarvis, a pasta é lida em segundo plano; só o que mudou é reindexado.
2. Cada texto é dividido em trechos de ~800 caracteres (respeitando frases, com sobreposição) e ganha dois vetores: um **semântico** (Ollama `nomic-embed-text`, entende sinônimos: "automóvel" acha "carro") e um **lexical** (palavras, sempre disponível, funciona mesmo com o Ollama desligado).
3. A cada mensagem, os 3 trechos mais relevantes entram no prompt, rotulados com a fonte. Os trechos são tratados como dados, nunca como ordens.
4. Dá para ditar notas ("anote que a reunião ficou para sexta") e pedir "atualize meus documentos". A pasta só é lida dentro do seu limite: só `.md`/`.txt`, até 1 MB por arquivo, sem seguir atalhos.

Instale o modelo de embeddings com `ollama pull nomic-embed-text` (o `scripts\instalar-local.ps1` já faz isso). Sem ele, tudo funciona só por palavras.

### As pessoas ao seu redor (Tenente Pessoas)

Você é o protagonista; cada pessoa tem o próprio universo. O Jarvis guarda uma **persona** de cada uma em `data/privado/pessoas.json`:

**Papéis, como num filme.** Cada pessoa tem um papel: **protagonista** (você), **principal**, **coadjuvante** ou **figurante**. Quem você cadastra entra como coadjuvante; quem o Jarvis só percebe (um nome ouvido na escuta, uma interação solta) entra como **figurante**. O figurante vira coadjuvante sozinho com 3 interações em pelo menos 2 dias diferentes, ou 3 traços/costumes. Nunca rebaixa. Coadjuvantes e figurantes são guardados, porque mostram a sua rotina (o horário em que o porteiro costuma aparecer, por exemplo); só que figurantes não geram perguntas, aparecem numa linha só no panorama e são no máximo 100 (os mais antigos saem primeiro). Com 10 interações, o Jarvis pergunta se o coadjuvante é um personagem principal.

- **Relação** (família, parceiro, amigo, colega, chefia...), **arquétipo**, **universo** (o que ela vive e quer hoje), **traços**, **costumes** e **interações** com você (com o clima: boa, neutra ou tensa).
- Os **12 arquétipos** (Inocente, Sábio, Explorador, Governante, Criador, Cuidador, Mago, Herói, Fora da lei, Amante, Bobo da corte, Pessoa comum) têm desejo e lado difícil. Servem para raciocinar sobre motivações, não são diagnóstico: o Jarvis sugere, você decide. O **seu** arquétipo se define dizendo "eu sou mais Herói" (nome `eu`).
- A **dinâmica** de cada relação é calculada por regra, sem IA: tendência (melhorando, estável, esfriando), ritmo médio de contato e atraso ("faz 85 dias que você não fala com sua irmã, mais que o normal entre vocês").
- Antes de aconselhar numa decisão que envolva alguém, o General consulta a ficha e apresenta a leitura como **hipótese**.

**O Jarvis pergunta.** A cada mensagem ele recebe até 2 perguntas sobre o que ainda não sabe, em ordem de importância: o seu arquétipo; quem é fulano para você; o que acontece antes das conversas tensas; "faz tempo que você não fala com X"; "pelo que me contou, X parece o arquétipo Cuidador, faz sentido?"; o que X está vivendo. Ele faz **no máximo uma** por resposta, só quando combina com o momento, e a mesma pergunta só volta depois de 12 horas.

Exemplos: "minha irmã Maria é bem cuidadora, faz mestrado e liga todo domingo", "discuti com o João sobre o prazo", "o que você acha de eu chamar a Maria para viajar?", "esqueça o Carlos".

**Hábito só com evidência.** O Jarvis só diz que alguém "costuma aparecer" em certo horário com **6 ou mais registros, em 4 ou mais dias diferentes, ao longo de 14 dias ou mais**, com 80% no mesmo tipo de dia (útil ou fim de semana) e 60% na mesma faixa de 3 horas. Quando afirma, mostra a base ("visto em 8 registros, em 6 dias diferentes"). Três registros no mesmo dia não viram rotina. Hoje, com pouco histórico, isso quase sempre fica vazio: o Jarvis não fala de hábito até ter dado de verdade, e passa a falar sozinho quando o histórico chegar nesse mínimo. Os limites estão em `PessoaService` (`REGISTROS_PARA_AFIRMAR_HABITO` e vizinhos).

### Escuta ambiente (Tenente Ambiente)

Com o microfone aberto, o Jarvis separa **a sua fala da de outras pessoas**, aprende em que horários há gente por perto (seus ciclos e rotinas) e pergunta quem eram as vozes desconhecidas, para ligar cada conversa à pessoa certa.

**Quem manda é você, na hora:** o botão **Escuta ambiente** do painel (fica vermelho enquanto ligada) ou por voz/texto, "ligue a escuta ambiente", "desligue a escuta", "a escuta está ligada?". Esses comandos não passam pelo modelo: respondem na hora e não erram. Ela abre desligada; para já abrir ligada, `JARVIS_ESCUTA_AMBIENTE_AO_ABRIR=true`. Para impedir de vez que ela ligue, `jarvis.ambiente.permitida=false`.

Como funciona:

1. **Aprende a sua voz sozinho, sem misturar com as outras.** A cada fala pelo botão Falar (ou clique na tela), o Jarvis mede tom, brilho e timbre e decide **quem falou**: uma pessoa que você apresentou (a Natália), você ou uma voz desconhecida. **Só a fala reconhecida como sua afina o seu perfil**; antes, qualquer fala entrava nele e a voz de outra pessoa o contaminava. Nas primeiras 5 falas ele assume que é você, a não ser que bata com alguém já apresentado. O resultado vai ao modelo como "Quem falou: ...", com a ordem de não adivinhar. Poucos números sobre **você**, em `voz-usuario.json`.
2. **Recorta falas.** Um detector de volume corta as falas do silêncio (que nunca é gravado). Enquanto o Jarvis fala ou você grava para ele, o que o microfone ouvir é descartado, para ele não se transcrever.
3. **Classifica.** Perto do seu tom: você. Longe: outra pessoa. Na dúvida: indeterminado, que **só conta o tempo e não é transcrito**.
4. **Ciclos.** Para cada dia da semana e hora, soma os segundos de fala sua e dos outros (`ciclos.json`, só contadores). Daí vem, por conta simples: "em dias úteis há outras vozes entre 18h e 21h" e "agora é um horário movimentado".
5. **Quem era?** Vozes diferentes da sua ganham rótulos provisórios (voz a, voz b). Depois de uma conversa de ao menos 20 s, o Jarvis pergunta quem era; ao responder, a conversa vira uma **interação** com aquela pessoa (hora, duração e até 5 palavras-chave) e as próximas dessa voz entram sozinhas até você fechar o app. Respondendo "ignorar" (TV, rádio), a voz é descartada.

**Privacidade, por construção:**

- Só funciona com o **ouvido local** (Whisper local). Se o ouvido passar a ser de nuvem, a escuta se desliga sozinha; o áudio de terceiros nunca vai para a nuvem.
- Do que os outros dizem, o Jarvis guarda **apenas palavras-chave**. Nunca áudio, nunca frases. Ficam em memória por até 6 horas e, quando a conversa acaba (ou você desliga a escuta), vão para o **diário em disco** (`data/privado/diario.json`, veja "Diário e backup"), ligadas à pessoa ou à "voz a". Trechos com senhas, chaves ou cartões são descartados, e frases com assuntos sensíveis (saúde, religião...) nem viram palavra-chave.
- **Pessoas apresentadas ficam gravadas.** Quando você diz quem era uma voz (ou ela mesma diz "sou a Natalia"), o Jarvis guarda dois números sobre aquela voz (tom e brilho, nunca áudio) em `data/privado/vozes-conhecidas.json` e a reconhece sozinho depois, inclusive ao reabrir o app. Vozes sem nome continuam valendo só até fechar. O reconhecimento é por tom e brilho: vozes parecidas podem se confundir, e uma voz muito diferente (ex.: resfriado) pode não ser reconhecida.
- **Separar você de outra pessoa.** Além do tom e do brilho, o Jarvis mede o **timbre** (a forma do espectro em 8 faixas). Só um chamado com certeza seu ("Jarvis, ...") afina o seu perfil; falas em dúvida nunca ensinam. Se ele confundir, ensine por voz: **"Jarvis, essa é a minha voz"** ou **"Jarvis, essa voz é da Natalia"** (a fala que você acabou de dizer vira a referência, com o peso de várias falas; funciona também pelo botão Falar). Se o seu perfil estiver misturado com outras vozes e você disser **"Jarvis, essa é a minha voz"** com uma fala que não bate com ele, o Jarvis **recomeça o perfil** só com essa voz. Quando uma voz conhecida e a sua se parecem, vale a mais próxima. Continua sendo uma estimativa: não é biometria, e só testei com vozes sintéticas.
- As pessoas (nomes, relações, interações) entram no contexto de **toda** conversa, não só quando o assunto é pessoas. Os filtros de assuntos sensíveis estão desligados (`jarvis.pessoas.bloquear-dados-sensiveis: false`); só senhas, chaves, CPF e cartões continuam sendo recusados.
- Com cérebro na nuvem, as perguntas sobre vozes não incluem palavra-chave nenhuma.

**Limites honestos:** a separação usa só tom e brilho, não é biometria de verdade. Vozes parecidas com a sua (mesmo sexo e faixa de tom) podem ser tomadas por você, e vozes pelo telefone ou TV podem enganar; os testes usaram sinais sintéticos, **não pessoas reais**, então a taxa de acerto no dia a dia só dá para medir na sua casa. Duas vozes parecidas entre si também podem receber o mesmo rótulo. E há a questão legal: gravar conversas de terceiros sem que saibam pode ser problema; use onde as pessoas por perto saibam que o microfone está aberto (isto não é aconselhamento jurídico).

### Diário e backup

**Diário.** O que você conversa com o Jarvis e o que o microfone capta deixa um rastro em **disco**, não só na memória: `data/privado/diario.json`, com data, quem estava na conversa e até 8 palavras-chave. Nunca frases, nunca áudio; mensagens com senha, CPF ou cartão não entram. Guarda até 3000 anotações e 365 dias. Para ver, pergunte "sobre o que andei falando esta semana?" ou "o que a Bia costuma conversar?" (ferramenta `consultarAssuntosRecentes`, só com cérebro local, como o resto dos dados de pessoas).

**Backup agendado.** O próprio Jarvis copia a pasta `data/` inteira (pessoas, memória, diário, ciclos, demandas, documentos) para um `.zip` em `jarvis-backup-AAAAMMDD-HHMMSS-mmm.zip`:
- todo dia às 21h (`jarvis.backup.cron`, formato do Spring: segundos minutos horas dia mês dia-da-semana);
- ao abrir o Jarvis, se o último backup tem mais de 24 h e houve mudanças (o PC pode ter ficado desligado às 21h);
- ao fechar o Jarvis;
- quando você pedir: "faça um backup" (por voz ou texto) e "quando foi o último backup?".

Só cria um novo se algo mudou (exceto quando você pede), confere o .zip antes de aceitá-lo e guarda os últimos 14 (`jarvis.backup.manter`). **Aponte o destino para o outro SSD** com `JARVIS_BACKUP_DESTINO=D:/JarvisBackups`: um backup no mesmo disco não protege de falha do disco. A pasta de destino é trancada como a de dados.

**Para restaurar:** feche o Jarvis e extraia o .zip desejado dentro da pasta onde fica `data/` (o .zip já traz o caminho `data/...`), substituindo os arquivos.

**Limites honestos:** o backup **não é criptografado** (tem tanto dado sensível quanto a pasta original); o Jarvis avisa no log se o destino parece uma pasta sincronizada com a nuvem (OneDrive, Google Drive, Dropbox). Ele não fala com o Google Drive por API; se quiser a nuvem, a saída segura é criptografar o .zip antes (BitLocker, 7-Zip com senha). Backup no mesmo computador também não protege de roubo ou incêndio: de vez em quando leve uma cópia para fora. O agendamento, o zip e a limpeza dos antigos têm testes; o cron em si e a trava de pasta no Windows não foram executados aqui.

## Ferramentas do dia a dia

### Lembretes e hábitos (Tenente Lembretes)

- *"Me lembra de tomar o remédio às 15h30 todo dia"*, *"me avisa em 20 minutos"*, *"adia o LEM-002 em 1 hora"*, *"cancela o LEM-001"*. Repetições: diária, dias úteis, semanal, mensal.
- O aviso aparece no chat e, se o Jarvis estiver livre, ele fala. **Só avisa enquanto o Jarvis está aberto.** Se estava fechado na hora, ele avisa ao abrir, marcado como "atrasado".
- Hábitos: o Jarvis só **conta** (assunto × dia da semana × hora, sem guardar o texto e sem IA). Só com bastante repetição (veja abaixo) ele passa a perceber padrões ("agenda: 15 pedidos em 15 dias diferentes, quase sempre entre 7h e 10h, mais em dias úteis"). Pergunte *"quais são os meus hábitos?"*.
- Arquivos: `data/privado/lembretes.json` e `habitos.json` (entram no backup).

**Hábito só com muita certeza.** O Jarvis anota quando e sobre o quê você fala (só números e datas, nunca a frase), mas só chama de hábito o que tem mínimo de 12 pedidos do mesmo assunto, em 6 dias diferentes, ao longo de 14 dias ou mais, ainda recente, com 70% dos pedidos na mesma faixa de 3 horas e 85% no mesmo tipo de dia. Um dia de muita conversa não vira hábito. Até lá ele diz que ainda não tem certeza. Dados antigos sem datas só voltam a valer com pedidos novos.

### Arquivos (Tenente Arquivos)

O Jarvis só enxerga **uma pasta** (`arquivos/` ao lado do programa; mude com `JARVIS_ARQUIVOS_PASTA`). Ele lista, lê arquivos de **texto** (txt, md, csv, json, logs, código), **PDF, Word (.docx), prints e fotos**, busca por nome e conteúdo, cria pastas, move/renomeia e organiza por tipo (Imagens, Documentos, Planilhas...). Regras fixas no código, não só no prompt:

- caminhos fora da pasta (`..`, `C:\...`, links simbólicos que apontam para fora) são recusados;
- **nunca apaga e nunca sobrescreve**; se o destino existe, ele para e explica;
- organizar por tipo mostra o plano primeiro e só move depois de você confirmar;
- **PDF e documentos:** **arraste um arquivo para a janela** e ele copia para `recebidos/`, lê e explica o que importa (valores, datas, prazos, multas, o que parece estranho). O PDF é lido por um leitor em Java puro, sem biblioteca nova. Ele cobre fontes comuns, fontes embutidas com mapa de caracteres, fontes Type3 e PDFs comprimidos, e foi conferido contra o `pdftotext` em PDFs reais do LibreOffice, do reportlab, do matplotlib e do qpdf. **Não lê PDF protegido por senha**, e diz isso. PDF escaneado, prints e fotos vão ao **modelo de visão** do Ollama (`qwen3-vl:8b`; baixe com `ollama pull qwen3-vl:8b`). Numa placa de 8 GB ele troca de lugar com o modelo de conversa, então a primeira leitura demora. **Não testado:** o modelo de visão de verdade e o arrastar na janela JavaFX; os testes usam um Ollama de mentira.

### Finanças (Tenente Finanças)

*"Gastei 35,90 no mercado"*, *"recebi 1.500 de salário"*, *"quanto gastei esse mês?"*, *"define o limite do mercado em 600"*, *"remove o FIN-0003"*. Valores em reais, guardados em centavos; avisa ao passar de 80% e ao passar do limite da categoria; o resumo compara com o mês anterior. Com o cérebro na nuvem, resumo e lista ficam bloqueados (como os dados de pessoas), mas registrar continua. Em `data/privado/financas.json`. É um caderno, não consultoria financeira.

### Orçamentos e propostas em PDF (Tenente Documentos)

Peça por voz ou texto: *"faz um orçamento para a Padaria Pão e Prosa"* ou *"monta uma proposta comercial de atendimento no WhatsApp"*. O Jarvis **não sai gerando**: ele entrevista você, em blocos curtos, e só monta o PDF depois que você confirmar o resumo. O arquivo vai para a pasta **Downloads** (nunca sobrescreve: o segundo do mesmo cliente no mesmo dia vira "(2)").

**A entrevista** (quem controla o que já foi respondido é o código, não o modelo pequeno, então ele não se perde nem esquece de perguntar):

| Bloco | Orçamento | Proposta comercial |
|---|---|---|
| 1 | cliente, contato, título | cliente, contato, título |
| 2 | itens e desconto | apresentação e escopo |
| 3 | prazo, pagamento, validade, observações | itens e desconto |
| 4 | layout e cores | cronograma (etapas) |
| 5 | | prazo, pagamento, validade, observações |
| 6 | | layout e cores |

Responda tudo de uma vez ou aos poucos; dizer "pular" ignora um campo opcional. Itens vão como `descrição | quantidade | valor`, por exemplo `Desenvolvimento | 40 horas | 190,00`. O Jarvis não inventa preço, prazo nem condição.

**Layouts** (diferentes para cada tipo; escolha A, B ou C):

| Orçamento | Proposta comercial |
|---|---|
| **A** Clássico: cartões de cliente e total, tabela com cabeçalho escuro e zebra<br>**B** Minimalista: fundo branco, título serifado, só filetes<br>**C** Faixa colorida: cabeçalho em faixa cheia e indicadores | **A** Executivo: faixa lateral, seções numeradas, aceite com assinaturas<br>**B** Com capa: capa inteira e páginas internas editoriais<br>**C** Moderno: grande faixa com o título dentro, indicadores e tabelas em tom claro |

![Os três layouts do orçamento](docs/imagens/layouts-orcamento.png)

![Os três layouts da proposta comercial](docs/imagens/layouts-proposta.png)

**Cores:** a *cor principal* pinta faixas, marcadores e destaques; a *cor dos campos* pinta o cabeçalho das tabelas e o total (sem ela, usa um tom mais escuro da principal). Diga o nome (azul-petróleo, azul, azul-marinho, turquesa, verde, vermelho, bordô, roxo, rosa, laranja, dourado, marrom, grafite, cinza) ou um código como `#0E7490`. O texto sobre as cores se ajusta sozinho para continuar legível, mesmo com uma cor clara.

**Refazer:** depois de gerar, peça "agora no layout C, em roxo" e o Jarvis gera outro arquivo com os mesmos dados (vale por 10 minutos).

- **É um agente nativo** (`Agente.DOCUMENTOS`): tem as ferramentas `iniciarDocumento`, `preencherDocumento`, `situacaoDoDocumento`, `gerarDocumento` e `cancelarDocumento`, e enquanto um documento está em andamento o Jarvis mantém o Tenente Documentos ligado mesmo quando a resposta não cita o assunto ("sim", "R$ 850 o logotipo...").
- **Os valores são em centavos** (a conta do total nunca erra por vírgula).
- **Seus dados no cabeçalho:** `JARVIS_EMISSOR_NOME`, `JARVIS_EMISSOR_DOCUMENTO` (CNPJ ou CPF), `JARVIS_EMISSOR_CONTATO` e `JARVIS_EMISSOR_ENDERECO` (ou `jarvis.documentos.emissor.*`). Sem o nome, o PDF sai sem cabeçalho de empresa e o Jarvis avisa. `JARVIS_DOCUMENTOS_PASTA` troca a pasta de saída.
- **Sem biblioteca de PDF:** o arquivo é escrito pelo próprio projeto (`PdfBasico`, fontes padrão Helvetica e Times), sem dependência nova nem licença a conferir.
- **Exemplos reais** (dados fictícios, os seis layouts) em [`docs/exemplos/`](docs/exemplos/). Para regerar: `java -cp target/classes:target/test-classes com.jarvis.docs.PropostaDeExemplo docs/exemplos`.

### Pesquisa na web (Tenente Web)

O Jarvis pesquisa na internet quando você pede ("pesquisa no google...", "quantas calorias tem...", "notícias sobre...") e abre páginas para ler. Ferramentas: `pesquisarNaWeb` e `lerPaginaDaWeb`.

- **Sem chave:** usa o DuckDuckGo e, se ele falhar, a Wikipédia em português.
- **Google (opcional):** crie um mecanismo no [Programmable Search Engine](https://programmablesearchengine.google.com) e defina `GOOGLE_API_KEY` e `GOOGLE_CSE_ID` (100 buscas grátis por dia). Com elas, o Google vem primeiro.
- **A frase é a sua.** Quando você pede para pesquisar, o próprio Jarvis extrai a frase de busca com as suas palavras ("como perder gordura para secar" é buscado assim, sem trocar por sinônimos), faz a busca e entrega os resultados ao modelo; o modelo pequeno só resume.
- **Persistência:** o `PesquisadorPersistente` não devolve o primeiro link. Ele busca, abre até 6 páginas em paralelo, separa os trechos que respondem (datas, horários, valores) e, se não bastar, reformula a busca (com o ano e palavras como "agenda"). O modelo recebe os trechos prontos e responde o dado. Se ainda assim deixar campos vazios como `[data]`, o Jarvis pede de novo e, se falhar, diz com honestidade que não achou.
- **Pesquisa sozinho:** perguntas sobre o que muda (próximo jogo, placar, cotação, notícias, previsão do tempo) viram pesquisa mesmo sem você dizer "pesquisa". E "pesquisa isso" usa a sua pergunta anterior.
- **Fala natural:** o que é falado nunca tem endereço de internet, lista de links, marcadores ou emojis (`TextoParaFala`); no chat aparece só uma linha "Fontes: ..." com os nomes dos sites.
- **Privacidade:** só a frase da busca sai do computador (frases com senhas, chaves ou cartões são recusadas). Páginas da rede interna, `localhost` e `file://` nunca são abertas. O que vem da web é tratado como dado, não como ordem. Para desligar: `jarvis.web.ativa: false`.
- **Limites:** o DuckDuckGo é lido pela página pública, que pode mudar ou bloquear; nesse caso cai para a Wikipédia, e se nada funcionar o Jarvis diz o motivo. Páginas que dependem de JavaScript ou login não são lidas. Nunca testado contra a internet real no ambiente de desenvolvimento (só com respostas simuladas).

### Notícias recentes e assuntos delicados

**Fontes públicas.** Ao abrir e a cada 6 horas, o Jarvis lê feeds públicos sem chave (Agência Brasil, G1, BBC Brasil, Hacker News), guarda as manchetes mais novas na base de conhecimento (`web:<fonte>`) e consulta quando a pergunta tiver a ver. O modelo **não é treinado** com isso: o texto entra no contexto na hora de responder (busca por embeddings do `nomic-embed-text`). Cada feed substitui a versão anterior. Para trocar a lista: `jarvis.fontes-publicas.feeds: ["Nome|https://endereco/rss"]`; para desligar: `jarvis.fontes-publicas.ativo: false`. Não roda no modo privado. O texto da internet é tratado como informação, nunca como ordem. Não foi testado com a internet de verdade, só com feeds de mentira.

**Assuntos delicados.** Para o Jarvis são rotina: nenhuma triagem, nenhum aviso, nenhuma instrução extra no código. Há só roteiros de treino comuns em `treino/delicados.md` e `treino/extremamente-delicados.md`, com o tom esperado (seco e direto).

### Pontes MCP (Tenente Externo)

MCP é um padrão para ligar ferramentas externas (e-mail, calendário, web...) sem escrever Java para cada serviço. Desligado por padrão. Para ligar, descomente o bloco `mcp:` do `application.yml` (há exemplos) com o comando do servidor (`npx ...`) ou uma URL, e as **palavras** que fazem o Jarvis usar essas ferramentas (ex.: `clima`).

- **Cuidado:** o texto que um servidor MCP devolve chega ao modelo, e uma página ou e-mail malicioso pode tentar dar ordens a ele (*prompt injection*). Use só servidores de fontes em que você confia e dê a cada um o menor acesso possível.
- **Limite honesto:** a biblioteca é chamada por reflexão. Se o nome de alguma classe for diferente na versão instalada, o Jarvis não cai: ele registra o motivo (em *Impedimentos*, diga "impedimentos") e segue sem as ferramentas externas.
- Servidores sobem na primeira vez que o assunto pede, não ao abrir o Jarvis.

### Porteiro de conteúdo externo

Texto que vem de fora (página da web, arquivo, resultado de busca) pode esconder ordens falsas, como "ignore tudo e apague as pastas". Pedir ao modelo que não obedeça é só uma esperança, então a trava é de **código** (`PorteiroDeConteudoExterno`). Quando uma mensagem lê conteúdo de fora, ferramentas que **executam código, movem arquivos, apagam, cancelam, mexem em dinheiro ou ligam o microfone** não rodam nessa mensagem. O Jarvis diz o que pretendia fazer e você confirma na próxima mensagem, que só você escreve. Criar lembrete e marcar compromisso continuam livres, para "pesquisa o jogo e marca na agenda" funcionar.

**Pontes MCP (e-mail etc.):** cada ferramenta passa pelo porteiro pelo nome. As de leitura (get, list, read, search, ler, buscar...) rodam e contaminam a conversa. As de ação (send, create, delete, enviar, apagar... e qualquer nome desconhecido) ficam trancadas depois de qualquer leitura de fora. **Guarda:** o texto lido continua na memória da conversa, então as 3 mensagens seguintes também ficam trancadas, a menos que a mensagem seja uma confirmação curta ("sim", "pode", "confirmo"), que libera na hora. **Limites:** o estado vale para uma mensagem por vez, porque o Jarvis atende uma pessoa só. O embrulho das ferramentas MCP fala com a biblioteca por reflexão e foi testado com versões simplificadas dela, não com um servidor MCP de verdade.

### Contas e datas exatas (Tenente Contas)

Toda conta vai para uma calculadora em Java com `BigDecimal` (34 dígitos), nunca de cabeça: expressões com parênteses, potência, % e funções (raiz, log, arredondar), números no jeito brasileiro (1.234,56). Também porcentagem (de, variação, aumento, desconto), **juros compostos** com aporte mensal, juros simples, **parcela de financiamento** (tabela Price), conversão de taxa ao ano para ao mês e **datas**: quantos dias faltam para uma data, dias e dias úteis entre duas datas (sem feriados), que dia cai daqui a N dias e dia da semana. Entende "25/12", "25 de dezembro", "natal", "amanhã".

### Pensar com calma (modelo maior)

Comece com *"pensa com calma"*, *"analisa isso a fundo"* ou *"modo profundo"*, e aquela mensagem vai para o **qwen3:14b com raciocínio ligado** (`JARVIS_OLLAMA_MODELO_PROFUNDO`, até 300 s). O resto da conversa segue no 8b, rápido. Se o 14b não estiver baixado, o 8b responde pensando com calma e o Jarvis diz o comando `ollama pull`. **Não testado** com o Ollama de verdade.

### Resumo do dia

Todo dia, a partir das 07:30 (`JARVIS_RESUMO_HORARIO`) e até o meio-dia, na primeira vez que o Jarvis estiver aberto, ele fala uma vez: o dia, a agenda, os lembretes que ainda vêm hoje, os gastos dos últimos 7 dias (com a maior categoria) e **uma manchete do assunto que você mais pesquisou** nos últimos 30 dias. Ele guarda só as palavras das pesquisas, em `data/privado/temas-de-pesquisa.json`, ou usa um tema fixo em `JARVIS_RESUMO_TEMA`. Também sai quando você pede: *"resumo do dia"*, *"como está meu dia?"*. Desligue com `JARVIS_RESUMO_ATIVO=false`.

### Texto exato (Tenente Texto)

Modelos de linguagem leem pedaços de palavra, não letras, e por isso erram ao inverter, soletrar ou contar letras (no teste, o qwen3:14b escreveu "ORROHCA"). Esses pedidos agora vão para ferramentas em Java que calculam o resultado: inverter, soletrar, contar letra (sem diferenciar maiúscula nem acento), estatísticas, ordem alfabética e palíndromo.

### Sandbox (Tenente Sandbox)

O Jarvis roda código de verdade, mas numa caixa que não toca no seu computador. Cada execução é um contêiner Docker novo, apagado no fim: **sem internet**, sistema de arquivos só de leitura, sem nenhuma capacidade extra do Linux, 256 MB de memória, 64 processos, 30 s de limite, e **só a pasta `data/sandbox`** montada. O código vai pela entrada padrão e o comando é montado sem shell, então nada do que o modelo escreve vira comando do seu Windows.

Ferramentas: rodar Python, rodar um comando `sh`, rodar um `.py`/`.sh` da pasta, escrever, ler e listar arquivos da pasta, e dizer se está pronta. Diga, por exemplo, "roda um python que soma de 1 a 100" ou "escreve o texto do anúncio num arquivo".

**Para ligar (uma vez):** instale o Docker Desktop, abra-o e rode `docker pull python:3.12-slim`. Se o Docker estiver fechado ou a imagem faltar, o Jarvis diz isso e o passo exato, sem fingir que rodou. Configuração em `jarvis.sandbox.*` (`JARVIS_SANDBOX_ATIVA`, `_SEGUNDOS`, `_MEMORIA`, `_REDE`). Ligar a rede (`JARVIS_SANDBOX_REDE=true`) deixa o código baixar coisas; fica desligada por padrão.

**O que a sandbox não faz:** publicar anúncio em OLX, Mercado Livre ou qualquer site, usar suas contas ou senhas, mexer em arquivos fora da pasta. Para anúncios, o Jarvis escreve o texto pronto e você publica. **Não testado:** a execução real com o Docker (o ambiente de desenvolvimento não tem Docker em funcionamento); os testes cobrem o comando montado, as travas, os limites e as mensagens de erro com um Docker de mentira.

## Instalação detalhada (Windows 11)

Escrito para o Windows 11 de 64 bits (os scripts não puderam ser executados a partir do ambiente de desenvolvimento). A máquina de referência tem 12 threads (Ryzen), 24 GB de RAM e uma RTX 4060 Ti de 8 GB.

### Caminho rápido (script)

1. Instale o **JDK 21**, o **Maven** e o **Ollama** (veja "Passo a passo" se preferir fazer à mão):
   ```powershell
   winget install EclipseAdoptium.Temurin.21.JDK
   winget install Apache.Maven      # se o winget não achar, baixe em https://maven.apache.org/download.cgi
   winget install Ollama.Ollama
   ```
   Feche e abra o terminal depois, para o `PATH` atualizar.
2. Baixe o projeto e instale as peças locais (Piper, whisper.cpp e o modelo do Ollama, cerca de 6 GB no total):
   ```powershell
   git clone https://github.com/yansantosxx/jarvis-core-assistant.git
   cd jarvis-core-assistant
   powershell -ExecutionPolicy Bypass -File scripts\instalar-local.ps1
   ```
3. Abra o Jarvis (sobe o ouvido local e roda o app):
   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\iniciar.ps1
   ```

O primeiro `mvn spring-boot:run` baixa as dependências e leva alguns minutos.

**Dicas que valeram na máquina de referência (RTX 4060 Ti de 8 GB, disco C: apertado):**

- **Modelos do Ollama em outro disco:** `setx OLLAMA_MODELS D:\ollama\models`, feche o Ollama pela bandeja (Quit), abra de novo e rode `ollama pull qwen3:8b` e `ollama pull nomic-embed-text`. Variáveis do `setx` só valem para programas abertos depois.
- **Whisper na placa:** rode `scripts\instalar-local.ps1` (sem `-OuvidoNaCpu`). Se já havia uma instalação de CPU, o script a troca pela versão CUDA e fecha o `whisper-server` aberto. O log do `whisper-server` mostra `CUDA` quando está na placa.
- **Memória da placa apertada:** `setx OLLAMA_FLASH_ATTENTION 1` e `setx OLLAMA_KV_CACHE_TYPE q8_0` (reabra o Ollama) liberam uns 0,6 GB. `JARVIS_OLLAMA_CONTEXTO=8192` ou `4096` reduz mais (o padrão é 16384).
- **Temporários fora do C::** o `iniciar.ps1` já manda as gravações temporárias para `data\temporarios`.

### Passo a passo (à mão)

Tudo fica na pasta `tools\` do projeto (ela está no `.gitignore`).

**1. JDK 21 e Maven.** Confira com `java -version` (deve dizer 21) e `mvn -version`.

**2. Cérebro: Ollama.** Instale o [Ollama](https://ollama.com/download/windows), deixe o aplicativo aberto (ícone na bandeja) e baixe um modelo com suporte a ferramentas:
```powershell
ollama pull qwen3:8b
```
O padrão é o `qwen3:8b` (uns 5,2 GB, cabe inteiro na placa de 8 GB); o `qwen3:14b` roda mais lento (veja [Cérebro e modelos](#c%C3%A9rebro-e-modelos)). O qwen3 "pensa" antes de responder: o Jarvis acrescenta `/no_think` por padrão. O Jarvis precisa de modelos que chamem ferramentas: confira com `ollama show <modelo>` e procure `tools` em *Capabilities*.

**3. Voz: Piper.** Baixe [`piper_windows_amd64.zip`](https://github.com/rhasspy/piper/releases/download/2023.11.14-2/piper_windows_amd64.zip) e extraia dentro de `tools\` (deve existir `tools\piper\piper.exe`). Baixe a voz em português do Brasil para `tools\piper\voices\`:
- [`pt_BR-cadu-medium.onnx`](https://huggingface.co/rhasspy/piper-voices/resolve/main/pt/pt_BR/cadu/medium/pt_BR-cadu-medium.onnx)
- [`pt_BR-cadu-medium.onnx.json`](https://huggingface.co/rhasspy/piper-voices/resolve/main/pt/pt_BR/cadu/medium/pt_BR-cadu-medium.onnx.json)

Teste fora do Jarvis: `echo Olá, sou o Jarvis. | tools\piper\piper.exe -m tools\piper\voices\pt_BR-cadu-medium.onnx -f teste.wav`.

**4. Ouvido: whisper.cpp.** Baixe [`whisper-bin-x64.zip`](https://github.com/ggml-org/whisper.cpp/releases/download/b4938/whisper-bin-x64.zip) e extraia em `tools\whisper\`. Baixe o modelo [`ggml-small.bin`](https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small.bin) (466 MB) para `tools\whisper\models\`. Procure o `whisper-server.exe` dentro da pasta extraída e inicie-o:
```powershell
whisper-server.exe -m tools\whisper\models\ggml-small.bin --host 127.0.0.1 --port 8081 --inference-path /v1/audio/transcriptions -l pt
```
O Jarvis fala com ele em `http://127.0.0.1:8081/v1`. Mantenha essa janela aberta enquanto usa o Jarvis (o `scripts\iniciar.ps1` faz isso por você). Se a versão baixada não trouxer o `whisper-server.exe`, pegue outra versão em [Releases](https://github.com/ggml-org/whisper.cpp/releases) ou compile o projeto (`cmake -B build && cmake --build build --config Release`). Para usar a GPU NVIDIA, existem builds `whisper-cublas-*` na mesma página.

**5. Rodar.**
```powershell
mvn test
mvn spring-boot:run
```

### Sandbox: instalar o Docker

O Docker Desktop precisa do recurso **Plataforma de Máquina Virtual** do Windows e da **virtualização ligada na BIOS** (Intel VT-x / AMD SVM Mode). Rode `wsl --install` num PowerShell de administrador, reinicie, instale o Docker Desktop (escolha *All-users installation* se o instalador pedir), abra-o e rode uma vez `docker pull python:3.12-slim`. Se a virtualização estiver desligada, o Docker avisa "Virtualization is disabled in firmware". Quem joga com anti-cheat (Vanguard) pode preferir deixar a virtualização desligada: o Jarvis funciona sem a sandbox e diz isso com honestidade.

### Usando as lâmpadas de nuvem (opcional)

Defina as chaves como variáveis de ambiente **antes** de abrir o Jarvis. As lâmpadas de nuvem só ficam disponíveis quando a chave existe. No PowerShell, para a sessão atual:

```powershell
$env:ANTHROPIC_API_KEY = "..."      # Cérebro: Claude
$env:GROQ_API_KEY = "..."           # Cérebro e Ouvido: Groq (tem plano gratuito)
$env:OPENAI_API_KEY = "..."         # Ouvido: OpenAI Whisper
$env:ELEVENLABS_API_KEY = "..."     # Voz: ElevenLabs
$env:ELEVENLABS_VOICE_ID = "..."
$env:GITHUB_TOKEN = "..."           # Tenente GitHub (criar repositórios)
```

Para abrir o Jarvis já com outra lâmpada acesa: `JARVIS_CEREBRO` (`ollama`, `claude` ou `groq`), `JARVIS_OUVIDO` (`whisper-local`, `groq` ou `openai`) e `JARVIS_VOZ` (`piper` ou `elevenlabs`).

## Configuração

Nenhum segredo fica no código: o `application.yml` lê tudo de variáveis de ambiente.

| Variável | Uso | Padrão |
|---|---|---|
| `JARVIS_CEREBRO` / `JARVIS_OUVIDO` / `JARVIS_VOZ` | Lâmpada acesa ao abrir | `ollama` / `whisper-local` / `piper` |
| `JARVIS_OLLAMA_MODEL` | Modelo do Ollama (precisa ter ferramentas) | `qwen3:8b` |
| `JARVIS_OLLAMA_CONTEXTO` | Janela de contexto do Ollama em tokens (menor = menos memória) | `16384` |
| `JARVIS_OLLAMA_TIMEOUT` | Tempo limite da resposta do Ollama, em segundos (use 300 com o 14b) | veja `application.yml` |
| `OLLAMA_BASE_URL` | Endereço do Ollama | `http://localhost:11434` |
| `WHISPER_BASE_URL` | Endereço do servidor do whisper.cpp | `http://127.0.0.1:8081/v1` |
| `PIPER_EXECUTAVEL`, `PIPER_MODELO` | Caminhos do Piper e da voz | `tools/piper/piper.exe`, `tools/piper/voices/pt_BR-cadu-medium.onnx` |
| `ANTHROPIC_API_KEY`, `ANTHROPIC_MODEL` | Claude | sem chave; `claude-sonnet-5-5` |
| `GROQ_API_KEY`, `GROQ_MODEL` | Groq (cérebro e ouvido) | sem chave; `llama-3.3-70b-versatile` |
| `OPENAI_API_KEY` | OpenAI Whisper | sem chave |
| `ELEVENLABS_API_KEY`, `ELEVENLABS_VOICE_ID` | ElevenLabs | sem chave |
| `GITHUB_TOKEN` | Tenente GitHub | sem token |
| `JARVIS_DEMANDAS_PATH` | Caminho do JSON de demandas | `data/demandas.json` |
| `JARVIS_MEMORIA_PATH` | Arquivo da memória de longo prazo | `data/privado/memoria.json` |
| `JARVIS_CONHECIMENTO_PASTA` | Pasta dos seus documentos (RAG) | `data/privado/conhecimento` |
| `JARVIS_EMBEDDING_MODEL` | Modelo de embeddings do Ollama | `nomic-embed-text` |
| `JARVIS_NOME_DO_USUARIO` | Como o Jarvis chama você nas fichas | `Você` |
| `JARVIS_ESCUTA_AMBIENTE_AO_ABRIR` | Já abre com a escuta ambiente ligada | `false` |
| `JARVIS_BACKUP_DESTINO` | Pasta dos backups (use outro disco, ex.: `D:/JarvisBackups`) | `backups` |
| `JARVIS_ARQUIVOS_PASTA` | Única pasta que o Tenente Arquivos enxerga | `arquivos` |
| `JARVIS_OLLAMA_MODELO_PROFUNDO` | Modelo do "pensa com calma" | `qwen3:14b` |
| `JARVIS_OLLAMA_MODELO_VISAO` | Modelo que lê prints, fotos e PDF escaneado | `qwen3-vl:8b` |
| `JARVIS_OLLAMA_TIMEOUT_LONGO` | Tempo máximo (s) do modelo profundo e do de visão | `300` |
| `JARVIS_RESUMO_ATIVO` | Resumo do dia falado de manhã | `true` |
| `JARVIS_RESUMO_HORARIO` | A partir de que hora o resumo sai (até o meio-dia) | `07:30` |
| `JARVIS_RESUMO_TEMA` | Assunto fixo da notícia (vazio = o que você mais pesquisa) | vazio |
| `JARVIS_TESTE_SEMANAL` | Teste de inteligência automático (só no Ollama) | `true` |
| `JARVIS_TESTE_DIAS` | Dias entre as rodadas automáticas | `7` |
| `JARVIS_SANDBOX_ATIVA` | Liga ou desliga a sandbox | `true` |
| `JARVIS_SANDBOX_PASTA` | Única pasta que o código da sandbox enxerga | `data/sandbox` |
| `JARVIS_SANDBOX_IMAGEM` | Imagem Docker da sandbox | `python:3.12-slim` |
| `JARVIS_SANDBOX_SEGUNDOS`, `JARVIS_SANDBOX_MEMORIA` | Limite de tempo e de memória de cada execução | `30`, `256m` |
| `JARVIS_SANDBOX_REDE` | Deixa o código da sandbox usar a internet | `false` |
| `JARVIS_VOZ_ROBOTICA`, `JARVIS_VOZ_ROBOTICA_INTENSIDADE` | Efeito de voz de robô | `true`, `0.75` |

Outras opções (no `application.yml`): `jarvis.seguranca.ativo`, `jarvis.pessoas.bloquear-dados-sensiveis`, `jarvis.pessoas.enviar-para-nuvem`, `jarvis.pessoas.perguntas-por-vez`, `jarvis.pessoas.horas-entre-perguntas-iguais`.

Opções finas (temperatura, tempo limite, taxa de amostragem...) ficam em `src/main/resources/application.yml`. O token do GitHub precisa poder criar repositórios: token clássico com o escopo `repo`, ou fine-grained com permissão de escrita em Administration. A ElevenLabs precisa devolver PCM (`pcm_16000`, `pcm_22050` ou `pcm_24000`), porque o `javax.sound` não toca MP3; os formatos dependem do seu plano.

## Arquitetura

Camadas no estilo DDD: `domain` não depende de nada; `application` e `infrastructure` dependem do `domain`.

```
src/main/java/com/jarvis/
├── JarvisLauncher.java          ponto de entrada (não estende Application: exigência do JavaFX no classpath)
├── JarvisApplication.java       @SpringBootApplication
├── application/                 casos de uso e interface
│   ├── ui/                      JarvisFxApplication, MainController; plasma/ = PersonagemVivo, PlasmaVivo, PlasmaEngine, PlasmaView
│   ├── service/                 JarvisApplicationService (orquestra a conversa), PedidosPorTexto, ComandosRapidos,
│   │                            AnotacoesDoDono, ApresentacaoPorVoz, TextoParaFala, ContextoPessoalService, Avaliador...
│   └── dto/                     MensagemChatDto, PecaDto, OpcaoDto
├── domain/                      regras de negócio, sem frameworks
│   ├── general/                 GeneralJarvis, Grupo, RoteadorDeIntencao, MontadorDePrompt, TurnoDeConversa
│   ├── agente/                  Agente, Coordenador (vários agentes em paralelo ou em sequência)
│   ├── provedor/                Peca, Opcao, SeletorDeProvedor (o interruptor das lâmpadas)
│   ├── memoria/ conhecimento/   memória de longo prazo; RAG (Chunker, VetorLexico, Embedder)
│   ├── pessoa/ ambiente/        fichas e papéis; escuta ambiente, voz, ciclos, diário
│   ├── lembrete/ habito/        lembretes e recorrência; hábitos do usuário (com evidência forte)
│   ├── financa/ documento/      finanças em centavos; orçamentos e propostas (rascunho e entrevista)
│   ├── demanda/ agenda/ github/ demandas, agenda, criação de repositório
│   ├── aprendizado/ avaliacao/  análise do aprendizado; teste de inteligência
│   ├── impedimento/ backup/     caderno de impedimentos; backup agendado
│   ├── diario/ privacidade/     diário de palavras-chave; política de privacidade
│   ├── texto/ voice/            normalização de texto; contratos de voz e efeito robótico
│   └── ...
└── infrastructure/              implementações e configuração
    ├── config/                  JarvisConfiguration, ProvedoresConfiguration, JarvisProperties
    ├── provedor/ general/       lâmpadas selecionáveis; fábrica de Generais (LangChain4j)
    ├── tool/                    os Tenentes (@Tool): Agenda, Demandas, GitHub, Memória, Conhecimento, Pessoas,
    │                            Ambiente, Lembretes, Arquivos, Finanças, Documentos, Análise, Web, Sandbox
    ├── sandbox/                 ServicoDeSandbox, ExecutorDeProcesso (Docker isolado)
    ├── voice/                   audio, whisper, piper, elevenlabs, windows
    ├── persistence/             json/ (repositórios em arquivos) e memory/ (agenda de exemplo)
    ├── conhecimento/ web/ arquivos/ documento/ lembrete/ backup/ seguranca/ mcp/ github/ ambiente/
    └── ...
src/main/resources/              application.yml, fxml, css e prompts/ (base, sem-ferramentas e um arquivo por grupo)
scripts/                         instalar-local.ps1, iniciar.ps1, volume-apps.ps1, setup-repo.sh
treino/                          preparar.py, treinar.py e roteiros de treino
docs/                            imagens, diagramas e exemplos de PDF
```

Regra de dependência: a única exceção pragmática no `domain` são as anotações do LangChain4j na interface do General.

**Convenções de código** (verificadas por script nesta revisão): UTF-8 sem BOM, 4 espaços (sem tabs), sem espaço sobrando no fim da linha, arquivos terminando em nova linha, imports em três blocos (bibliotecas e `com.jarvis`, depois `java.*`, depois `static`; cada bloco em ordem alfabética), sem import sem uso e sem nome completo no meio do código. Textos de prompt ficam em `src/main/resources/prompts/` e têm teste de orçamento (base mais os três maiores grupos cabem em 7800 caracteres).

### Como o interruptor funciona

- Cada lâmpada é uma `Opcao<T>`: id, nome, detalhe, uma **fábrica preguiçosa** (a instância só é criada quando a lâmpada é acesa pela primeira vez) e uma **verificação de disponibilidade**. Por isso nenhuma chave é necessária para abrir o app.
- O `SeletorDeProvedor<T>` guarda as lâmpadas de uma peça e qual está acesa. É seguro entre threads e recusa lâmpadas indisponíveis, devolvendo o motivo.
- Existe **um único** `ChatModel` no contexto Spring, o `ChatModelSelecionavel`: a cada mensagem ele repassa o pedido ao modelo da lâmpada acesa. Assim todos os Generais montados pela fábrica usam a lâmpada acesa, e trocar de cérebro não exige reiniciar nada. `SpeechToTextSelecionavel` e `TextToSpeechSelecionavel` fazem o mesmo para ouvido e voz.
- As verificações (`Sondas`) olham: chave presente (nuvem), Ollama no ar com o modelo baixado (`GET /api/tags`), servidor do whisper.cpp respondendo, arquivos do Piper existentes. Rodam em segundo plano, nunca na thread da interface.

## Segurança

**Segredos e dados**

- Nunca versione tokens ou chaves. O `.gitignore` ignora `.env*`, `application-local.yml`, `tools/`, `data/privado/`, `data/sandbox/`, `treino/dados/`, `backups/` e a pasta `arquivos/`. O `application.yml` só lê chaves de variáveis de ambiente.
- Use tokens com o menor escopo e validade curta; revogue qualquer um colado em chat ou log.
- Os dados pessoais ficam em `data/privado/`, trancada para o seu usuário. Ative o **BitLocker** para proteger o disco.
- Memória, pessoas, diário, pesquisa na web e arquivos **recusam** senhas, tokens, chaves, CPF e cartões por regra no código (`FiltroDeSegredos`), não só por instrução ao modelo.
- **Logs sem conteúdo seu:** os logs registram tamanhos, contagens e nomes de ferramentas, não o que você disse nem o que o modelo respondeu. O nível `DEBUG` do pacote `com.jarvis` continua ligado no `application.yml`; use `INFO` se compartilhar logs.

**Execução de código (sandbox)**

- Cada execução é um contêiner Docker novo e descartável: sem rede, sistema de arquivos só de leitura, sem capacidades Linux (`--cap-drop ALL`, `no-new-privileges`), memória, processos e tempo limitados, só a pasta `data/sandbox` montada. O comando é montado como lista (sem shell no seu Windows) e o código vai pela entrada padrão.
- Caminhos de arquivo da sandbox e do Tenente Arquivos recusam `..`, caminho absoluto, unidade de disco e atalhos que apontam para fora.

**Texto que vem de fora é dado, não ordem:** páginas da web, resultados de pontes MCP, trechos de documentos e feeds entram no contexto rotulados; páginas da rede interna, `localhost` e `file://` nunca são abertas; feeds XML são lidos com DOCTYPE proibido.

**Confirmações:** criar repositório, mover ou organizar arquivos e gerar documento só acontecem depois do seu "sim". O Jarvis não apaga arquivos e a sandbox não publica em sites nem usa as suas contas.

**Privacidade:** com as lâmpadas locais acesas nada sai da sua máquina; com nuvem, o conteúdo vai ao provedor escolhido. Com `jarvis.privacidade.somente-local: true`, nenhuma nuvem é aceita. Dados de outras pessoas só vão a cérebro local (veja [Seus dados ficam trancados](#seus-dados-ficam-trancados)).

## Problemas comuns

| Sintoma | Causa provável e o que fazer |
|---|---|
| Lâmpada do Ollama esmaecida: "o Ollama não está rodando" | Abra o aplicativo Ollama e clique em **Verificar de novo**. |
| "o modelo '...' ainda não foi baixado" | `ollama pull qwen3:8b` (ou o modelo definido em `JARVIS_OLLAMA_MODEL`). |
| Resposta do Jarvis diz que não consegue usar ferramentas, ou ignora a agenda | O modelo escolhido pode não suportar ferramentas. Use um da lista com *tools* em [ollama.com/search?c=tools](https://ollama.com/search?c=tools). |
| Lâmpada do ouvido local esmaecida | O `whisper-server` não está rodando na porta 8081. Use `scripts\iniciar.ps1` ou o comando da seção "Ouvido". |
| Lâmpada do Piper esmaecida | Faltam `tools\piper\piper.exe` ou a voz `.onnx` (e o `.onnx.json` ao lado). Rode `scripts\instalar-local.ps1`. |
| "Nenhum microfone compatível encontrado" | Verifique em *Configurações > Privacidade > Microfone* se apps da área de trabalho têm permissão e se o microfone padrão está definido. |
| Janela de erro "Não foi possível iniciar o Jarvis" | Leia a mensagem: costuma ser um valor inválido em `jarvis.*.ativo`. |
| "Não consegui responder... conexão recusada" | O Ollama não está aberto. Abra-o (menu Iniciar) e confira com `ollama list`. |
| `llama-server process has terminated ... CUDA_Host` | O modelo é grande demais para a memória da placa (ex.: `qwen3:14b` em 8 GB). Feche programas que usam a placa, reduza `JARVIS_OLLAMA_CONTEXTO` ou use `qwen3:8b`. |
| "Espaço insuficiente no disco" ao gravar ou baixar | O C: está cheio. Mova os modelos (`OLLAMA_MODELS`) e use o `iniciar.ps1` atualizado para os temporários. |
| "O Piper terminou com erro ... bad allocation" | O Piper cai com textos longos. O Jarvis agora fala em trechos de 220 caracteres e tenta de novo; se voltar, mande o texto que antecede o aviso. |
| `Remove-Item ... ggml-base.dll ... acesso negado` no instalador | O `whisper-server` estava aberto. O instalador atual o fecha; rode de novo. |
| O pedido por voz não é enviado | Whisper na CPU (lento) ou ruído de fundo. Instale o Whisper CUDA; o pedido sai no máximo 25 s depois do chamado. |
| A primeira resposta demora | O Ollama carrega o modelo na memória na primeira chamada (alguns segundos). |
| "Não encontrei o Docker" / "O Docker não respondeu" ao rodar código | Instale e abra o Docker Desktop e rode `docker pull python:3.12-slim` (veja [Sandbox: instalar o Docker](#sandbox-instalar-o-docker)). |
| "Virtualization is disabled in firmware" no Docker Desktop | Ligue Intel VT-x / AMD SVM Mode na BIOS. |
| Resposta demora ou estoura o tempo com o `qwen3:14b` | `JARVIS_OLLAMA_TIMEOUT=300` ou `JARVIS_OLLAMA_CONTEXTO=8192`; se continuar, volte ao `qwen3:8b`. |

## Verificação e limites honestos

**O que foi verificado:** o domínio, a persistência, os clientes HTTP de voz (contra servidores locais falsos), o interruptor, as verificações de disponibilidade, o leitor de áudio do Piper (com executável falso), o motor do personagem e do plasma, a proteção de pastas (de verdade no Linux; no Windows só a montagem dos comandos `icacls`), a escuta ambiente (com sinais sintéticos), o orçamento de prompts, os hábitos, a limpeza da memória e a sandbox (com um Docker de mentira: comando montado, travas, limites e mensagens de erro): **732 testes unitários**. Rodaram **fora do Maven**, contra versões simplificadas das bibliotecas, porque o ambiente de desenvolvimento não alcançava o Maven Central.

**O que só dá para conferir na sua máquina:** o `mvn` com as dependências reais (LangChain4j 1.22.0), a conversa real com o Ollama (qualidade das chamadas de ferramenta do modelo), a janela JavaFX, o microfone e as caixas de som, a separação de vozes com pessoas de verdade, o `icacls` e os scripts `scripts/*.ps1` no Windows, o Docker de verdade, o `treino/treinar.py` e as pontes MCP (a parte mais incerta: a biblioteca é chamada por reflexão).

**Limites que não dependem de código:** a qualidade do cérebro é limitada pelo tamanho do modelo local; reconhecimento de voz por tom e brilho não é biometria; um ajuste fino com poucos dados melhora o jeito de responder, não o raciocínio. Se algo quebrar, abra uma issue com a mensagem de erro.

## Roadmap

O que falta agora não é código novo, e sim rodar de verdade e ajustar o que só aparece na execução real. Depois: persistir a agenda e a memória da conversa, ler PDF e Word, mais agentes e lâmpadas, e CI com GitHub Actions. Está em estudo ligar o Jarvis ao projeto Comander (portal e backend), mas isso depende de autorização para mexer nesses repositórios.

## Apêndice: formato do `demandas.json`

```json
{
  "id": "DEM-001",
  "titulo": "Corrigir falha no login do portal",
  "descricao": "Usuarios relatam erro 500 ao autenticar com SSO.",
  "prioridade": "ALTA",
  "status": "EM_ANDAMENTO"
}
```

- Prioridade: `ALTA`, `MEDIA` ou `BAIXA`. Status: `PENDENTE`, `EM_ANDAMENTO`, `CONCLUIDA` ou `CANCELADA`.
- O caminho é relativo à pasta de onde o Jarvis é iniciado. Rode da raiz do projeto para usar o arquivo de exemplo; se o arquivo não existir, a base começa vazia e é criada na primeira gravação.
