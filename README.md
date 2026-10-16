# Jarvis Core Assistant

Assistente desktop em Java no estilo "Jarvis", com arquitetura hierárquica de agentes: um **General Jarvis** (orquestrador, Claude via LangChain4j) que delega para **Tenentes** especialistas (GitHub, Agenda e Demandas). Interface em JavaFX e pipeline de voz com Whisper (entrada) e ElevenLabs (saída).

## Status do projeto

| Etapa | Conteúdo | Situação |
|---|---|---|
| 1 | Script do repositório e árvore DDD | Concluída |
| 2 | `pom.xml`, `application.yml`, `demandas.json` e DTOs | Concluída |
| 3 | General (`@AiService`), Tenentes (`@Tool`) e pipeline de voz | Concluída |
| 4 | Interface JavaFX integrada ao Spring Boot | Concluída |

O que já foi verificado: a lógica de domínio, a persistência em JSON, os clientes HTTP de Whisper e ElevenLabs (contra um servidor local falso) e o comportamento dos Tenentes, com 30 testes unitários (executados fora do Maven, com um executor mínimo, porque o ambiente de desenvolvimento não alcançava o Maven Central). O que ainda precisa ser conferido na sua máquina: o `mvn` com as dependências reais, a conversa com o Claude, a janela JavaFX e o microfone e as caixas de som reais.

## Requisitos

- JDK 21
- Maven 3.9+
- Uma chave da Anthropic (obrigatória). As chaves de OpenAI, ElevenLabs e o token do GitHub são opcionais para abrir o app: sem elas, só o recurso correspondente avisa o que falta.
- Linux: bibliotecas gráficas do JavaFX (GTK 3) instaladas.

## Como executar

```bash
export ANTHROPIC_API_KEY="..."
export OPENAI_API_KEY="..."          # voz: transcrição (Whisper)
export ELEVENLABS_API_KEY="..."      # voz: fala
export ELEVENLABS_VOICE_ID="..."     # id da voz escolhida na ElevenLabs
export GITHUB_TOKEN="..."            # Tenente GitHub

mvn test
mvn spring-boot:run
```

No Windows (PowerShell), use `$env:ANTHROPIC_API_KEY="..."` no lugar de `export`.

Se `ANTHROPIC_API_KEY` não estiver definida, o Jarvis mostra uma janela de erro explicando o que falta.

## Como usar

- **Enviar**: digite e pressione Enter (ou clique em Enviar). A resposta aparece no chat.
- **Falar**: clique para começar a gravar, fale, e clique em **Parar**. A fala é transcrita, enviada ao General e a resposta é lida em voz alta. Mensagens digitadas recebem resposta só em texto.
- Exemplos: "quais são minhas demandas de prioridade alta?", "marque a DEM-002 como concluída", "o que tenho na agenda hoje?", "agende um dentista amanhã das 15h às 16h", "crie um repositório privado chamado teste-jarvis".
- O Jarvis pede confirmação do nome e da visibilidade antes de criar um repositório.

## Arquitetura (DDD)

```
src/main/java/com/jarvis/
├── JarvisLauncher.java       Ponto de entrada (não estende Application, exigido pelo JavaFX no classpath)
├── JarvisApplication.java    @SpringBootApplication
├── application/              Casos de uso e interface com o usuário
│   ├── ui/                   JarvisFxApplication (JavaFX + Spring) e MainController
│   ├── service/              JarvisApplicationService, TextoParaFala
│   └── dto/                  MensagemChatDto
├── domain/                   Regras de negócio, sem dependência de frameworks
│   ├── general/              GeneralJarvis (@AiService)
│   ├── demanda/              Demanda, Prioridade, StatusDemanda, DemandaService, DemandaRepository
│   ├── agenda/               Compromisso, AgendaService (conflitos de horário), AgendaRepository
│   ├── github/               GitHubGateway, NovoRepositorio, RepositorioCriado
│   └── voice/                SpeechToText, TextToSpeech, MicrophoneRecorder, AudioPlayer, AudioFala
└── infrastructure/           Implementações e configuração
    ├── config/               JarvisConfiguration (beans), JarvisProperties
    ├── tool/                 Tenentes: TenenteDemandasTools, TenenteAgendaTools, TenenteGitHubTools
    ├── github/               KohsukeGitHubGateway (org.kohsuke:github-api)
    ├── voice/
    │   ├── audio/            JavaSoundMicrophoneRecorder, JavaSoundAudioPlayer (javax.sound.sampled)
    │   ├── whisper/          WhisperSpeechToText, MultipartFormData
    │   └── elevenlabs/       ElevenLabsTextToSpeech
    └── persistence/
        ├── json/             JsonDemandaRepository (Jackson) e dto/DemandaJsonDto
        └── memory/           InMemoryAgendaRepository e AgendaExemplo (dados de exemplo)
```

Regra de dependência: `application` e `infrastructure` dependem de `domain`; o `domain` não depende de nenhum dos dois (a única exceção pragmática é a anotação `@AiService` do General).

## Como o General e os Tenentes se conectam

O `GeneralJarvis` é uma interface anotada com `@AiService`. O LangChain4j gera a implementação, usa o modelo Claude configurado em `langchain4j.anthropic.chat-model.*`, a memória de conversa (janela das últimas 30 mensagens) e todos os beans com métodos `@Tool`. O prompt de sistema fica em `src/main/resources/prompts/general-jarvis.txt`.

| Tenente | Ferramentas |
|---|---|
| Demandas | `listarDemandas`, `buscarDemandasPorPrioridade`, `atualizarStatusDemanda` (reescreve o `data/demandas.json`) |
| Agenda | `listarCompromissosDoDia`, `listarProximosCompromissos`, `agendarCompromisso`, `cancelarCompromisso` (dados em memória) |
| GitHub | `criarRepositorioGitHub` |

## Pipeline de voz e threads

Nada que bloqueie roda na thread do JavaFX. O `MainController` envia IA, rede, microfone e áudio para um `Task` em thread de segundo plano; os callbacks de sucesso e falha voltam para a thread da interface, onde atualizam o chat e os botões. Os botões ficam desabilitados enquanto o Jarvis trabalha.

Fluxo do botão Falar: microfone (WAV 16 kHz, mono) → Whisper → General Jarvis → ElevenLabs (PCM) → caixas de som.

O formato de saída da ElevenLabs precisa ser PCM (`pcm_16000`, `pcm_22050` ou `pcm_24000`), porque o `javax.sound` não toca MP3. Os formatos disponíveis dependem do seu plano da ElevenLabs.

## Configuração

Nenhum segredo fica no código. O `application.yml` lê tudo de variáveis de ambiente:

| Variável | Uso | Obrigatória |
|---|---|---|
| `ANTHROPIC_API_KEY` | Claude (General Jarvis) | Sim |
| `OPENAI_API_KEY` | Whisper (transcrição) | Só para voz |
| `ELEVENLABS_API_KEY` | ElevenLabs (síntese de voz) | Só para voz |
| `ELEVENLABS_VOICE_ID` | Voz usada nas respostas | Só para voz |
| `GITHUB_TOKEN` | Tenente GitHub | Só para criar repositórios |
| `ANTHROPIC_MODEL` | Modelo do Claude (padrão `claude-sonnet-5-5`) | Não |
| `JARVIS_DEMANDAS_PATH` | Caminho do JSON (padrão `data/demandas.json`) | Não |

O token do GitHub precisa poder criar repositórios: token clássico com o escopo `repo`, ou token fine-grained com permissão de escrita em Administration.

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

- Prioridade: `ALTA`, `MEDIA` ou `BAIXA`
- Status: `PENDENTE`, `EM_ANDAMENTO`, `CONCLUIDA` ou `CANCELADA`
- O caminho é relativo à pasta de onde o Jarvis é iniciado. Rode da raiz do projeto para usar o arquivo de exemplo; se o arquivo não existir, a base começa vazia e é criada na primeira gravação.

## Segurança

- Nunca versione tokens ou chaves. O `.gitignore` já ignora `.env*` e `application-local.yml`.
- Use tokens com o menor escopo possível e validade curta. Revogue qualquer token que tenha sido colado em chats ou logs.
- O Jarvis só cria repositório depois de você confirmar nome e visibilidade, e o modelo é instruído a preferir repositórios privados.

## Roadmap

- Conferir e ajustar o que só aparece na execução real (modelo, voz, janela).
- Persistir a agenda e a memória da conversa.
- CI com GitHub Actions (hoje o projeto roda só localmente).
