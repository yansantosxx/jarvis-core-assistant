package com.jarvis.application.service;

import com.jarvis.domain.RegraDeNegocioException;
import com.jarvis.domain.backup.ControleDeBackup;
import com.jarvis.domain.voice.CatalogoDeVozes;
import com.jarvis.domain.ambiente.EscutaAmbienteService;
import com.jarvis.domain.texto.Textos;
import com.jarvis.domain.voice.FalhaDeVozException;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;

/**
 * Comandos de controle do próprio Jarvis que valem por voz ou texto e NÃO passam pelo modelo de
 * linguagem: resposta instantânea e sem risco de o modelo escolher a ferramenta errada. Por
 * enquanto, ligar, desligar e consultar a escuta ambiente.
 *
 * <p>Só reage a frases curtas (até 8 palavras) que citam a escuta ou o ambiente e têm um verbo de
 * comando, para não confundir com conversa comum.
 */
public class ComandosRapidos {

    private static final int MAXIMO_DE_PALAVRAS = 8;
    private static final Set<String> LIGAR = Set.of("ligar", "liga", "ligue", "ative", "ativar", "ativa",
            "inicie", "iniciar", "comece", "comecar", "habilite", "habilitar", "abra");
    private static final Set<String> DESLIGAR = Set.of("desligar", "desliga", "desligue", "desative", "desativar",
            "desativa", "pare", "parar", "encerre", "encerrar", "interrompa", "interromper", "cancele", "cancelar");
    private static final Set<String> CONSULTAR = Set.of("status", "estado", "esta", "ligada", "desligada", "ativa", "ativada");
    private static final Set<String> ASSUNTO = Set.of("escuta");

    private static final Set<String> TROCAR_VOZ = Set.of("troque", "trocar", "troca", "mude", "mudar", "muda", "use", "usar",
            "coloque", "colocar", "escolha", "escolher");
    private static final Set<String> FAZER_BACKUP = Set.of("faca", "fazer", "crie", "criar", "gere", "gerar", "execute",
            "executar", "rode", "rodar", "exporte", "exportar", "salve", "salvar", "agora");
    private static final Set<String> SITUACAO_DO_BACKUP = Set.of("quando", "ultimo", "ultima", "status", "situacao", "existe", "tem");

    private final EscutaAmbienteService escuta;
    private static final Set<String> PEDIR_LISTA = Set.of("quais", "mostre", "mostra", "ver", "liste", "lista", "ultimos", "ultimas",
            "recentes", "foram", "houve");

    private final ControleDeBackup backup;
    private final java.util.function.Supplier<String> impedimentos;
    private final CatalogoDeVozes vozes;

    public ComandosRapidos(EscutaAmbienteService escuta) {
        this(escuta, null, null);
    }

    /** @param backup pode ser {@code null}: sem ele, o comando de backup segue para o modelo */
    public ComandosRapidos(EscutaAmbienteService escuta, ControleDeBackup backup) {
        this(escuta, backup, null);
    }

    /** @param impedimentos devolve o texto dos últimos impedimentos; {@code null} = o comando segue para o modelo */
    public ComandosRapidos(EscutaAmbienteService escuta, ControleDeBackup backup, java.util.function.Supplier<String> impedimentos) {
        this(escuta, backup, impedimentos, null);
    }

    /** @param vozes catálogo de vozes; {@code null} = os comandos de voz seguem para o modelo */
    public ComandosRapidos(EscutaAmbienteService escuta, ControleDeBackup backup, java.util.function.Supplier<String> impedimentos,
                           CatalogoDeVozes vozes) {
        this.vozes = vozes;
        this.escuta = escuta;
        this.backup = backup;
        this.impedimentos = impedimentos;
    }

    /** "troque a voz para o cadu", "quais vozes você tem?": a voz com que o Jarvis FALA (não confundir com "voz a" da escuta). */
    private Optional<String> interpretarVoz(String[] palavras) {
        if (vozes == null || palavras.length > MAXIMO_DE_PALAVRAS) {
            return Optional.empty();
        }
        Set<String> conjunto = new java.util.HashSet<>(Arrays.asList(palavras));
        boolean falaDeVoz = conjunto.contains("voz") || conjunto.contains("vozes");
        if (!falaDeVoz) {
            return Optional.empty();
        }
        try {
            if (conjunto.stream().anyMatch(TROCAR_VOZ::contains)) {
                for (CatalogoDeVozes.VozLocal v : vozes.listar()) {
                    String nome = Textos.normalizar(v.nome()).split(" ")[0];
                    if (conjunto.contains(nome) || conjunto.contains(Textos.normalizar(v.id()))) {
                        return Optional.of("Pronto, agora eu falo com a voz " + vozes.escolher(v.id()).nome() + ".");
                    }
                }
                return Optional.of("Qual voz? Tenho: " + nomesDasVozes() + ".");
            }
            if (conjunto.contains("quais") || conjunto.contains("liste") || conjunto.contains("lista") || conjunto.contains("disponiveis")) {
                return Optional.of("Vozes que posso usar: " + nomesDasVozes() + ". Estou com a "
                        + vozes.atual().map(CatalogoDeVozes.VozLocal::nome).orElse("voz padrão") + ".");
            }
        } catch (RegraDeNegocioException e) {
            return Optional.of("Não consegui: " + e.getMessage());
        }
        return Optional.empty();
    }

    private String nomesDasVozes() {
        java.util.List<CatalogoDeVozes.VozLocal> lista = vozes.listar();
        return lista.isEmpty() ? "nenhuma instalada (rode scripts\\instalar-local.ps1 -TodasAsVozes)"
                : lista.stream().map(CatalogoDeVozes.VozLocal::nome).collect(java.util.stream.Collectors.joining(", "));
    }

    private Optional<String> interpretarImpedimentos(String[] palavras) {
        if (impedimentos == null || palavras.length > MAXIMO_DE_PALAVRAS) {
            return Optional.empty();
        }
        Set<String> conjunto = new java.util.HashSet<>(Arrays.asList(palavras));
        boolean impedimento = conjunto.contains("impedimento") || conjunto.contains("impedimentos");
        boolean erros = conjunto.contains("erros") || conjunto.contains("falhas");
        boolean pedeLista = conjunto.stream().anyMatch(PEDIR_LISTA::contains);
        boolean recentes = conjunto.contains("ultimos") || conjunto.contains("ultimas") || conjunto.contains("recentes");
        boolean naoConseguiu = conjunto.contains("nao") && conjunto.contains("conseguiu");
        if ((impedimento && pedeLista) || (erros && recentes) || naoConseguiu) {
            return Optional.of(impedimentos.get());
        }
        return Optional.empty();
    }

    private Optional<String> interpretarBackup(String[] palavras) {
        if (backup == null || palavras.length > MAXIMO_DE_PALAVRAS || !Arrays.asList(palavras).contains("backup")) {
            return Optional.empty();
        }
        Set<String> conjunto = new java.util.HashSet<>(Arrays.asList(palavras));
        if (conjunto.stream().anyMatch(SITUACAO_DO_BACKUP::contains)) {
            return Optional.of(backup.situacao());
        }
        if (conjunto.stream().anyMatch(FAZER_BACKUP::contains)) {
            return Optional.of(backup.fazerAgora());
        }
        return Optional.empty();
    }

    /** @return a resposta, se a mensagem era um comando; vazio se deve seguir para o modelo */
    public Optional<String> interpretar(String mensagem) {
        String[] palavras = Textos.normalizar(mensagem).split(" ");
        Optional<String> deBackup = interpretarBackup(palavras);
        if (deBackup.isPresent()) {
            return deBackup;
        }
        Optional<String> deVoz = interpretarVoz(palavras);
        if (deVoz.isPresent()) {
            return deVoz;
        }
        Optional<String> deImpedimentos = interpretarImpedimentos(palavras);
        if (deImpedimentos.isPresent()) {
            return deImpedimentos;
        }
        if (palavras.length == 0 || palavras.length > MAXIMO_DE_PALAVRAS || Arrays.stream(palavras).noneMatch(ASSUNTO::contains)) {
            return Optional.empty();
        }
        Set<String> conjunto = new java.util.HashSet<>(Arrays.asList(palavras));
        boolean desligar = conjunto.stream().anyMatch(DESLIGAR::contains);
        boolean ligar = conjunto.stream().anyMatch(LIGAR::contains);
        boolean consultar = conjunto.stream().anyMatch(CONSULTAR::contains);
        try {
            if (desligar) {
                return Optional.of(escuta.desligar());
            }
            if (ligar) {
                return Optional.of(escuta.ligar());
            }
            if (consultar) {
                return Optional.of(escuta.status());
            }
        } catch (RegraDeNegocioException | FalhaDeVozException e) {
            return Optional.of("Não consegui: " + e.getMessage());
        }
        return Optional.empty();
    }
}
