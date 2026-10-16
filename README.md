# Jarvis Core Assistant

Assistente desktop em Java no estilo "Jarvis", com arquitetura hierárquica de agentes: um **General Jarvis** (orquestrador, Claude via LangChain4j) que delega para **Tenentes** especialistas (GitHub, Agenda e Demandas). Interface em JavaFX e pipeline de voz com Whisper (entrada) e ElevenLabs (saída).

## Status do projeto

| Etapa | Conteúdo | Situação |
|---|---|---|
| 1 | Script do repositório e árvore DDD | Concluída |
| 2 | `pom.xml`, `application.yml`, `demandas.json` e DTOs | Concluída |
| 3 | General (`@AiService`), Tenentes (`@Tool`) e serviços de voz | Pendente |
| 4 | Interface JavaFX e controller | Pendente |

Hoje o projeto contém a estrutura, a configuração e o modelo de demandas. A aplicação ainda **não executa**: falta a classe de inicialização `JarvisLauncher`, entregue na Etapa 4.

## Stack

- Java 21
- Spring Boot 3.5.13 (sem servidor web)
- LangChain4j 1.17.2 (starters Spring `1.17.2-beta27`) com Anthropic
- Modelo: `claude-sonnet-5-5` (configurável)
- JavaFX 21.0.8
- `org.kohsuke:github-api`
- Jackson e Lombok

## Arquitetura (DDD)

```
src/main/java/com/jarvis/
├── application/            Interface com o usuário
│   ├── ui/                 JavaFX: inicialização e controllers
│   └── dto/                DTOs de entrada
├── domain/                 Regras de negócio, sem dependência de frameworks
│   ├── general/            Interface do General Jarvis
│   ├── demanda/            Demanda, Prioridade, StatusDemanda
│   ├── agenda/             Compromissos
│   ├── voice/              Portas de transcrição e síntese de voz
│   └── github/             Porta do Tenente GitHub
└── infrastructure/         Conectores e configuração
    ├── config/             LangChain4j e Spring
    ├── tool/               Classes @Tool dos Tenentes
    ├── github/             Cliente da API do GitHub
    ├── voice/
    │   ├── audio/          Captura de microfone (javax.sound.sampled)
    │   ├── whisper/        Speech-to-text (OpenAI Whisper)
    │   └── elevenlabs/     Text-to-speech (ElevenLabs)
    └── persistence/
        ├── json/dto/       DTOs do demandas.json
        └── memory/         Persistência em memória (agenda)
```

Regra de dependência: `application` e `infrastructure` dependem de `domain`; o `domain` não depende de nenhum dos dois.

## Os Tenentes

1. **GitHub**: cria repositórios no perfil do usuário via Personal Access Token.
2. **Agenda**: consulta e gerencia compromissos do dia (dados em memória).
3. **Demandas**: lê o `data/demandas.json`, busca por prioridade e atualiza o status.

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

## Configuração

Nenhum segredo fica no código. O `application.yml` lê tudo de variáveis de ambiente:

| Variável | Uso |
|---|---|
| `ANTHROPIC_API_KEY` | Claude (General Jarvis) |
| `OPENAI_API_KEY` | Whisper (transcrição) |
| `ELEVENLABS_API_KEY` | ElevenLabs (síntese de voz) |
| `ELEVENLABS_VOICE_ID` | Voz usada nas respostas |
| `GITHUB_TOKEN` | Tenente GitHub |
| `ANTHROPIC_MODEL` | Opcional. Padrão: `claude-sonnet-5-5` |
| `JARVIS_DEMANDAS_PATH` | Opcional. Padrão: `data/demandas.json` |

Exemplo (Linux/macOS):

```bash
export ANTHROPIC_API_KEY="..."
export OPENAI_API_KEY="..."
export ELEVENLABS_API_KEY="..."
export ELEVENLABS_VOICE_ID="..."
export GITHUB_TOKEN="..."
```

## Como executar

Depois da Etapa 4:

```bash
mvn clean package
mvn javafx:run
```

## Segurança

- Nunca versione tokens ou chaves. O `.gitignore` já ignora `.env*` e `application-local.yml`.
- Use tokens do GitHub com o menor escopo possível e prazo de validade curto.
- Revogue qualquer token que tenha sido colado em chats ou logs.

## Roadmap

- Etapa 3: General, Tenentes e serviços de voz
- Etapa 4: interface JavaFX
- Futuro: workflows de CI com GitHub Actions
