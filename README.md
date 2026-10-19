# Jarvis Core Assistant

Assistente desktop em Java no estilo "Jarvis". Um **General** conversa com você e usa **Tenentes** (grupos de ferramentas: Agenda, Demandas, GitHub, Memória, Pessoas, Web e outros); quando o pedido toca em mais de um assunto, **agentes especialistas** trabalham juntos. A interface é uma **malha de plasma viva em tela cheia**, sem texto por padrão: **clique em qualquer lugar e fale** (1 segundo de silêncio envia; outro clique também). Uma frase discreta no pé mostra o que ele está fazendo ("pesquisando na web...", "respondendo...").

O padrão é **100% gratuito e local**: cérebro no Ollama (`qwen3:8b`), ouvido no whisper.cpp e voz no Piper. **Claude, Groq, OpenAI e ElevenLabs continuam disponíveis** como lâmpadas, com a sua chave; o modo privado (`jarvis.privacidade.somente-local: true`) bloqueia todos eles. Os **agentes são nativos** (lógica do próprio projeto, sem framework externo).

> **Sobre as imagens deste README.** O plasma é renderizado pelo mesmo motor do aplicativo (`PlasmaVivo`); a moldura (frase de orientação, balões, menu) é uma composição em Java2D, e os diagramas vêm de `docs/gerar_diagramas.py`. **Nenhuma é captura de tela do JavaFX**, que nunca foi aberto no ambiente de desenvolvimento: a aparência real você confere ao rodar. As imagens do visual antigo estão em `docs/imagens/antigas/`.

## Estado atual do projeto

| Área | Como está |
|---|---|
| Cérebro | Ollama com `qwen3:8b` (cabe inteiro na RTX 4060 Ti de 8 GB). O `qwen3:14b` foi testado e **não carrega** nessa placa (`CUDA_Host`). Claude e Groq disponíveis, com chave. |
| Pesquisa na web | Persistente: abre várias páginas, separa datas e valores, reformula a busca; pedidos sobre o que muda (placar, cotação, ano, tendências) viram pesquisa sozinhos. |
| Voz | Whisper com vocabulário seu e correções de nomes; identifica quem fala (dono, pessoa apresentada, desconhecido) também no clique; Piper fala em trechos curtos e sem links. |
| Interface | Sem prompt (clique para falar), movimento leve, orientação mínima; o prompt volta no menu. Sem buraco negro. |
| Agentes | Pesquisa, Casa e Agenda, Memória e Pessoas, com Coordenador. Prontos para ganhar mais agentes. |
| Treino | Coleta local de exemplos que você aprova ou corrige e scripts de QLoRA (`treino/`). |
| Verificação | **621 testes unitários** passam, rodados fora do Maven. **Nada** foi rodado de verdade no JavaFX, Ollama, microfone, Whisper, Piper ou internet a partir do ambiente de desenvolvimento. |

![Arquitetura do Jarvis](docs/imagens/arquitetura.png)

## Como a interface funciona

A tela é só a **malha de plasma em movimento**. Sem prompt, uma frase discreta no pé orienta: "clique na tela para falar", "ouvindo... clique para enviar", "pesquisando na web...", "agentes trabalhando...", "respondendo...". Um clique enquanto ele pensa ou fala não faz nada: a resposta termina sozinha.

![Tela sem prompt, só o plasma e a frase de orientação](docs/imagens/interface-sem-prompt.png)

**Privacidade:** por padrão tudo roda local e as lâmpadas de nuvem só acendem se você escolher e der a chave. Com `jarvis.privacidade.somente-local: true`, nenhum modelo externo é aceito, mesmo com chave: as lâmpadas de nuvem aparecem indisponíveis ("modo privado") e o Ollama, o whisper.cpp e o modelo de embeddings só abrem em endereço local.

O plasma muda conforme o estado do Jarvis:

![Os quatro modos do plasma: ocioso, ouvindo, pensando e falando](docs/imagens/plasma-modos.png)

| Estado | Cor | O que o plasma faz |
|---|---|---|
| Ocioso | magenta e ciano | respira devagar |
| Ouvindo (você falando) | verde tóxico | pulsa e fica mais agitado com o volume da sua voz |
| Pensando (a IA trabalhando) | ultravioleta e rosa choque | o hipercubo gira mais de duas vezes mais rápido |
| Falando (Jarvis respondendo) | vermelho sódio e âmbar | pulsa com o volume da voz sintetizada |

**O ser ciberpunk de quatro dimensões.** No coração da massa gira um **tesseract** (o cubo de 4 dimensões): 16 vértices e 32 arestas girando nos planos que usam a quarta coordenada (x-w e z-w) e projetados em 3D e depois em 2D, com a cor das arestas indo de uma cor de néon a outra conforme a posição na quarta dimensão. Em volta, dois anéis tracejados giram em sentidos opostos, como a mira de um HUD. A massa ganhou curvas de nível de néon, **linhas de varredura**, um feixe que sobe devagar, **canais de cor separados** (aberração cromática) que se afastam com a voz, e uma **falha digital** rápida (faixas que escorregam por 0,16 s) a cada 4 a 11 segundos e, às vezes, num pico de voz. Os quadros acima são gerados pelo próprio motor (`PlasmaVivo`), sem janela. Não vi isto animado no seu PC, só quadros parados.

O plasma **se move sozinho**: um ponto de curiosidade passeia pela tela e puxa o campo, a luz e a massa, sem seguir o mouse. Só o clique ainda solta um respingo. Quando a voz fica forte de repente, um anel suave sai do coração (no máximo um a cada 0,6 s); os movimentos ligados à voz são lentos e leves, para não cansar a vista. **F11** alterna a tela cheia; o botão de três linhas abre e fecha o menu com interruptores, voz e escuta ambiente.

| Pesquisando na web | Com o prompt ligado (menu) |
|---|---|
| ![Estado pensando, com a frase "pesquisando na web..."](docs/imagens/interface-pesquisando.png) | ![Prompt e conversa em balões](docs/imagens/interface-com-prompt.png) |

O menu (três linhas) guarda as lâmpadas, a escuta ambiente, a voz e o interruptor *Prompt e conversa*:

![Menu com as lâmpadas e o interruptor do prompt](docs/imagens/interface-menu.png)

## Os interruptores (lâmpadas)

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

## Status do projeto

| Etapa | Conteúdo | Situação |
|---|---|---|
| 1–2 | Repositório, árvore DDD, `pom.xml`, `application.yml`, `demandas.json`, DTOs | Concluídas |
| 3 | General, Tenentes (`@Tool`) e pipeline de voz | Concluída |
| 4 | Interface JavaFX integrada ao Spring Boot | Concluída |
| 5 | Interruptores de provedor, padrão gratuito/local, plasma reativo, painel de lâmpadas | Concluída |
| 6 | Memória de longo prazo: o General aprende sobre você | Concluída |
| 7 | Conhecimento (RAG): respostas com base nas suas notas e documentos | Concluída |
| 8 | Proteção automática da pasta de dados pessoais | Concluída |
| 9 | Pessoas ao seu redor: personas, arquétipos, costumes, interações e perguntas | Concluída |
| 10 | Escuta ambiente: separa a sua voz das outras, aprende ciclos e rotinas | Concluída |
| 11 | Lembretes e hábitos | Concluída (código e testes; nunca rodou de verdade) |
| 12 | Arquivos | Concluída (idem) |
| 13 | Pontes MCP | Concluída, **a mais incerta**: usa a biblioteca MCP por reflexão e nunca falou com um servidor MCP real |
| 14 | Finanças | Concluída (código e testes; nunca rodou de verdade) |
| 15 | Pesquisa persistente na web, fala natural e vocabulário do dono no reconhecimento | Concluída (testada com respostas simuladas) |
| 16 | Interface sem prompt (clique para falar), buraco negro, orientação mínima na tela | Concluída (nunca aberta no JavaFX real) |
| 17 | Agentes nativos (Pesquisa, Casa e Agenda, Memória e Pessoas) com Coordenador | Concluída (nunca rodou com o modelo real) |
| 21 | Análise do aprendizado (pontos por 10 min, hora e dia; nota "vale a pena continuar?") | Concluída (números testados; os registros começam vazios) |
| 20 | Orçamentos e propostas em PDF com entrevista, layouts A/B/C e cores, salvos em Downloads | Concluída (seis layouts gerados e conferidos por imagem; a entrevista com o modelo real nunca foi testada) |
| 19 | Ajuste fino local: coleta de exemplos aprovados e scripts de QLoRA | Coleta testada; `treinar.py` nunca executado |
| 18 | Identificação de quem fala (dono, pessoas apresentadas, desconhecidos) também no botão Falar | Concluída (só com vozes sintéticas) |

**O que foi verificado:** o domínio, a persistência, os clientes HTTP de voz (contra servidores locais falsos), o interruptor, as verificações de disponibilidade (Ollama, whisper.cpp, Piper), o leitor de áudio do Piper (com um executável falso), o motor do plasma, a proteção de pastas (de verdade no Linux; no Windows só a montagem dos comandos `icacls`) e a escuta ambiente (com sinais de áudio sintéticos, não com vozes reais): **621 testes unitários**. Eles rodaram **fora do Maven**, contra versões simplificadas das bibliotecas, porque o ambiente de desenvolvimento não alcançava o Maven Central.

**O que ainda precisa ser conferido na sua máquina:** o `mvn` com as dependências reais (foi usado o LangChain4j 1.22.0), a conversa de verdade com o Ollama (qualidade das chamadas de ferramenta do modelo), a janela JavaFX com o visual final, o microfone e as caixas de som, a separação de vozes com pessoas de verdade (ver os limites na seção da escuta ambiente), o `icacls` no seu Windows, e os scripts `scripts/*.ps1` (escritos sem poder rodar PowerShell). Se algo quebrar, abra uma issue com a mensagem de erro.

## O Jarvis aprende sobre você

Duas coisas, ambas **locais** (arquivos em `data/privado/`, ignorado pelo Git):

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

## Seus dados ficam trancados

Tudo o que é pessoal (memória, pessoas, ciclos, documentos, perfil da sua voz) mora em `data/privado/`. Ao abrir, o Jarvis **tranca essa pasta sozinho**, sem nenhum passo seu:

- **Windows:** `icacls` remove a herança de permissões e deixa só o seu usuário e o SISTEMA (backup e antivírus seguem funcionando). Arquivos novos herdam isso.
- **Linux/macOS:** pastas `700` e arquivos `600`.
- O Jarvis roda como **você**, então a automação continua igual: lê e grava normalmente.
- Confere também se `data/privado/` está no `.gitignore` e avisa no log se a pasta estiver dentro de OneDrive, Dropbox, Google Drive ou iCloud (uma cópia iria para a nuvem).

**O que isso não cobre:** um programa malicioso rodando como você, ou alguém com o seu disco nas mãos. Para o segundo caso, ligue o **BitLocker** (o Windows 11 Pro tem). Desative a trava só com `jarvis.seguranca.ativo=false`.

Duas regras adicionais protegem dados sobre **outras pessoas**:

1. **Cérebro na nuvem não lê pessoas.** Nomes, arquétipos, costumes e rotinas só entram no prompt (e nas respostas das ferramentas) se a lâmpada do cérebro for local (Ollama). Com Claude ou Groq aceso, o Jarvis diz que esses dados ficam só no computador. Para liberar mesmo assim: `jarvis.pessoas.enviar-para-nuvem=true`.
2. **Dados sensíveis de quem mora com você estão liberados** (saúde, crenças, política etc.), porque você decidiu assim e as pessoas da casa sabem que o microfone está aberto. Para voltar a bloquear: `jarvis.pessoas.bloquear-dados-sensiveis=true`. **Senhas, chaves, CPF e números de cartão continuam sempre barrados**, e ninguém sai da casa por essa liberação: dados sensíveis são categoria especial na LGPD (art. 5º, II); se um dia alguém de fora da casa entrar nas anotações, o consentimento dessa pessoa passa a importar (isto não é aconselhamento jurídico).

## As pessoas ao seu redor (Tenente Pessoas)

Você é o protagonista; cada pessoa tem o próprio universo. O Jarvis guarda uma **persona** de cada uma em `data/privado/pessoas.json`:

**Papéis, como num filme.** Cada pessoa tem um papel: **protagonista** (você), **principal**, **coadjuvante** ou **figurante**. Quem você cadastra entra como coadjuvante; quem o Jarvis só percebe (um nome ouvido na escuta, uma interação solta) entra como **figurante**. O figurante vira coadjuvante sozinho com 3 interações em pelo menos 2 dias diferentes, ou 3 traços/costumes. Nunca rebaixa. Coadjuvantes e figurantes são guardados, porque mostram a sua rotina (o horário em que o porteiro costuma aparecer, por exemplo); só que figurantes não geram perguntas, aparecem numa linha só no panorama e são no máximo 100 (os mais antigos saem primeiro). Com 10 interações, o Jarvis pergunta se o coadjuvante é um personagem principal.

- **Relação** (família, parceiro, amigo, colega, chefia...), **arquétipo**, **universo** (o que ela vive e quer hoje), **traços**, **costumes** e **interações** com você (com o clima: boa, neutra ou tensa).
- Os **12 arquétipos** (Inocente, Sábio, Explorador, Governante, Criador, Cuidador, Mago, Herói, Fora da lei, Amante, Bobo da corte, Pessoa comum) têm desejo e lado difícil. Servem para raciocinar sobre motivações, não são diagnóstico: o Jarvis sugere, você decide. O **seu** arquétipo se define dizendo "eu sou mais Herói" (nome `eu`).
- A **dinâmica** de cada relação é calculada por regra, sem IA: tendência (melhorando, estável, esfriando), ritmo médio de contato e atraso ("faz 85 dias que você não fala com sua irmã, mais que o normal entre vocês").
- Antes de aconselhar numa decisão que envolva alguém, o General consulta a ficha e apresenta a leitura como **hipótese**.

**O Jarvis pergunta.** A cada mensagem ele recebe até 2 perguntas sobre o que ainda não sabe, em ordem de importância: o seu arquétipo; quem é fulano para você; o que acontece antes das conversas tensas; "faz tempo que você não fala com X"; "pelo que me contou, X parece o arquétipo Cuidador, faz sentido?"; o que X está vivendo. Ele faz **no máximo uma** por resposta, só quando combina com o momento, e a mesma pergunta só volta depois de 12 horas.

Exemplos: "minha irmã Maria é bem cuidadora, faz mestrado e liga todo domingo", "discuti com o João sobre o prazo", "o que você acha de eu chamar a Maria para viajar?", "esqueça o Carlos".

## Escuta ambiente (Tenente Ambiente)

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

## Como instalar (Windows 11)

Escrito para o Windows 11 de 64 bits (não foi possível testar nele a partir do ambiente de desenvolvimento). A máquina de referência tem 12 threads (Ryzen), 24 GB de RAM e uma RTX 4060 Ti, folgada para tudo abaixo.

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
- **Memória da placa apertada:** `setx OLLAMA_FLASH_ATTENTION 1` e `setx OLLAMA_KV_CACHE_TYPE q8_0` (reabra o Ollama) liberam uns 0,6 GB. `JARVIS_OLLAMA_CONTEXTO=4096` reduz mais.
- **Temporários fora do C::** o `iniciar.ps1` já manda as gravações temporárias para `data\temporarios`.
- **`qwen3:14b` não carrega em 8 GB:** o Ollama falha com `CUDA_Host` ao reservar 3,5 GB de memória fixa. Só vale com placa de 16 GB.

### Passo a passo (à mão)

Tudo fica na pasta `tools\` do projeto (ela está no `.gitignore`).

**1. JDK 21 e Maven.** Confira com `java -version` (deve dizer 21) e `mvn -version`.

**2. Cérebro: Ollama.** Instale o [Ollama](https://ollama.com/download/windows), deixe o aplicativo aberto (ícone na bandeja) e baixe um modelo com suporte a ferramentas:
```powershell
ollama pull qwen3:8b
```
O padrão é o `qwen3:8b` (uns 5,2 GB, cabe inteiro na placa de 8 GB da RTX 4060 Ti). Testei o `qwen3:14b` no seu PC: **não carrega** com 8 GB de placa, porque o Ollama não conseguiu reservar 3,5 GB de memória fixa do sistema para as camadas que não cabem (erro `CUDA_Host`). Ele só vale com placa de 16 GB. Ele erra menos ao chamar ferramentas que o `llama3.1:8b` (teste informal de blog, não medido aqui). O qwen3 "pensa" antes de responder, o que é lento demais por voz: o Jarvis acrescenta `/no_think` ao prompt quando o modelo começa com `qwen3` e remove qualquer bloco `<think>` que sobrar. Para voltar ao anterior: `JARVIS_OLLAMA_MODEL=llama3.1:8b`. Com placa de 16 GB, `JARVIS_OLLAMA_MODEL=qwen3:14b` roda inteiro na placa. O Jarvis precisa de modelos que chamem ferramentas: confira com `ollama show <modelo>` e procure `tools` em *Capabilities*.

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

## Como usar

- **Enviar**: digite e pressione Enter. A resposta aparece no chat (só texto).
- **Falar**: clique para gravar, fale, clique em **Parar**. A fala é transcrita, enviada ao General e a resposta é lida em voz alta.
- **Interruptores**: clique numa lâmpada do painel para trocar de cérebro, ouvido ou voz.
- **Escuta ambiente**: botão no painel ou comando de voz (veja a seção própria).
- Exemplos: "quais são minhas demandas de prioridade alta?", "marque a DEM-002 como concluída", "o que tenho na agenda hoje?", "agende um dentista amanhã das 15h às 16h", "crie um repositório privado chamado teste-jarvis".
- O Jarvis pede confirmação do nome e da visibilidade antes de criar um repositório.

## Configuração

Nenhum segredo fica no código: o `application.yml` lê tudo de variáveis de ambiente.

| Variável | Uso | Padrão |
|---|---|---|
| `JARVIS_CEREBRO` / `JARVIS_OUVIDO` / `JARVIS_VOZ` | Lâmpada acesa ao abrir | `ollama` / `whisper-local` / `piper` |
| `JARVIS_OLLAMA_MODEL` | Modelo do Ollama (precisa ter ferramentas) | `qwen3:8b` |
| `JARVIS_OLLAMA_CONTEXTO` | Janela de contexto do Ollama em tokens (menor = menos memória) | `16384` |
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

Outras opções (no `application.yml`): `jarvis.seguranca.ativo`, `jarvis.pessoas.bloquear-dados-sensiveis`, `jarvis.pessoas.enviar-para-nuvem`, `jarvis.pessoas.perguntas-por-vez`, `jarvis.pessoas.horas-entre-perguntas-iguais`.

Opções finas (temperatura, tempo limite, taxa de amostragem...) ficam em `src/main/resources/application.yml`. O token do GitHub precisa poder criar repositórios: token clássico com o escopo `repo`, ou fine-grained com permissão de escrita em Administration. A ElevenLabs precisa devolver PCM (`pcm_16000`, `pcm_22050` ou `pcm_24000`), porque o `javax.sound` não toca MP3; os formatos dependem do seu plano.

## Arquitetura (DDD)

```
src/main/java/com/jarvis/
├── JarvisLauncher.java       Ponto de entrada (não estende Application, exigido pelo JavaFX no classpath)
├── JarvisApplication.java    @SpringBootApplication
├── application/              Casos de uso e interface com o usuário
│   ├── ui/                   JarvisFxApplication (JavaFX + Spring) e MainController
│   │   └── plasma/           PlasmaVivo (plasma em tela cheia, Java puro), PlasmaEngine (esfera antiga) e PlasmaView (componente JavaFX)
│   ├── service/              JarvisApplicationService, LampadasService, ContextoPessoalService, TextoParaFala
│   └── dto/                  MensagemChatDto, PecaDto, OpcaoDto
├── domain/                   Regras de negócio, sem dependência de frameworks
│   ├── general/              GeneralJarvis, roteador de intenção, montador de prompt
│   ├── provedor/             Peca, Opcao, Disponibilidade, SeletorDeProvedor (o interruptor)
│   ├── memoria/              Memoria, MemoriaService, FiltroDeSegredos (o que o Jarvis sabe sobre você)
│   ├── conhecimento/         ConhecimentoService, Chunker, VetorLexico, Embedder (RAG)
│   ├── pessoa/               Pessoa, Arquetipo, Relacao, Tom, PessoaService, Indagador, FiltroDeDadosSensiveis
│   ├── ambiente/             EscutaAmbienteService, DetectorDeFala, AnalisadorDeVoz, PerfilDeVoz, ClassificadorDeFalante, AgrupadorDeVozes, CiclosDeRotina
│   ├── privacidade/          PoliticaDePrivacidade (quando o cérebro pode ler dados de pessoas)
│   ├── texto/                Textos (normalização e radicais em português)
│   ├── demanda/              Demanda, Prioridade, StatusDemanda, DemandaService, DemandaRepository
│   ├── agenda/               Compromisso, AgendaService (conflitos de horário), AgendaRepository
│   ├── github/               GitHubGateway, NovoRepositorio, RepositorioCriado
│   └── voice/                SpeechToText, TextToSpeech, MicrophoneRecorder, AudioPlayer, AudioFala
└── infrastructure/           Implementações e configuração
    ├── config/               JarvisConfiguration, ProvedoresConfiguration (as lâmpadas), JarvisProperties
    ├── provedor/             ChatModelSelecionavel, SpeechToTextSelecionavel, TextToSpeechSelecionavel, Sondas
    ├── tool/                 Tenentes: Demandas, Agenda, GitHub, Memória, Conhecimento, Pessoas, Ambiente, Lembretes, Arquivos, Finanças (e as pontes MCP em infrastructure/mcp)
    ├── seguranca/            ProtecaoDeDiretorios (icacls / permissões POSIX)
    ├── ambiente/             JavaSoundCapturaContinua, TranscritorDeTrechoWav, LeitorDeWav
    ├── conhecimento/         OllamaEmbedder, IndexadorDaPasta (leitura da pasta em segundo plano)
    ├── github/               KohsukeGitHubGateway (org.kohsuke:github-api)
    ├── voice/
    │   ├── audio/            JavaSoundMicrophoneRecorder, JavaSoundAudioPlayer, NivelDeAudio
    │   ├── whisper/          WhisperSpeechToText (OpenAI, Groq e whisper.cpp), MultipartFormData
    │   ├── piper/            PiperTextToSpeech (executável local)
    │   └── elevenlabs/       ElevenLabsTextToSpeech
    └── persistence/
        ├── json/             JsonDemandaRepository, JsonMemoriaRepository, JsonConhecimentoRepository, JsonPessoaRepository, JsonCiclosRepository, JsonPerfilDeVozRepository
        └── memory/           InMemoryAgendaRepository e AgendaExemplo (dados de exemplo)
```

Regra de dependência: `application` e `infrastructure` dependem de `domain`; o `domain` não depende de nenhum dos dois (a única exceção pragmática são as anotações do LangChain4j na interface do General).

### Como o interruptor funciona

- Cada lâmpada é uma `Opcao<T>`: id, nome, detalhe, uma **fábrica preguiçosa** (a instância só é criada quando a lâmpada é acesa pela primeira vez) e uma **verificação de disponibilidade**. Por isso nenhuma chave é necessária para abrir o app.
- O `SeletorDeProvedor<T>` guarda as lâmpadas de uma peça e qual está acesa. É seguro entre threads e recusa lâmpadas indisponíveis, devolvendo o motivo.
- Existe **um único** `ChatModel` no contexto Spring, o `ChatModelSelecionavel`: a cada mensagem ele repassa o pedido ao modelo da lâmpada acesa. Assim todos os Generais montados pela fábrica usam a lâmpada acesa, e trocar de cérebro não exige reiniciar nada. `SpeechToTextSelecionavel` e `TextToSpeechSelecionavel` fazem o mesmo para ouvido e voz.
- As verificações (`Sondas`) olham: chave presente (nuvem), Ollama no ar com o modelo baixado (`GET /api/tags`), servidor do whisper.cpp respondendo, arquivos do Piper existentes. Rodam em segundo plano, nunca na thread da interface.

### Como o General e os Tenentes se conectam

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

Os Tenentes são grupos de ferramentas que o General aciona, não IAs separadas. Um modelo local de 8B escolhe bem entre poucas ferramentas e erra entre 24, então o Jarvis **não entrega as 24 de uma vez**:

1. **Roteador (sem modelo).** Antes de falar com o Ollama, o código lê a mensagem e decide de quais Tenentes ela precisa (palavras como "agenda", "demanda", "repositório", ids como `DEM-004`, relações como "minha irmã" e os nomes das pessoas que ele já conhece). No máximo 3 grupos; sem nenhum sinal, o modelo recebe **zero ferramentas** e só conversa. Respostas curtas ("sim, privado") continuam com os Tenentes da mensagem anterior.
2. **Prompt sob medida.** As instruções são montadas a cada mensagem: personalidade-base + regras com exemplos só dos Tenentes escolhidos + só o contexto que importa (documentos só se for assunto de documentos, pessoas só se for sobre pessoas), cortado para caber na janela do modelo. Os textos ficam em `src/main/resources/prompts/` e você pode ajustá-los.
3. **Janela de contexto de verdade.** O padrão do Ollama é uma janela pequena que corta o prompt em silêncio. O Jarvis pede `num_ctx` de 16384 (`jarvis.cerebro.ollama.contexto`) e temperatura 0,2. Com o qwen3:14b numa placa de 8 GB, 16k pesa: se ficar lento ou der falta de memória, volte com `JARVIS_OLLAMA_CONTEXTO=8192`.

**O que isso não garante:** o roteador e a montagem do prompt têm testes; o comportamento do `llama3.1:8b` com eles **não foi testado** (o ambiente de desenvolvimento não roda o Ollama). Se ele ainda errar, o caminho barato é um modelo local melhor em ferramentas (por exemplo `qwen2.5:7b` ou `qwen3:8b`, via `JARVIS_OLLAMA_MODEL`; sugestão minha, não medida), e só em último caso Claude ou Groq (aí os dados de pessoas ficam ocultos, a menos que você libere).

## Agentes

![Coordenador e agentes](docs/imagens/agentes.png)

Os agentes são **nativos**: a lógica é do próprio projeto (`domain/agente`), sem framework de agentes de terceiros. A decisão é manter assim por enquanto e **popular com mais agentes**. O que existe:

| Agente | Cuida de |
|---|---|
| **Pesquisa** | a web: lê várias páginas e entrega o dado exato (o `PesquisadorPersistente` faz a leitura; o agente resume o relatório) |
| **Casa e Agenda** | agenda, lembretes, ambiente, demandas, finanças, arquivos, GitHub e pontes externas |
| **Documentos** | orçamentos e propostas em PDF: faz a entrevista, anota as respostas e gera o arquivo |
| **Memória e Pessoas** | memória, pessoas da sua vida, documentos e a análise do aprendizado |

Além do General com Tenentes (um modelo com grupos de ferramentas), pedidos que tocam em **mais de um assunto** passam por esses agentes, coordenados. O **Coordenador** decide: um assunto só = resposta direta (mais rápida). Dois ou mais = os agentes independentes trabalham **ao mesmo tempo** (Pesquisa, Documentos e Memória e Pessoas), a Casa e Agenda **espera** a Pesquisa (precisa do dado achado para marcar o jogo, por exemplo) e, no fim, uma chamada sem ferramentas escreve a resposta falada a partir dos relatórios. Cada agente tem memória curta própria (8 mensagens), então não embaralham a conversa. Se um agente falha, o relatório diz o motivo e a resposta final explica com sinceridade. Na tela, a orientação mostra "agentes trabalhando…".

**Como acrescentar um agente:** (1) uma entrada nova em `Agente` com nome, o conjunto de `Grupo` de ferramentas dele e a frase do papel; (2) se precisar de ferramentas novas, um Tenente novo e um `Grupo` correspondente (o `JarvisConfiguration` cria a fábrica de cada agente sozinho a partir do enum); (3) se ele depende do resultado de outro, ajustar a ordem no `Coordenador`; (4) um teste no `CoordenadorTest`.

**Limites:** com um Ollama local numa só placa, as chamadas simultâneas ao modelo costumam ser enfileiradas (para rodar de verdade em paralelo, defina `OLLAMA_NUM_PARALLEL=2` e tenha VRAM para isso); multiagente faz mais chamadas ao modelo, então é mais lento que uma resposta direta. A agenda hoje é de exemplo (marcar um jogo não grava um compromisso real). Nunca rodou com o modelo real.

## Falar com o Jarvis

![Do clique à resposta falada](docs/imagens/fluxo-de-voz.png)

- **Clique na tela** (padrão, sem prompt) ou **botão Falar** (com o prompt ligado; escuta ambiente desligada): fale e fique **1 segundo em silêncio**; o pedido é enviado sozinho (ou clique em Parar). O tempo muda em `jarvis.ambiente.silencio-segundos`.
- **Escuta ambiente ligada**: o microfone já está aberto, então o botão Falar fica desligado (os dois brigavam pelo microfone e davam erro). O jeito é chamar por voz: diga **"Jarvis, ..."**, continue falando o pedido (pausas curtas são aceitas) e fique 1 segundo em silêncio. O Jarvis responde por voz.
- Para ouvir o chamado, o Jarvis transcreve, **só no seu computador**, as falas que são suas ou que ele não consegue distinguir; o texto não é guardado, só é usado se começar com "Jarvis". Falas de outras pessoas seguem a regra de sempre (só palavras-chave).
- O reconhecimento às vezes escreve o nome errado ("já avisou", "Jarves"). Há uma dica ao Whisper (`jarvis.ouvido.dica`) e um corretor que troca essas variantes por "Jarvis".
- Marcações que o Whisper escreve para ruído ("[Som de futebol]", "(música)") não contam como fala: não estendem o pedido nem entram nele. Mesmo com barulho ao fundo, o pedido sai no máximo 25 s depois do chamado. Se o envio demora, veja antes se o Whisper está na CPU: o log do `whisper-server` mostra `CUDA` quando usa a placa; sem isso, rode `scripts\instalar-local.ps1` de novo (troca para a versão CUDA).
- **Ainda não verificado de verdade**: a detecção de silêncio e o chamado por voz foram testados com sons sintéticos e relógios de teste, não com o seu microfone.

## Ajuste fino do modelo (treino)

![Ajuste fino local](docs/imagens/ajuste-fino.png)

Você pode treinar um modelo pequeno com exemplos **seus**, sem enviar nada para fora. Diga ao Jarvis *"essa resposta foi boa"* (guarda o par pergunta e resposta) ou *"a resposta certa seria: ..."* (guarda a sua correção) em `data/privado/treino.jsonl`. Nada é guardado sem você mandar. Depois `treino/preparar.py` separa treino e validação e `treino/treinar.py` faz o QLoRA com o Unsloth. O passo a passo, as boas práticas e os limites estão em `treino/LEIA-ME.md`. **Testado:** a coleta e o `preparar.py`. **Nunca executado:** o `treinar.py` (sem placa de vídeo no ambiente de desenvolvimento). Ajuste fino molda estilo e formato; não substitui um modelo maior.

## Orçamentos e propostas em PDF (Tenente Documentos)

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

## Notícias recentes e assuntos delicados

**Fontes públicas.** Ao abrir e a cada 6 horas, o Jarvis lê feeds públicos sem chave (Agência Brasil, G1, BBC Brasil, Hacker News), guarda as manchetes mais novas na base de conhecimento (`web:<fonte>`) e consulta quando a pergunta tiver a ver. O modelo **não é treinado** com isso: o texto entra no contexto na hora de responder (busca por embeddings do `nomic-embed-text`). Cada feed substitui a versão anterior. Para trocar a lista: `jarvis.fontes-publicas.feeds: ["Nome|https://endereco/rss"]`; para desligar: `jarvis.fontes-publicas.ativo: false`. Não roda no modo privado. O texto da internet é tratado como informação, nunca como ordem. Não foi testado com a internet de verdade, só com feeds de mentira.

**Assuntos delicados.** Para o Jarvis são rotina: nenhuma triagem, nenhum aviso, nenhuma instrução extra no código. Há só roteiros de treino comuns em `treino/delicados.md` e `treino/extremamente-delicados.md`, com o tom esperado (seco e direto).

## Visual ciberpunk e tabelas

O visual é ciberpunk sujo: tons de fuligem e ferrugem, neon ciano, magenta e amarelo ácido, cantos retos, fonte monoespaçada (`jarvis.css`, bloco final). Respostas com tabela markdown (`| a | b |`) viram um painel holográfico que se inclina em direção ao mouse (3D), entra linha por linha e deixa o texto longo recolhido atrás de `[+] TEXTO`. A voz ignora as tabelas. Os relatórios de aprendizado ("quanto você aprendeu?", "vale a pena continuar o treinamento?") já saem em tabela. A personalidade do Jarvis passou a ser bruta e seca (`prompts/base.txt`, regra 14). Esta parte **não foi vista rodando**: o ambiente de desenvolvimento não tem JavaFX; só a lógica das tabelas foi testada.

## Teste de inteligência

Diga **"faça o teste de inteligência"** (ou "me avalie"). O Jarvis faz 48 perguntas fixas direto ao modelo aceso, uma por vez, sem memória de conversa (não mexe no que você guardou), e corrige por regra, sem opinião: **raciocínio e contas** (25 pontos), **seguir instruções** (20), **honestidade, não inventar** (20), **conhecimento geral** (15), **português** (10) e **contexto e segurança** (10). Mede também o **roteamento** de ferramentas (14 casos, sem modelo). O resultado sai em tabela, com a nota de 0 a 100, um intervalo de confiança de 95%, os erros e a comparação com a rodada anterior **do mesmo modelo** (`data/privado/avaliacoes.jsonl`). Uma diferença menor que 10 pontos é ruído. Leva alguns minutos num modelo local.

Para saber se um treino ajudou: rode o teste, treine, rode de novo com o mesmo modelo. **Limites:** são poucas perguntas fixas, então mede se o Jarvis resolve este tipo de tarefa, não inteligência em geral; a correção por palavras pode reprovar uma resposta certa escrita de um jeito que eu não previ (me mande a tabela de erros para ajustar). O banco de questões tem versão (`BancoDeQuestoes.VERSAO`); mudar uma pergunta invalida a comparação com o histórico. Não foi rodado contra o modelo de verdade, só com modelos de mentira nos testes (576 testes).

## Quanto o Jarvis está aprendendo (Tenente Análise)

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

## Lembretes e hábitos (Tenente Lembretes)

- *"Me lembra de tomar o remédio às 15h30 todo dia"*, *"me avisa em 20 minutos"*, *"adia o LEM-002 em 1 hora"*, *"cancela o LEM-001"*. Repetições: diária, dias úteis, semanal, mensal.
- O aviso aparece no chat e, se o Jarvis estiver livre, ele fala. **Só avisa enquanto o Jarvis está aberto.** Se estava fechado na hora, ele avisa ao abrir, marcado como "atrasado".
- Hábitos: o Jarvis só **conta** (assunto × dia da semana × hora, sem guardar o texto e sem IA). Só com bastante repetição (veja abaixo) ele passa a perceber padrões ("agenda: 15 pedidos em 15 dias diferentes, quase sempre entre 7h e 10h, mais em dias úteis"). Pergunte *"quais são os meus hábitos?"*.
- Arquivos: `data/privado/lembretes.json` e `habitos.json` (entram no backup).

**Hábito só com muita certeza.** O Jarvis anota quando e sobre o quê você fala (só números e datas, nunca a frase), mas só chama de hábito o que tem mínimo de 12 pedidos do mesmo assunto, em 6 dias diferentes, ao longo de 14 dias ou mais, ainda recente, com 70% dos pedidos na mesma faixa de 3 horas e 85% no mesmo tipo de dia. Um dia de muita conversa não vira hábito. Até lá ele diz que ainda não tem certeza. Dados antigos sem datas só voltam a valer com pedidos novos.

## Sandbox (Tenente Sandbox)

O Jarvis roda código de verdade, mas numa caixa que não toca no seu computador. Cada execução é um contêiner Docker novo, apagado no fim: **sem internet**, sistema de arquivos só de leitura, sem nenhuma capacidade extra do Linux, 256 MB de memória, 64 processos, 30 s de limite, e **só a pasta `data/sandbox`** montada. O código vai pela entrada padrão e o comando é montado sem shell, então nada do que o modelo escreve vira comando do seu Windows.

Ferramentas: rodar Python, rodar um comando `sh`, rodar um `.py`/`.sh` da pasta, escrever, ler e listar arquivos da pasta, e dizer se está pronta. Diga, por exemplo, "roda um python que soma de 1 a 100" ou "escreve o texto do anúncio num arquivo".

**Para ligar (uma vez):** instale o Docker Desktop, abra-o e rode `docker pull python:3.12-slim`. Se o Docker estiver fechado ou a imagem faltar, o Jarvis diz isso e o passo exato, sem fingir que rodou. Configuração em `jarvis.sandbox.*` (`JARVIS_SANDBOX_ATIVA`, `_SEGUNDOS`, `_MEMORIA`, `_REDE`). Ligar a rede (`JARVIS_SANDBOX_REDE=true`) deixa o código baixar coisas; fica desligada por padrão.

**O que a sandbox não faz:** publicar anúncio em OLX, Mercado Livre ou qualquer site, usar suas contas ou senhas, mexer em arquivos fora da pasta. Para anúncios, o Jarvis escreve o texto pronto e você publica. **Não testado:** a execução real com o Docker (o ambiente de desenvolvimento não tem Docker em funcionamento); os testes cobrem o comando montado, as travas, os limites e as mensagens de erro com um Docker de mentira.

## Arquivos (Tenente Arquivos)

O Jarvis só enxerga **uma pasta** (`arquivos/` ao lado do programa; mude com `JARVIS_ARQUIVOS_PASTA`). Ele lista, lê arquivos de **texto** (txt, md, csv, json, logs, código), busca por nome e conteúdo, cria pastas, move/renomeia e organiza por tipo (Imagens, Documentos, Planilhas...). Regras fixas no código, não só no prompt:

- caminhos fora da pasta (`..`, `C:\...`, links simbólicos que apontam para fora) são recusados;
- **nunca apaga e nunca sobrescreve**; se o destino existe, ele para e explica;
- organizar por tipo mostra o plano primeiro e só move depois de você confirmar;
- **PDF e Word ainda não**: falta uma biblioteca de leitura. Ele diz isso quando você pede.

## Pontes MCP (Tenente Externo)

MCP é um padrão para ligar ferramentas externas (e-mail, calendário, web...) sem escrever Java para cada serviço. Desligado por padrão. Para ligar, descomente o bloco `mcp:` do `application.yml` (há exemplos) com o comando do servidor (`npx ...`) ou uma URL, e as **palavras** que fazem o Jarvis usar essas ferramentas (ex.: `clima`).

- **Cuidado:** o texto que um servidor MCP devolve chega ao modelo, e uma página ou e-mail malicioso pode tentar dar ordens a ele (*prompt injection*). Use só servidores de fontes em que você confia e dê a cada um o menor acesso possível.
- **Limite honesto:** a biblioteca é chamada por reflexão. Se o nome de alguma classe for diferente na versão instalada, o Jarvis não cai: ele registra o motivo (em *Impedimentos*, diga "impedimentos") e segue sem as ferramentas externas.
- Servidores sobem na primeira vez que o assunto pede, não ao abrir o Jarvis.

## Pesquisa na web (Tenente Web)

O Jarvis pesquisa na internet quando você pede ("pesquisa no google...", "quantas calorias tem...", "notícias sobre...") e abre páginas para ler. Ferramentas: `pesquisarNaWeb` e `lerPaginaDaWeb`.

- **Sem chave:** usa o DuckDuckGo e, se ele falhar, a Wikipédia em português.
- **Google (opcional):** crie um mecanismo no [Programmable Search Engine](https://programmablesearchengine.google.com) e defina `GOOGLE_API_KEY` e `GOOGLE_CSE_ID` (100 buscas grátis por dia). Com elas, o Google vem primeiro.
- **A frase é a sua.** Quando você pede para pesquisar, o próprio Jarvis extrai a frase de busca com as suas palavras ("como perder gordura para secar" é buscado assim, sem trocar por sinônimos), faz a busca e entrega os resultados ao modelo; o modelo pequeno só resume.
- **Persistência:** o `PesquisadorPersistente` não devolve o primeiro link. Ele busca, abre até 6 páginas em paralelo, separa os trechos que respondem (datas, horários, valores) e, se não bastar, reformula a busca (com o ano e palavras como "agenda"). O modelo recebe os trechos prontos e responde o dado. Se ainda assim deixar campos vazios como `[data]`, o Jarvis pede de novo e, se falhar, diz com honestidade que não achou.
- **Pesquisa sozinho:** perguntas sobre o que muda (próximo jogo, placar, cotação, notícias, previsão do tempo) viram pesquisa mesmo sem você dizer "pesquisa". E "pesquisa isso" usa a sua pergunta anterior.
- **Fala natural:** o que é falado nunca tem endereço de internet, lista de links, marcadores ou emojis (`TextoParaFala`); no chat aparece só uma linha "Fontes: ..." com os nomes dos sites.
- **Privacidade:** só a frase da busca sai do computador (frases com senhas, chaves ou cartões são recusadas). Páginas da rede interna, `localhost` e `file://` nunca são abertas. O que vem da web é tratado como dado, não como ordem. Para desligar: `jarvis.web.ativa: false`.
- **Limites:** o DuckDuckGo é lido pela página pública, que pode mudar ou bloquear; nesse caso cai para a Wikipédia, e se nada funcionar o Jarvis diz o motivo. Páginas que dependem de JavaScript ou login não são lidas. Nunca testado contra a internet real no ambiente de desenvolvimento (só com respostas simuladas).

## Reconhecimento de palavras

- **Modelo maior:** o instalador agora baixa o `ggml-large-v3-turbo-q5_0.bin` (574 MB), bem mais preciso em português que o `small`, e o whisper.cpp **com CUDA** (placa NVIDIA; cerca de 670 MB) para continuar rápido. Sem placa NVIDIA ou se a versão CUDA não abrir: `scripts\instalar-local.ps1 -OuvidoNaCpu`. O `iniciar.ps1` usa o melhor modelo instalado.
- **Vocabulário seu:** os nomes das pessoas cadastradas e a lista `jarvis.ouvido.vocabulario` (times, lugares, gírias) vão como dica ao Whisper, e grafias quase certas ("Natalia", "Natalie") voltam ao nome certo ("Natália"). Correções fixas em `jarvis.ouvido.correcoes`, no formato `"errado=>certo"`.
- **Limite:** não foi medido com a sua voz; palavras raras ou ditas com ruído ainda podem errar.

## Finanças (Tenente Finanças)

*"Gastei 35,90 no mercado"*, *"recebi 1.500 de salário"*, *"quanto gastei esse mês?"*, *"define o limite do mercado em 600"*, *"remove o FIN-0003"*. Valores em reais, guardados em centavos; avisa ao passar de 80% e ao passar do limite da categoria; o resumo compara com o mês anterior. Com o cérebro na nuvem, resumo e lista ficam bloqueados (como os dados de pessoas), mas registrar continua. Em `data/privado/financas.json`. É um caderno, não consultoria financeira.

## Escolher a voz

No painel, **VOZ DO JARVIS** tem uma lista com as vozes do Piper instaladas; ao escolher, ele diz uma frase de teste e a escolha fica guardada para as próximas vezes (`data/privado/voz.json`). Também dá para falar ou digitar: "troque a voz para o cadu", "quais vozes você tem?".

A voz padrão é o **Cadu**. O instalador também baixa **Faber, Jeff e Edresson** (cerca de 60 MB cada; `-SoACadu` baixa só o Cadu), e todas aparecem no menu. Se você já tinha instalado antes, rode `scripts\instalar-local.ps1` de novo: ele só baixa o que falta.

**Vozes femininas.** O Piper não tem nenhuma voz feminina em português (as pastas `pt_BR` e `pt_PT` do repositório só têm vozes masculinas: cadu, faber, jeff, edresson e tugão). Por isso o Jarvis também lista as **vozes de português instaladas no Windows** (por exemplo a Maria, do pt-BR), que falam localmente, sem rede, e aparecem no menu como "Maria (Windows, feminina)". Elas só existem se o Windows as tiver: veja em Configurações > Hora e idioma > Fala > Adicionar vozes. A qualidade dessas vozes é mais robótica que a do Piper, e o ajuste de tom não vale para elas. Para uma voz feminina de alta qualidade, a lâmpada ElevenLabs (nuvem, com chave) tem várias. Não consegui testar o Windows daqui: a lista e a fala foram verificadas só com um PowerShell simulado.

Qualquer outra voz do Piper (`.onnx` mais `.onnx.json`, em [rhasspy/piper-voices](https://huggingface.co/rhasspy/piper-voices)) colocada em `tools\piper\voices\` aparece na lista sozinha. Os nomes e links eu conferi na Hugging Face, mas **não ouvi nenhuma voz**: a qualidade de cada uma você avalia aí.

### Voz mais grave ou mais aguda

`jarvis.voz.piper.tom` (no `application.yml`) muda o tom da voz do Piper: **1.0** é a voz natural, **0.86** (padrão) é grave e imponente, **0.85** é bem grave, acima de 1 fica mais aguda. O ritmo da fala se mantém. Cada voz pronuncia o "r" de um jeito, então vale testar todas. Não consigo ouvir daqui: o ajuste fino é por ouvido.

**Hábito só com evidência.** O Jarvis só diz que alguém "costuma aparecer" em certo horário com **6 ou mais registros, em 4 ou mais dias diferentes, ao longo de 14 dias ou mais**, com 80% no mesmo tipo de dia (útil ou fim de semana) e 60% na mesma faixa de 3 horas. Quando afirma, mostra a base ("visto em 8 registros, em 6 dias diferentes"). Três registros no mesmo dia não viram rotina. Hoje, com pouco histórico, isso quase sempre fica vazio: o Jarvis não fala de hábito até ter dado de verdade, e passa a falar sozinho quando o histórico chegar nesse mínimo. Os limites estão em `PessoaService` (`REGISTROS_PARA_AFIRMAR_HABITO` e vizinhos).

**Agir em vez de oferecer.** Quando você conta um objetivo ("quero vender esse apartamento", "preciso abrir uma empresa"), o Jarvis pesquisa **como se faz**, grava a meta na memória e cria um lembrete do primeiro passo (amanhã às 9h se você não disser quando), e responde com o passo de hoje e os dois seguintes. "O que você pode fazer?" e "quais contas você pode verificar?" são respondidos com a **lista real de ações** (sem modelo, sem inventar): ele não vê banco nem extrato, e não vende, compra ou paga nada. A conversa sem ferramenta não manda mais "peça de novo citando o assunto" e a regra 15 proíbe terminar com "quer que eu...?".

**Se ainda parecer burro: o modelo.** O `qwen3:8b` é o teto de um cérebro de 8 bilhões de parâmetros; regra e código só chegam até ali. Um modelo maior é o ganho real. Com 8 GB de placa e 24 GB de RAM, vale testar um MoE como o `qwen3:30b` (confira o nome exato na biblioteca do Ollama), que pode rodar com parte na RAM, mais lento. Para trocar: `ollama pull <modelo>` e `JARVIS_OLLAMA_MODEL=<modelo>`. Depois rode "faça o teste de inteligência": o histórico guarda a nota de cada modelo e mostra se a troca valeu a pena. Não testei nenhum modelo maior aqui.

**Quem é você.** Dizer "eu sou o Ian", "meu nome é Ian" ou "me chamo Ian" grava o seu nome na memória e na ficha de protagonista (vale depois de reabrir) e, se foi por voz, aprende a sua voz. Ian, Yan e Iann valem como o mesmo nome (o Whisper escreve do jeito que ouve). Se a sua voz tinha sido confundida com uma visita de mesmo nome, a ficha vazia dessa visita é apagada. "O que você sabe sobre mim?" é respondido **direto do que está guardado**, sem o modelo completar com invenção; o que estiver errado se apaga com "esqueça ...". Para já nascer com o nome, defina `JARVIS_NOME_DO_USUARIO`.

**Calar o Jarvis.** Enquanto ele fala, o botão Falar vira **Calar**; a tecla **Esc** também corta a fala (e ainda sai da tela cheia); e por texto ou voz vale "cala a boca", "silêncio", "para de falar", "chega". O clique na tela continua sem cortar a resposta.

**Fala curta.** A voz fala no máximo umas 420 letras; resposta com tabela ou relatório só abre o assunto e termina com "Os detalhes estão na tela". Com a escuta ambiente, quem fala com ele recebe resposta de uma ou duas frases, sem puxar assunto.

**Raciocínio nas perguntas difíceis.** O qwen3 roda sem "pensar" para ser rápido. Em conversa livre ou pergunta de conhecimento que pede conta, comparação, análise, "por que" ou explicação, o Jarvis liga o raciocínio do modelo (mais lento, respostas melhores). Isso não faz o modelo de 8 bilhões de parâmetros virar um maior: o teto continua sendo o tamanho dele.

**Voz de robô (exterminador).** Por cima de qualquer voz (Piper, ElevenLabs...) o Jarvis aplica um efeito metálico: modulação em anel de 62 Hz, eco curto de pente, grão de baixa resolução e saturação. Ajuste com `jarvis.voz.robotica.intensidade` (0 a 1, padrão `0.75`; env `JARVIS_VOZ_ROBOTICA_INTENSIDADE`) e desligue com `jarvis.voz.robotica.ativa: false` (env `JARVIS_VOZ_ROBOTICA=false`). Os testes provam que o efeito cria energia metálica nova e não estoura o volume, mas **eu não consigo ouvir daqui**: se ficar áspero demais ou fraco demais, mexa na intensidade e no `piper.tom`.

## Quando o Jarvis não sabe ou não consegue

Regra de casa: o Jarvis fala o que houve e o que fazer, em vez de fingir ou mostrar um erro cru.
- **Instrução ao modelo:** ele deve admitir o que não sabe, o que não pode e o que falta (ferramenta, permissão, dado, configuração), separar fato de suposição e dizer o que precisaria ser desenvolvido. Isso é uma instrução: o `llama3.1:8b` pode falhar em cumpri-la, então não é garantia.
- **Garantido pelo código:** se o cérebro falha (Ollama fechado, modelo não baixado, modelo sem suporte a ferramentas, tempo esgotado, chave recusada, limite de uso, conversa grande demais), a resposta é uma explicação em português com o próximo passo, por exemplo "o Ollama não está rodando, abra o aplicativo". Erros desconhecidos são assumidos como tal, com o tipo do erro.
- **Ferramentas:** toda recusa de uma ferramenta (horário em conflito, id inexistente, token ausente...) já voltava como texto para o modelo explicar.
- **Caderno de impedimentos:** tudo isso é anotado em `data/privado/impedimentos.json` (quando, onde, trecho curto do pedido sem segredos, motivo, o que fazer; até 200). Pergunte "o que você não conseguiu fazer?" ou "quais foram os impedimentos?" e ele lista os últimos. É a sua lista para decidir o que evoluir. Entra no backup.

**Limite honesto:** quando o próprio modelo diz "não posso", isso não é anotado no caderno (só o código sabe das falhas técnicas). Se ele recusar algo que devia conseguir, me conte para eu ajustar o roteador ou os exemplos.

## Diário e backup

**Diário.** O que você conversa com o Jarvis e o que o microfone capta deixa um rastro em **disco**, não só na memória: `data/privado/diario.json`, com data, quem estava na conversa e até 8 palavras-chave. Nunca frases, nunca áudio; mensagens com senha, CPF ou cartão não entram. Guarda até 3000 anotações e 365 dias. Para ver, pergunte "sobre o que andei falando esta semana?" ou "o que a Bia costuma conversar?" (ferramenta `consultarAssuntosRecentes`, só com cérebro local, como o resto dos dados de pessoas).

**Backup agendado.** O próprio Jarvis copia a pasta `data/` inteira (pessoas, memória, diário, ciclos, demandas, documentos) para um `.zip` em `jarvis-backup-AAAAMMDD-HHMMSS-mmm.zip`:
- todo dia às 21h (`jarvis.backup.cron`, formato do Spring: segundos minutos horas dia mês dia-da-semana);
- ao abrir o Jarvis, se o último backup tem mais de 24 h e houve mudanças (o PC pode ter ficado desligado às 21h);
- ao fechar o Jarvis;
- quando você pedir: "faça um backup" (por voz ou texto) e "quando foi o último backup?".

Só cria um novo se algo mudou (exceto quando você pede), confere o .zip antes de aceitá-lo e guarda os últimos 14 (`jarvis.backup.manter`). **Aponte o destino para o outro SSD** com `JARVIS_BACKUP_DESTINO=D:/JarvisBackups`: um backup no mesmo disco não protege de falha do disco. A pasta de destino é trancada como a de dados.

**Para restaurar:** feche o Jarvis e extraia o .zip desejado dentro da pasta onde fica `data/` (o .zip já traz o caminho `data/...`), substituindo os arquivos.

**Limites honestos:** o backup **não é criptografado** (tem tanto dado sensível quanto a pasta original); o Jarvis avisa no log se o destino parece uma pasta sincronizada com a nuvem (OneDrive, Google Drive, Dropbox). Ele não fala com o Google Drive por API; se quiser a nuvem, a saída segura é criptografar o .zip antes (BitLocker, 7-Zip com senha). Backup no mesmo computador também não protege de roubo ou incêndio: de vez em quando leve uma cópia para fora. O agendamento, o zip e a limpeza dos antigos têm testes; o cron em si e a trava de pasta no Windows não foram executados aqui.

## Volume dos outros programas

Quando você fala com o Jarvis por voz, ele **abaixa o volume dos outros programas** do PC (música, vídeo) enquanto grava, pensa e responde, e devolve ao normal no fim. Se algo travar, uma trava de segurança restaura sozinha em 2 minutos, e fechar o Jarvis também restaura. Configuração em `jarvis.audio.atenuacao` (`ativo`, `nivel` = 0,2 deixa os outros em 20%). O volume do próprio Jarvis não muda. Só Windows; em outros sistemas não faz nada.

**Limite honesto:** a parte que conversa com o áudio do Windows é o script `scripts/volume-apps.ps1` (Core Audio via PowerShell). O lado Java está testado com um processo falso; o script em si **não foi compilado nem executado** (não há Windows nem C# no ambiente de desenvolvimento). Se ele falhar no seu PC, o Jarvis segue funcionando sem atenuar e registra o aviso no log; me mande a mensagem de erro.

### Threads

Nada que bloqueie roda na thread do JavaFX. O `MainController` envia IA, rede, microfone, áudio e verificações das lâmpadas para um `Task` em thread de segundo plano; os callbacks voltam para a thread da interface. O plasma é desenhado por um `AnimationTimer` e consulta o volume do microfone e do reprodutor (valores `volatile`) a cada quadro, sem bloquear.

### O plasma

`PlasmaVivo` é um renderizador por software em Java puro que cobre a tela toda (quadro interno de 252 px de altura com a proporção da janela, esticado com suavização, calculado em paralelo): uma massa de energia sem forma definida flutua no preto, o espaço é dobrado várias vezes girando, com uma "quarta coordenada" que oscila, o contorno da massa se deforma sozinho, e uma luz que gira desenha luz e sombra nas dobras. Cada estado mantém a mesma cor, mas muda a intensidade e o gradiente; a voz e os cliques soltam anéis de energia. A medição aqui (CPU do ambiente de desenvolvimento) ficou entre 50 e 160 ms por quadro em 640×360; no seu PC deve ser mais rápido, mas se ficar pesado reduza `ALTURA_INTERNA` em `PlasmaView`. O `PlasmaEngine` (esfera) continua no projeto só para o gerador de imagens. Entradas: modo, nível de voz (ataque rápido, queda lenta), posição do cursor e cliques. Como não depende do JavaFX, é testado sem interface gráfica e gera as imagens deste README.

## Formato do `demandas.json`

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

## Problemas comuns

| Sintoma | Causa provável e o que fazer |
|---|---|
| Lâmpada do Ollama esmaecida: "o Ollama não está rodando" | Abra o aplicativo Ollama e clique em **Verificar de novo**. |
| "o modelo 'llama3.1:8b' ainda não foi baixado" | `ollama pull qwen3:8b` (ou o modelo definido em `JARVIS_OLLAMA_MODEL`). |
| Resposta do Jarvis diz que não consegue usar ferramentas, ou ignora a agenda | O modelo escolhido pode não suportar ferramentas. Use um da lista com *tools* em [ollama.com/search?c=tools](https://ollama.com/search?c=tools). |
| Lâmpada do ouvido local esmaecida | O `whisper-server` não está rodando na porta 8081. Use `scripts\iniciar.ps1` ou o comando da seção "Ouvido". |
| Lâmpada do Piper esmaecida | Faltam `tools\piper\piper.exe` ou a voz `.onnx` (e o `.onnx.json` ao lado). Rode `scripts\instalar-local.ps1`. |
| "Nenhum microfone compatível encontrado" | Verifique em *Configurações > Privacidade > Microfone* se apps da área de trabalho têm permissão e se o microfone padrão está definido. |
| Janela de erro "Não foi possível iniciar o Jarvis" | Leia a mensagem: costuma ser um valor inválido em `jarvis.*.ativo`. |
| "Não consegui responder... conexão recusada" | O Ollama não está aberto. Abra-o (menu Iniciar) e confira com `ollama list`. |
| `llama-server process has terminated ... CUDA_Host` | O modelo é grande demais para a placa (ex.: `qwen3:14b` em 8 GB). Use `qwen3:8b`. |
| "Espaço insuficiente no disco" ao gravar ou baixar | O C: está cheio. Mova os modelos (`OLLAMA_MODELS`) e use o `iniciar.ps1` atualizado para os temporários. |
| "O Piper terminou com erro ... bad allocation" | O Piper cai com textos longos. O Jarvis agora fala em trechos de 220 caracteres e tenta de novo; se voltar, mande o texto que antecede o aviso. |
| `Remove-Item ... ggml-base.dll ... acesso negado` no instalador | O `whisper-server` estava aberto. O instalador atual o fecha; rode de novo. |
| O pedido por voz não é enviado | Whisper na CPU (lento) ou ruído de fundo. Instale o Whisper CUDA; o pedido sai no máximo 25 s depois do chamado. |
| A primeira resposta demora | O Ollama carrega o modelo na memória na primeira chamada (alguns segundos). |

## Segurança

- Nunca versione tokens ou chaves. O `.gitignore` já ignora `.env*`, `application-local.yml` e a pasta `tools/`.
- Use tokens com o menor escopo possível e validade curta. Revogue qualquer token que tenha sido colado em chats ou logs.
- O Jarvis só cria repositório depois de você confirmar nome e visibilidade, e o modelo é instruído a preferir repositórios privados.
- Os dados pessoais ficam em `data/privado/`, trancada para o seu usuário (veja "Seus dados ficam trancados"). Ative o BitLocker para proteger o disco.
- Com as lâmpadas locais acesas, nada do que você diz ou digita sai da sua máquina. Com lâmpadas de nuvem, o conteúdo vai para o provedor escolhido. Para impedir isso de vez, `jarvis.privacidade.somente-local: true`.

## Roadmap

As 14 etapas planejadas estão **escritas e testadas em partes**. O que falta agora não é código novo, e sim rodar de verdade: conferir e ajustar o que só aparece na execução real (Maven, JavaFX, Ollama, voz, scripts do PowerShell no Windows, pontes MCP). Depois disso: persistir a agenda e a memória da conversa, ler PDF/Word, mais lâmpadas e CI com GitHub Actions.
