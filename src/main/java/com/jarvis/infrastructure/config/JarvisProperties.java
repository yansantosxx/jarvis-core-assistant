package com.jarvis.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * Configurações do Jarvis (prefixo {@code jarvis} no application.yml).
 *
 * <p>Cada peça (cérebro, ouvido, voz) tem uma lâmpada acesa por padrão ({@code ativo}) e as
 * configurações de cada lâmpada possível. O padrão é 100% gratuito e local; as opções de
 * nuvem só pedem chave quando você decide acendê-las.
 */
@ConfigurationProperties(prefix = "jarvis")
public record JarvisProperties(
        @DefaultValue Memory memory,
        @DefaultValue Demandas demandas,
        @DefaultValue Seguranca seguranca,
        @DefaultValue Usuario usuario,
        @DefaultValue Pessoas pessoas,
        @DefaultValue Ambiente ambiente,
        @DefaultValue Diario diario,
        @DefaultValue Impedimentos impedimentos,
        @DefaultValue Conhecimento conhecimento,
        @DefaultValue GitHub github,
        @DefaultValue Cerebro cerebro,
        @DefaultValue Ouvido ouvido,
        @DefaultValue Voz voz,
        @DefaultValue Audio audio,
        @DefaultValue Backup backup,
        @DefaultValue Lembretes lembretes,
        @DefaultValue Habitos habitos,
        @DefaultValue Arquivos arquivos,
        @DefaultValue Sandbox sandbox,
        @DefaultValue Financas financas,
        @DefaultValue Documentos documentos,
        @DefaultValue Aprendizado aprendizado,
        @DefaultValue Avaliacao avaliacao,
        @DefaultValue Resumo resumo,
        @DefaultValue Web web,
        @DefaultValue FontesPublicas fontesPublicas,
        @DefaultValue Mcp mcp,
        @DefaultValue Privacidade privacidade) {

    /**
     * Modo privado: com {@code somenteLocal=true} (opt-in) nenhum modelo externo (Claude, Groq, OpenAI, ElevenLabs) pode ser aceso
     * nem usado, e o Ollama e o whisper.cpp só abrem se estiverem no próprio computador. As opções continuam no código, bloqueadas.
     */
    public record Privacidade(@DefaultValue("false") boolean somenteLocal) {
    }

    /** Lembretes com hora marcada. */
    public record Lembretes(@DefaultValue("data/privado/lembretes.json") String arquivo) {
    }

    /** Padrões de uso (contagem simples de assunto por hora e dia da semana). */
    public record Habitos(@DefaultValue("data/privado/habitos.json") String arquivo) {
    }

    /** Pasta onde o Jarvis pode ler, buscar e organizar arquivos. Nada fora dela é tocado. */
    public record Arquivos(@DefaultValue("arquivos") String pasta) {
    }

    /**
     * Caixa isolada onde o Jarvis roda código de verdade (Docker): sem rede, sem acesso ao resto do computador, só a pasta
     * {@code pasta}, com limite de memória, processos e tempo.
     */
    public record Sandbox(@DefaultValue("true") boolean ativa,
                          @DefaultValue("data/sandbox") String pasta,
                          @DefaultValue("python:3.12-slim") String imagem,
                          @DefaultValue("30") int segundos,
                          @DefaultValue("256m") String memoria,
                          @DefaultValue("false") boolean rede) {
    }

    /** Onde o Jarvis anota quando aprende algo (só o tipo e o momento, nunca o conteúdo). */
    public record Aprendizado(@DefaultValue("data/privado/aprendizado.log") String arquivo) {
    }

    /** Histórico das notas do teste de inteligência (só neste computador). */
    public record Avaliacao(@DefaultValue("data/privado/avaliacoes.jsonl") String arquivo,
                            /* roda o teste sozinho, com o Jarvis parado, e avisa se a nota caiu */
                            @DefaultValue("true") boolean semanal,
                            @DefaultValue("7") int diasEntreRodadas) {
    }

    /** O resumo do dia falado de manhã: agenda, lembretes, gastos da semana e uma notícia do assunto que você mais pesquisa. */
    public record Resumo(@DefaultValue("true") boolean ativo,
                         @DefaultValue("07:30") String horario,
                         /* assunto fixo da notícia; vazio = o que você mais pesquisou nos últimos 30 dias */
                         @DefaultValue("") String temaDaNoticia,
                         @DefaultValue("data/privado/resumo.json") String arquivo) {
    }

    /** Orçamentos e propostas em PDF: onde salvar (Downloads) e os dados de quem emite, que vão no cabeçalho. */
    public record Documentos(@DefaultValue("") String pasta, @DefaultValue Emissor emissor) {
        public record Emissor(@DefaultValue("") String nome, @DefaultValue("") String documento,
                              @DefaultValue("") String contato, @DefaultValue("") String endereco) {
        }
    }

    /** Gastos, receitas e limites por categoria. */
    public record Financas(@DefaultValue("data/privado/financas.json") String arquivo) {
    }

    /** Pesquisa na web. Sem chave usa DuckDuckGo e Wikipédia; com as chaves do Google (opcionais), ele vem primeiro. */
    public record Web(@DefaultValue("true") boolean ativa,
                      @DefaultValue("") String googleApiKey,
                      @DefaultValue("") String googleCseId) {
    }

    /** Pontes MCP: servidores externos cujas ferramentas o Jarvis pode usar. Vazio por padrão. */
    public record Mcp(@DefaultValue List<Servidor> servidores) {

        public List<Servidor> servidoresOuVazio() {
            return servidores == null ? List.of() : servidores;
        }

        public record Servidor(
                String nome,
                List<String> comando,
                String url,
                List<String> palavras,
                @DefaultValue("true") boolean ativo) {
        }
    }

    /** Backup agendado da pasta de dados. */
    public record Backup(
            @DefaultValue("true") boolean ativo,
            @DefaultValue("data") String origem,
            @DefaultValue("backups") String destino,
            @DefaultValue("0 0 21 * * *") String cron,
            @DefaultValue("14") int manter,
            @DefaultValue("true") boolean aoFechar,
            @DefaultValue("24") int idadeMaximaHoras) {
    }

    /**
     * Fontes públicas de notícias (feeds RSS/Atom, sem chave) lidas de tempos em tempos e indexadas
     * na base de conhecimento. {@code feeds} no formato "nome|endereço"; vazio usa a lista padrão.
     */
    public record FontesPublicas(
            @DefaultValue("true") boolean ativo,
            @DefaultValue("360") int intervaloMinutos,
            @DefaultValue List<String> feeds) {
    }

    /** Caderno do que o Jarvis não conseguiu fazer. */
    public record Impedimentos(@DefaultValue("data/privado/impedimentos.json") String arquivo) {
    }

    /** Diário persistente de palavras-chave das conversas. */
    public record Diario(@DefaultValue("data/privado/diario.json") String arquivo) {
    }

    public record Memory(@DefaultValue("30") int maxMessages) {
    }

    public record Demandas(@DefaultValue("data/demandas.json") String path) {
    }

    /** Proteção automática da pasta com dados pessoais. */
    public record Seguranca(
            @DefaultValue("true") boolean ativo,
            @DefaultValue("data/privado") String raiz) {
    }

    /** Memória de longo prazo sobre o usuário. */
    public record Usuario(
            @DefaultValue("Você") String nome,
            @DefaultValue("data/privado/memoria.json") String arquivo,
            @DefaultValue("1500") int limiteDoPrompt) {
    }

    /** As pessoas ao redor do usuário: personas, arquétipos e perguntas. */
    public record Pessoas(
            @DefaultValue("data/privado/pessoas.json") String arquivo,
            @DefaultValue("false") boolean bloquearDadosSensiveis,
            @DefaultValue("false") boolean enviarParaNuvem,
            @DefaultValue("1800") int limiteDoPrompt,
            @DefaultValue("2") int perguntasPorVez,
            @DefaultValue("12") int horasEntrePerguntasIguais) {
    }

    /** Escuta ambiente (microfone aberto). Disponível, mas só liga por botão, comando de voz ou {@code iniciar-ligada}. */
    public record Ambiente(
            @DefaultValue("true") boolean permitida,
            @DefaultValue("false") boolean iniciarLigada,
            @DefaultValue("data/privado/ciclos.json") String ciclos,
            @DefaultValue("data/privado/voz-usuario.json") String vozDoUsuario,
            @DefaultValue("1") int silencioSegundos,
            @DefaultValue("data/privado/vozes-conhecidas.json") String vozesConhecidas) {
    }

    /** Documentos do usuário (RAG). */
    public record Conhecimento(
            @DefaultValue("data/privado/conhecimento") String pasta,
            @DefaultValue("data/privado/conhecimento.json") String indice,
            @DefaultValue Embedding embedding,
            @DefaultValue("800") int trechoCaracteres,
            @DefaultValue("120") int sobreposicao,
            @DefaultValue("3") int trechosNoPrompt,
            @DefaultValue("2500") int limiteDoContexto) {

        public record Embedding(
                @DefaultValue("true") boolean ativo,
                @DefaultValue("nomic-embed-text") String modelo) {
        }
    }

    public record GitHub(@DefaultValue("") String token) {
    }

    // --- Cérebro (LLM) ------------------------------------------------------------------

    public record Cerebro(
            @DefaultValue("ollama") String ativo,
            @DefaultValue Ollama ollama,
            @DefaultValue Claude claude,
            @DefaultValue Groq groq) {

        public record Ollama(
                @DefaultValue("http://localhost:11434") String baseUrl,
                @DefaultValue("qwen3:8b") String modelo,
                @DefaultValue("0.2") double temperatura,
                @DefaultValue("16384") int contexto,
                @DefaultValue("180") int timeoutSegundos,
                /* "pensa com calma": o modelo maior, com raciocínio ligado, só naquela mensagem */
                @DefaultValue("qwen3:14b") String modeloProfundo,
                /* modelo de visão para prints e fotos de documentos */
                @DefaultValue("qwen2.5vl:7b") String modeloVisao,
                /* tempo máximo do modelo profundo e do de visão (rodam parte na CPU numa placa de 8 GB) */
                @DefaultValue("300") int timeoutLongoSegundos) {
        }

        public record Claude(
                @DefaultValue("") String apiKey,
                @DefaultValue("claude-sonnet-5-5") String modelo,
                @DefaultValue("0.3") double temperatura,
                @DefaultValue("2048") int maxTokens) {
        }

        public record Groq(
                @DefaultValue("") String apiKey,
                @DefaultValue("https://api.groq.com/openai/v1") String baseUrl,
                @DefaultValue("llama-3.3-70b-versatile") String modelo,
                @DefaultValue("0.3") double temperatura) {
        }
    }

    // --- Ouvido (STT) -------------------------------------------------------------------

    public record Ouvido(
            @DefaultValue("whisper-local") String ativo,
            @DefaultValue("pt") String idioma,
            @DefaultValue("Conversa em português do Brasil com o assistente Jarvis.") String dica,
            @DefaultValue List<String> vocabulario,
            @DefaultValue List<String> correcoes,
            @DefaultValue WhisperLocal whisperLocal,
            @DefaultValue Groq groq,
            @DefaultValue OpenAi openai) {

        public record WhisperLocal(@DefaultValue("http://127.0.0.1:8081/v1") String baseUrl) {
        }

        public record Groq(
                @DefaultValue("") String apiKey,
                @DefaultValue("https://api.groq.com/openai/v1") String baseUrl,
                @DefaultValue("whisper-large-v3-turbo") String modelo) {
        }

        public record OpenAi(
                @DefaultValue("") String apiKey,
                @DefaultValue("https://api.openai.com/v1") String baseUrl,
                @DefaultValue("whisper-1") String modelo) {
        }
    }

    // --- Voz (TTS) ----------------------------------------------------------------------

    public record Voz(
            @DefaultValue("piper") String ativo,
            @DefaultValue Piper piper,
            @DefaultValue ElevenLabs elevenlabs,
            @DefaultValue("data/privado/voz.json") String preferencia,
            @DefaultValue Robotica robotica) {

        /** Voz de máquina, estilo exterminador: aplicada sobre qualquer voz. {@code intensidade} de 0 a 1. */
        public record Robotica(@DefaultValue("true") boolean ativa, @DefaultValue("0.75") double intensidade) {
        }

        public record Piper(
                @DefaultValue("tools/piper/piper.exe") String executavel,
                @DefaultValue("tools/piper/voices/pt_BR-faber-medium.onnx") String modelo,
                @DefaultValue("0.86") double tom) {
        }

        public record ElevenLabs(
                @DefaultValue("") String apiKey,
                @DefaultValue("https://api.elevenlabs.io/v1") String baseUrl,
                @DefaultValue("") String voiceId,
                @DefaultValue("eleven_multilingual_v2") String modelId,
                @DefaultValue("pcm_24000") String outputFormat) {
        }
    }

    public record Audio(
            @DefaultValue("16000") int sampleRate,
            @DefaultValue("60") int maxRecordingSeconds,
            Atenuacao atenuacao) {

        public Audio {
            atenuacao = atenuacao == null ? new Atenuacao(true, 0.2, 120, "scripts/volume-apps.ps1") : atenuacao;
        }

        /** Abaixar o volume dos outros programas enquanto o Jarvis ouve e responde (só Windows). */
        public record Atenuacao(
                @DefaultValue("true") boolean ativo,
                @DefaultValue("0.2") double nivel,
                @DefaultValue("120") long limiteSegundos,
                @DefaultValue("scripts/volume-apps.ps1") String script) {
        }
    }
}
