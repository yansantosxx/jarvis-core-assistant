# Jarvis Core Assistant

Assistente desktop em Java no estilo "Jarvis". Um **General Jarvis** (orquestrador) conversa com você e delega o trabalho a **Tenentes** especialistas (GitHub, Agenda e Demandas). A interface é de ficção científica: um **plasma** que muda de cor e de ritmo conforme o que o Jarvis está fazendo, **pulsa com a sua voz e com a voz dele** e **segue o cursor** do mouse.

O padrão é **100% gratuito e local**: cérebro no Ollama, ouvido no whisper.cpp e voz no Piper. Nada de chave de API para abrir o app. Quando quiser, você acende outra lâmpada (Claude, Groq, OpenAI, ElevenLabs) pelo painel da própria interface.

![O plasma segue o cursor e pulsa com a voz](docs/imagens/plasma-animado.gif)

> **Sobre as imagens deste README.** São renderizações, não capturas de tela do JavaFX. O plasma é desenhado pelo mesmo motor do aplicativo (`PlasmaEngine`); a moldura da janela (painel, chat, botões) é uma composição que imita o layout do `main.fxml`. A aparência real pode diferir em detalhes como fontes e sombras. Veja [`docs/imagens/LEIAME.md`](docs/imagens/LEIAME.md).

## Como a interface funciona

O plasma muda conforme o estado do Jarvis:

![Os quatro modos do plasma: ocioso, ouvindo, pensando e falando](docs/imagens/plasma-modos.png)

| Estado | Cor | O que o plasma faz |
|---|---|---|
| Ocioso | azul e ciano | respira devagar |
| Ouvindo (você falando) | verde-água | pulsa e fica mais agitado com o volume da sua voz |
| Pensando (a IA trabalhando) | violeta | gira mais rápido |
| Falando (Jarvis respondendo) | âmbar | pulsa com o volume da voz sintetizada |

Em qualquer estado o plasma reage ao **cursor** (em toda a janela): o fluxo de energia é puxado na direção dele, a esfera se inclina levemente, as faíscas se aproximam e um clique solta uma onda.

| Ocioso | Ouvindo |
|---|---|
| ![Janela no estado ocioso](docs/imagens/interface-ocioso.png) | ![Janela no estado ouvindo](docs/imagens/interface-ouvindo.png) |
| **Pensando** | **Falando** |
| ![Janela no estado pensando](docs/imagens/interface-pensando.png) | ![Janela no estado falando](docs/imagens/interface-falando.png) |

## Os interruptores (lâmpadas)

Cada peça do Jarvis tem um interruptor com várias lâmpadas. **Só uma fica acesa por vez.** O painel à direita da janela mostra todas; clique para trocar.

| Peça | Para que serve | Lâmpadas (a primeira é a padrão) |
|---|---|---|
| **Cérebro** | modelo de linguagem | **Ollama** (local) · Claude (nuvem) · Groq (nuvem) |
| **Ouvido** | transcrição da sua fala | **whisper.cpp** (local) · Groq Whisper (nuvem) · OpenAI Whisper (nuvem) |
| **Voz** | fala do Jarvis | **Piper** (local) · ElevenLabs (nuvem) |

- A barra **verde** ao lado do nome marca opções grátis e locais; a **âmbar**, opções de nuvem (usam sua chave).
- Uma lâmpada **apagada e esmaecida** está indisponível agora (ex.: falta a chave, o Ollama não está aberto, o modelo não foi baixado). Passe o mouse para ver o motivo; se tentar acendê-la, o Jarvis explica no chat e **mantém a lâmpada atual acesa**.
- O botão **Verificar de novo** refaz as verificações (por exemplo, depois de abrir o Ollama).
- O painel fica travado enquanto o Jarvis está ouvindo, pensando ou falando.
- A troca vale já na próxima mensagem, e a memória da conversa continua.

![Painel com as lâmpadas de nuvem acesas](docs/imagens/interface-lampadas-nuvem.png)

## Status do projeto

| Etapa | Conteúdo | Situação |
|---|---|---|
| 1–2 | Repositório, árvore DDD, `pom.xml`, `application.yml`, `demandas.json`, DTOs | Concluídas |
| 3 | General (`@AiService`), Tenentes (`@Tool`) e pipeline de voz | Concluída |
| 4 | Interface JavaFX integrada ao Spring Boot | Concluída |
| 5 | Interruptores de provedor, padrão gratuito/local, plasma reativo, painel de lâmpadas | Concluída |
| 6 | Memória de longo prazo: o General aprende sobre você | Concluída |
| 7 | Conhecimento (RAG): respostas com base nas suas notas e documentos | Concluída |
| 8–11 | Lembretes e hábitos, Arquivos, pontes MCP, Finanças | Planejadas (veja o Roadmap) |

**O que foi verificado:** o domínio, a persistência, os clientes HTTP de voz (contra servidores locais falsos), o interruptor, as verificações de disponibilidade (Ollama, whisper.cpp, Piper), o leitor de áudio do Piper (com um executável falso) e o motor do plasma: **152 testes unitários**. Eles rodaram **fora do Maven**, contra versões simplificadas das bibliotecas, porque o ambiente de desenvolvimento não alcançava o Maven Central.

**O que ainda precisa ser conferido na sua máquina:** o `mvn` com as dependências reais (foi usado o LangChain4j 1.22.0), a conversa de verdade com o Ollama (qualidade das chamadas de ferramenta do modelo), a janela JavaFX com o visual final, o microfone e as caixas de som, e os scripts `scripts/*.ps1` (escritos sem poder rodar PowerShell). Se algo quebrar, abra uma issue com a mensagem de erro.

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

### Passo a passo (à mão)

Tudo fica na pasta `tools\` do projeto (ela está no `.gitignore`).

**1. JDK 21 e Maven.** Confira com `java -version` (deve dizer 21) e `mvn -version`.

**2. Cérebro: Ollama.** Instale o [Ollama](https://ollama.com/download/windows), deixe o aplicativo aberto (ícone na bandeja) e baixe um modelo com suporte a ferramentas:
```powershell
ollama pull llama3.1:8b
```
O `llama3.1:8b` ocupa uns 5 GB e cabe na GPU da RTX 4060 Ti; se faltar memória de vídeo, o Ollama completa com a RAM e continua funcionando, só mais devagar. Para usar outro modelo com ferramentas (por exemplo `qwen3:8b`), baixe-o e defina `JARVIS_OLLAMA_MODEL`. O Jarvis precisa de modelos que chamem ferramentas: confira com `ollama show <modelo>` e procure `tools` em *Capabilities*. Observação: modelos com "modo de raciocínio" (como o `qwen3`) podem se comportar de forma diferente com ferramentas; o padrão `llama3.1:8b` foi escolhido por ser o mais simples, mas isso ainda não foi testado de ponta a ponta.

**3. Voz: Piper.** Baixe [`piper_windows_amd64.zip`](https://github.com/rhasspy/piper/releases/download/2023.11.14-2/piper_windows_amd64.zip) e extraia dentro de `tools\` (deve existir `tools\piper\piper.exe`). Baixe a voz em português do Brasil para `tools\piper\voices\`:
- [`pt_BR-faber-medium.onnx`](https://huggingface.co/rhasspy/piper-voices/resolve/main/pt/pt_BR/faber/medium/pt_BR-faber-medium.onnx)
- [`pt_BR-faber-medium.onnx.json`](https://huggingface.co/rhasspy/piper-voices/resolve/main/pt/pt_BR/faber/medium/pt_BR-faber-medium.onnx.json)

Teste fora do Jarvis: `echo Olá, sou o Jarvis. | tools\piper\piper.exe -m tools\piper\voices\pt_BR-faber-medium.onnx -f teste.wav`.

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
- Exemplos: "quais são minhas demandas de prioridade alta?", "marque a DEM-002 como concluída", "o que tenho na agenda hoje?", "agende um dentista amanhã das 15h às 16h", "crie um repositório privado chamado teste-jarvis".
- O Jarvis pede confirmação do nome e da visibilidade antes de criar um repositório.

## Configuração

Nenhum segredo fica no código: o `application.yml` lê tudo de variáveis de ambiente.

| Variável | Uso | Padrão |
|---|---|---|
| `JARVIS_CEREBRO` / `JARVIS_OUVIDO` / `JARVIS_VOZ` | Lâmpada acesa ao abrir | `ollama` / `whisper-local` / `piper` |
| `JARVIS_OLLAMA_MODEL` | Modelo do Ollama (precisa ter ferramentas) | `llama3.1:8b` |
| `OLLAMA_BASE_URL` | Endereço do Ollama | `http://localhost:11434` |
| `WHISPER_BASE_URL` | Endereço do servidor do whisper.cpp | `http://127.0.0.1:8081/v1` |
| `PIPER_EXECUTAVEL`, `PIPER_MODELO` | Caminhos do Piper e da voz | `tools/piper/piper.exe`, `tools/piper/voices/pt_BR-faber-medium.onnx` |
| `ANTHROPIC_API_KEY`, `ANTHROPIC_MODEL` | Claude | sem chave; `claude-sonnet-5-5` |
| `GROQ_API_KEY`, `GROQ_MODEL` | Groq (cérebro e ouvido) | sem chave; `llama-3.3-70b-versatile` |
| `OPENAI_API_KEY` | OpenAI Whisper | sem chave |
| `ELEVENLABS_API_KEY`, `ELEVENLABS_VOICE_ID` | ElevenLabs | sem chave |
| `GITHUB_TOKEN` | Tenente GitHub | sem token |
| `JARVIS_DEMANDAS_PATH` | Caminho do JSON de demandas | `data/demandas.json` |
| `JARVIS_MEMORIA_PATH` | Arquivo da memória de longo prazo | `data/privado/memoria.json` |
| `JARVIS_CONHECIMENTO_PASTA` | Pasta dos seus documentos (RAG) | `data/privado/conhecimento` |
| `JARVIS_EMBEDDING_MODEL` | Modelo de embeddings do Ollama | `nomic-embed-text` |

Opções finas (temperatura, tempo limite, taxa de amostragem...) ficam em `src/main/resources/application.yml`. O token do GitHub precisa poder criar repositórios: token clássico com o escopo `repo`, ou fine-grained com permissão de escrita em Administration. A ElevenLabs precisa devolver PCM (`pcm_16000`, `pcm_22050` ou `pcm_24000`), porque o `javax.sound` não toca MP3; os formatos dependem do seu plano.

## Arquitetura (DDD)

```
src/main/java/com/jarvis/
├── JarvisLauncher.java       Ponto de entrada (não estende Application, exigido pelo JavaFX no classpath)
├── JarvisApplication.java    @SpringBootApplication
├── application/              Casos de uso e interface com o usuário
│   ├── ui/                   JarvisFxApplication (JavaFX + Spring) e MainController
│   │   └── plasma/           PlasmaEngine (renderizador em Java puro) e PlasmaView (componente JavaFX)
│   ├── service/              JarvisApplicationService, LampadasService, TextoParaFala
│   └── dto/                  MensagemChatDto, PecaDto, OpcaoDto
├── domain/                   Regras de negócio, sem dependência de frameworks
│   ├── general/              GeneralJarvis (@AiService)
│   ├── provedor/             Peca, Opcao, Disponibilidade, SeletorDeProvedor (o interruptor)
│   ├── memoria/              Memoria, MemoriaService, FiltroDeSegredos (o que o Jarvis sabe sobre você)
│   ├── conhecimento/         ConhecimentoService, Chunker, VetorLexico, Embedder (RAG)
│   ├── texto/                Textos (normalização e radicais em português)
│   ├── demanda/              Demanda, Prioridade, StatusDemanda, DemandaService, DemandaRepository
│   ├── agenda/               Compromisso, AgendaService (conflitos de horário), AgendaRepository
│   ├── github/               GitHubGateway, NovoRepositorio, RepositorioCriado
│   └── voice/                SpeechToText, TextToSpeech, MicrophoneRecorder, AudioPlayer, AudioFala
└── infrastructure/           Implementações e configuração
    ├── config/               JarvisConfiguration, ProvedoresConfiguration (as lâmpadas), JarvisProperties
    ├── provedor/             ChatModelSelecionavel, SpeechToTextSelecionavel, TextToSpeechSelecionavel, Sondas
    ├── tool/                 Tenentes: Demandas, Agenda, GitHub, Memória, Conhecimento
    ├── conhecimento/         OllamaEmbedder, IndexadorDaPasta (leitura da pasta em segundo plano)
    ├── github/               KohsukeGitHubGateway (org.kohsuke:github-api)
    ├── voice/
    │   ├── audio/            JavaSoundMicrophoneRecorder, JavaSoundAudioPlayer, NivelDeAudio
    │   ├── whisper/          WhisperSpeechToText (OpenAI, Groq e whisper.cpp), MultipartFormData
    │   ├── piper/            PiperTextToSpeech (executável local)
    │   └── elevenlabs/       ElevenLabsTextToSpeech
    └── persistence/
        ├── json/             JsonDemandaRepository, JsonMemoriaRepository, JsonConhecimentoRepository
        └── memory/           InMemoryAgendaRepository e AgendaExemplo (dados de exemplo)
```

Regra de dependência: `application` e `infrastructure` dependem de `domain`; o `domain` não depende de nenhum dos dois (a única exceção pragmática é a anotação `@AiService` do General).

### Como o interruptor funciona

- Cada lâmpada é uma `Opcao<T>`: id, nome, detalhe, uma **fábrica preguiçosa** (a instância só é criada quando a lâmpada é acesa pela primeira vez) e uma **verificação de disponibilidade**. Por isso nenhuma chave é necessária para abrir o app.
- O `SeletorDeProvedor<T>` guarda as lâmpadas de uma peça e qual está acesa. É seguro entre threads e recusa lâmpadas indisponíveis, devolvendo o motivo.
- Existe **um único** `ChatModel` no contexto Spring, o `ChatModelSelecionavel`: a cada mensagem ele repassa o pedido ao modelo da lâmpada acesa. Assim o `@AiService` do General continua com a ligação automática, e trocar de cérebro não exige reiniciar nada. `SpeechToTextSelecionavel` e `TextToSpeechSelecionavel` fazem o mesmo para ouvido e voz.
- As verificações (`Sondas`) olham: chave presente (nuvem), Ollama no ar com o modelo baixado (`GET /api/tags`), servidor do whisper.cpp respondendo, arquivos do Piper existentes. Rodam em segundo plano, nunca na thread da interface.

### Como o General e os Tenentes se conectam

O `GeneralJarvis` é uma interface anotada com `@AiService`. O LangChain4j gera a implementação, usa o `ChatModel` selecionável, a memória de conversa (janela das últimas 30 mensagens) e todos os beans com métodos `@Tool`. O prompt de sistema fica em `src/main/resources/prompts/general-jarvis.txt`.

| Tenente | Ferramentas |
|---|---|
| Demandas | `listarDemandas`, `buscarDemandasPorPrioridade`, `atualizarStatusDemanda` (reescreve o `data/demandas.json`) |
| Agenda | `listarCompromissosDoDia`, `listarProximosCompromissos`, `agendarCompromisso`, `cancelarCompromisso` (dados em memória) |
| GitHub | `criarRepositorioGitHub` |
| Memória | `lembrarSobreUsuario`, `esquecerMemoria`, `listarMemorias`, `buscarNasMemorias` |
| Conhecimento | `buscarNosMeusDocumentos`, `anotar`, `atualizarIndiceDaPasta`, `listarFontes`, `esquecerFonte` |

Os Tenentes são grupos de ferramentas que o General aciona, não IAs separadas. Com um modelo local de 8B, passar de uns 12 a 15 ferramentas deixa a escolha menos confiável (hoje são 17); com Claude ou Groq isso melhora. Se na prática o modelo local se confundir, o próximo passo é agrupar as ferramentas por assunto.

### Threads

Nada que bloqueie roda na thread do JavaFX. O `MainController` envia IA, rede, microfone, áudio e verificações das lâmpadas para um `Task` em thread de segundo plano; os callbacks voltam para a thread da interface. O plasma é desenhado por um `AnimationTimer` e consulta o volume do microfone e do reprodutor (valores `volatile`) a cada quadro, sem bloquear.

### O plasma

`PlasmaEngine` é um renderizador por software (320×320, cerca de 7 ms por quadro) escrito em Java puro: soma de ondas senoidais distorcidas formando "veias" de energia, paleta por modo com transição suave, anéis tracejados, 64 faíscas, halo e reflexo. Entradas: modo, nível de voz (ataque rápido, queda lenta), posição do cursor e cliques. Como não depende do JavaFX, é testado sem interface gráfica e gera as imagens deste README.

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
| "o modelo 'llama3.1:8b' ainda não foi baixado" | `ollama pull llama3.1:8b` (ou o modelo definido em `JARVIS_OLLAMA_MODEL`). |
| Resposta do Jarvis diz que não consegue usar ferramentas, ou ignora a agenda | O modelo escolhido pode não suportar ferramentas. Use um da lista com *tools* em [ollama.com/search?c=tools](https://ollama.com/search?c=tools). |
| Lâmpada do ouvido local esmaecida | O `whisper-server` não está rodando na porta 8081. Use `scripts\iniciar.ps1` ou o comando da seção "Ouvido". |
| Lâmpada do Piper esmaecida | Faltam `tools\piper\piper.exe` ou a voz `.onnx` (e o `.onnx.json` ao lado). Rode `scripts\instalar-local.ps1`. |
| "Nenhum microfone compatível encontrado" | Verifique em *Configurações > Privacidade > Microfone* se apps da área de trabalho têm permissão e se o microfone padrão está definido. |
| Janela de erro "Não foi possível iniciar o Jarvis" | Leia a mensagem: costuma ser um valor inválido em `jarvis.*.ativo`. |
| A primeira resposta demora | O Ollama carrega o modelo na memória na primeira chamada (alguns segundos). |

## Segurança

- Nunca versione tokens ou chaves. O `.gitignore` já ignora `.env*`, `application-local.yml` e a pasta `tools/`.
- Use tokens com o menor escopo possível e validade curta. Revogue qualquer token que tenha sido colado em chats ou logs.
- O Jarvis só cria repositório depois de você confirmar nome e visibilidade, e o modelo é instruído a preferir repositórios privados.
- Com as lâmpadas locais acesas, nada do que você diz ou digita sai da sua máquina. Com lâmpadas de nuvem, o conteúdo vai para o provedor escolhido.

## Roadmap

Decisões já tomadas, na ordem de construção:

| Etapa | Tenente | O que faz |
|---|---|---|
| 8 | Lembretes e hábitos | avisa na hora certa; conta, sem usar IA, quando e o que você costuma pedir, e usa isso no perfil |
| 9 | Arquivos | lê, busca e organiza uma pasta sua, sem sair dela |
| 10 | Pontes MCP | e-mail, calendário real e web, ligados por configuração via MCP (*Model Context Protocol*: ferramentas externas padronizadas, sem escrever um Tenente em Java para cada serviço) |
| 11 | Finanças | registra gastos e resume o mês |

Também no radar: conferir e ajustar o que só aparece na execução real (modelo local, voz, janela, scripts do PowerShell), persistir a agenda e a memória da conversa, mais lâmpadas e CI com GitHub Actions.
