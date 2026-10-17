<#
.SYNOPSIS
  Instala as pecas GRATUITAS E LOCAIS do Jarvis na pasta tools\ do projeto:
  Piper (voz), whisper.cpp (ouvido) e o modelo do Ollama (cerebro).

.DESCRIPTION
  AVISO: este script foi escrito sem poder ser executado no ambiente de desenvolvimento
  (que nao tem Windows nem PowerShell). Ele usa so comandos basicos e links conferidos,
  mas e a primeira vez que roda de verdade na sua maquina. Se algo falhar, a mensagem diz
  qual passo e o README tem os mesmos passos feitos a mao.

  Nao instala JDK, Maven nem Ollama sozinho (so avisa o que falta). Use -InstalarFerramentas
  para o script tentar instalar JDK 21, Maven e Ollama com o winget (depois FECHE e reabra o PowerShell, para o PATH atualizar).

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File scripts\instalar-local.ps1
  powershell -ExecutionPolicy Bypass -File scripts\instalar-local.ps1 -InstalarFerramentas
#>
param(
    [switch]$InstalarFerramentas,
    [switch]$OuvidoNaCpu,    # usa o whisper.cpp so de processador (menor, mais lento); sem isso usa a placa de video NVIDIA (CUDA)
    [switch]$SoACadu,        # baixa so a voz padrao (cadu); sem isso baixa tambem faber, jeff e edresson para escolher no menu (cerca de 60 MB cada)
    [string]$ModeloOllama = 'qwen3:14b',
    [string]$ModeloWhisper = 'ggml-large-v3-turbo-q5_0.bin',   # 574 MB; entende muito melhor o portugues que o small
    [string]$ModeloEmbedding = 'nomic-embed-text'
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'   # sem barra de progresso o download e muito mais rapido

$raiz = Split-Path -Parent $PSScriptRoot
$tools = Join-Path $raiz 'tools'

# Links conferidos em 2026-10: assets de rhasspy/piper 2023.11.14-2, ggml-org/whisper.cpp b4938 e Hugging Face.
$piperZip = 'https://github.com/rhasspy/piper/releases/download/2023.11.14-2/piper_windows_amd64.zip'
$vozBase = 'https://huggingface.co/rhasspy/piper-voices/resolve/main/pt/pt_BR/cadu/medium'
$whisperZip = 'https://github.com/ggml-org/whisper.cpp/releases/download/b4938/whisper-bin-x64.zip'
$whisperZipCuda = 'https://github.com/ggml-org/whisper.cpp/releases/download/b4938/whisper-cublas-12.4.0-bin-x64.zip'   # cerca de 670 MB, ja traz as bibliotecas CUDA
$whisperModeloUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/$ModeloWhisper"

function Passo($texto) { Write-Host "`n==> $texto" -ForegroundColor Cyan }

function Baixar($url, $destino) {
    Write-Host "    baixando $url"
    Invoke-WebRequest -Uri $url -OutFile $destino -UseBasicParsing
}

function Tem($comando) { return [bool](Get-Command $comando -ErrorAction SilentlyContinue) }

# --- 1. Ferramentas base ------------------------------------------------------------------
Passo 'Conferindo JDK, Maven e Ollama'
$faltando = @()
if (-not (Tem 'java')) { $faltando += 'java' }
if (-not (Tem 'mvn') -and -not (Test-Path (Join-Path $tools 'maven\bin\mvn.cmd'))) { $faltando += 'mvn' }
if (-not (Tem 'ollama')) { $faltando += 'ollama' }

# O Maven nao esta no winget: baixa direto para tools\maven (o iniciar.ps1 usa essa copia, sem mexer no PATH).
if ($faltando -contains 'mvn') {
    New-Item -ItemType Directory -Force -Path $tools | Out-Null
    $zipMaven = Join-Path $tools 'maven.zip'
    Baixar 'https://archive.apache.org/dist/maven/maven-3/3.9.9/binaries/apache-maven-3.9.9-bin.zip' $zipMaven
    Expand-Archive -Path $zipMaven -DestinationPath $tools -Force
    Remove-Item $zipMaven
    $extraida = Join-Path $tools 'apache-maven-3.9.9'
    $destinoMaven = Join-Path $tools 'maven'
    if (Test-Path $destinoMaven) { Remove-Item -Recurse -Force $destinoMaven }
    Rename-Item -Path $extraida -NewName 'maven'
    if (-not (Test-Path (Join-Path $destinoMaven 'bin\mvn.cmd'))) { throw 'mvn.cmd nao apareceu em tools\maven\bin depois de extrair.' }
    Write-Host '    Maven instalado em tools\maven' -ForegroundColor Green
    $faltando = @($faltando | Where-Object { $_ -ne 'mvn' })
}

if ($faltando.Count -gt 0 -and $InstalarFerramentas -and (Tem 'winget')) {
    if ($faltando -contains 'java') { winget install --id EclipseAdoptium.Temurin.21.JDK -e --accept-source-agreements --accept-package-agreements }
    if ($faltando -contains 'ollama') { winget install --id Ollama.Ollama -e --accept-source-agreements --accept-package-agreements }
    Write-Host '    Feche e abra o terminal para o PATH atualizar, depois rode este script de novo.' -ForegroundColor Yellow
    exit 0
}
if ($faltando.Count -gt 0) {
    Write-Host "    Faltando: $($faltando -join ', ')" -ForegroundColor Yellow
    Write-Host '    Instale com:' -ForegroundColor Yellow
    Write-Host '      winget install EclipseAdoptium.Temurin.21.JDK'
    Write-Host '      winget install Ollama.Ollama'
    Write-Host '    Ou rode este script com -InstalarFerramentas (JDK, Maven e Ollama; depois feche e reabra o PowerShell).'
}

New-Item -ItemType Directory -Force -Path $tools | Out-Null

# --- 2. Piper (voz) -----------------------------------------------------------------------
Passo 'Piper (voz local)'
$piperExe = Join-Path $tools 'piper\piper.exe'
if (Test-Path $piperExe) {
    Write-Host '    ja instalado'
} else {
    $zip = Join-Path $tools 'piper.zip'
    Baixar $piperZip $zip
    Expand-Archive -Path $zip -DestinationPath $tools -Force
    Remove-Item $zip
    if (-not (Test-Path $piperExe)) { throw "piper.exe nao apareceu em $piperExe depois de extrair." }
}
$vozes = Join-Path $tools 'piper\voices'
New-Item -ItemType Directory -Force -Path $vozes | Out-Null
foreach ($arquivo in @('pt_BR-cadu-medium.onnx', 'pt_BR-cadu-medium.onnx.json')) {
    $destino = Join-Path $vozes $arquivo
    if (-not (Test-Path $destino)) { Baixar "$vozBase/$arquivo" $destino }
}
if (-not $SoACadu) {
    # nome da voz -> qualidade (conferidos em rhasspy/piper-voices, pasta pt/pt_BR)
    $extras = @{ 'faber' = 'medium'; 'jeff' = 'medium'; 'edresson' = 'low' }
    foreach ($nome in $extras.Keys) {
        $qualidade = $extras[$nome]
        foreach ($sufixo in @('.onnx', '.onnx.json')) {
            $arquivo = "pt_BR-$nome-$qualidade$sufixo"
            $destino = Join-Path $vozes $arquivo
            if (-not (Test-Path $destino)) {
                Baixar "https://huggingface.co/rhasspy/piper-voices/resolve/main/pt/pt_BR/$nome/$qualidade/$arquivo" $destino
            }
        }
    }
}

# --- 3. whisper.cpp (ouvido) --------------------------------------------------------------
Passo 'whisper.cpp (ouvido local)'
$whisperPasta = Join-Path $tools 'whisper'
$tipoDesejado = if ($OuvidoNaCpu) { 'cpu' } else { 'cuda' }
$marca = Join-Path $whisperPasta 'tipo.txt'
$tipoAtual = if (Test-Path $marca) { (Get-Content $marca -Raw).Trim() } else { 'cpu' }   # instalacao antiga, sem marca, era so de processador
$servidor = Get-ChildItem -Path $whisperPasta -Recurse -Filter 'whisper-server.exe' -ErrorAction SilentlyContinue | Select-Object -First 1
if ($servidor -and $tipoAtual -eq $tipoDesejado) {
    Write-Host "    ja instalado ($tipoAtual)"
} else {
    New-Item -ItemType Directory -Force -Path $whisperPasta | Out-Null
    if ($servidor) {
        # troca o programa e guarda os modelos ja baixados
        # o whisper-server aberto (pelo iniciar.ps1) trava as .dll: fecha antes de trocar
        $abertos = Get-Process -Name 'whisper-server' -ErrorAction SilentlyContinue
        if ($abertos) {
            Write-Host '    fechando o whisper-server que esta aberto (o Jarvis precisa ser aberto de novo depois)' -ForegroundColor Yellow
            $abertos | Stop-Process -Force -ErrorAction SilentlyContinue
            Start-Sleep -Seconds 2
        }
        Get-ChildItem -Path $whisperPasta | Where-Object { $_.Name -ne 'models' } | Remove-Item -Recurse -Force
    }
    $zip = Join-Path $tools 'whisper.zip'
    $tipoInstalado = $tipoDesejado
    if ($tipoDesejado -eq 'cuda') {
        try { Baixar $whisperZipCuda $zip }
        catch {
            Write-Host '    nao consegui baixar a versao para placa de video; usando a de processador.' -ForegroundColor Yellow
            $tipoInstalado = 'cpu'
            Baixar $whisperZip $zip
        }
    } else {
        Baixar $whisperZip $zip
    }
    Expand-Archive -Path $zip -DestinationPath $whisperPasta -Force
    Remove-Item $zip
    Set-Content -Path $marca -Value $tipoInstalado
    $servidor = Get-ChildItem -Path $whisperPasta -Recurse -Filter 'whisper-server.exe' | Select-Object -First 1
    if (-not $servidor) {
        throw 'whisper-server.exe nao esta no zip baixado. Veja o README (secao "whisper.cpp") para baixar outra versao ou compilar.'
    }
}
$modelosPasta = Join-Path $whisperPasta 'models'
New-Item -ItemType Directory -Force -Path $modelosPasta | Out-Null
$modeloWhisper = Join-Path $modelosPasta $ModeloWhisper
if (-not (Test-Path $modeloWhisper)) { Baixar $whisperModeloUrl $modeloWhisper }

# --- 4. Modelo do Ollama (cerebro) --------------------------------------------------------
Passo "Modelos do Ollama ($ModeloOllama e $ModeloEmbedding)"
if (Tem 'ollama') {
    foreach ($modelo in @($ModeloOllama, $ModeloEmbedding)) {
        & ollama pull $modelo
        if ($LASTEXITCODE -ne 0) {
            Write-Host '    O pull falhou. Abra o aplicativo Ollama (icone na bandeja) e rode: ollama pull' $modelo -ForegroundColor Yellow
        }
    }
} else {
    Write-Host "    Ollama nao encontrado: instale e rode depois: ollama pull $ModeloOllama ; ollama pull $ModeloEmbedding" -ForegroundColor Yellow
}

Passo 'Pronto'
Write-Host '    Para abrir o Jarvis: powershell -ExecutionPolicy Bypass -File scripts\iniciar.ps1'
