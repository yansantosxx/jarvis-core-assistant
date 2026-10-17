<#
.SYNOPSIS
  Abre o Jarvis: sobe o servidor do whisper.cpp (ouvido local), se ainda nao estiver no ar,
  e roda o aplicativo com o Maven. Escrito sem poder ser executado no ambiente de
  desenvolvimento (sem Windows/PowerShell): confira a primeira execucao.
#>
$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot
Set-Location $raiz

$porta = 8081
# usa o melhor modelo instalado: large-v3-turbo (muito mais preciso em portugues) ou, se faltar, o small
$modelo = @('ggml-large-v3-turbo-q5_0.bin', 'ggml-large-v3-turbo.bin', 'ggml-medium.bin', 'ggml-small.bin') |
    ForEach-Object { Join-Path $raiz "tools\whisper\models\$_" } | Where-Object { Test-Path $_ } | Select-Object -First 1
$servidor = Get-ChildItem -Path (Join-Path $raiz 'tools\whisper') -Recurse -Filter 'whisper-server.exe' -ErrorAction SilentlyContinue | Select-Object -First 1

$noAr = Test-NetConnection -ComputerName 127.0.0.1 -Port $porta -InformationLevel Quiet -WarningAction SilentlyContinue
if ($noAr) {
    Write-Host "Ouvido local ja esta no ar na porta $porta."
} elseif ($servidor -and $modelo) {
    Write-Host 'Iniciando o ouvido local (whisper.cpp)...'
    $argumentos = @('-m', $modelo, '--host', '127.0.0.1', '--port', "$porta", '--inference-path', '/v1/audio/transcriptions', '-l', 'pt')
    Start-Process -FilePath $servidor.FullName -ArgumentList $argumentos -WindowStyle Minimized | Out-Null
    $subiu = $false
    for ($i = 0; $i -lt 30 -and -not $subiu; $i++) {
        Start-Sleep -Seconds 1
        $subiu = Test-NetConnection -ComputerName 127.0.0.1 -Port $porta -InformationLevel Quiet -WarningAction SilentlyContinue
    }
    if ($subiu) {
        Write-Host "Ouvido local no ar ($([System.IO.Path]::GetFileName($modelo)))."
    } else {
        Write-Host 'O ouvido local nao subiu em 30 segundos. Se a versao para placa de video nao abre neste PC, rode: powershell -ExecutionPolicy Bypass -File scripts\instalar-local.ps1 -OuvidoNaCpu' -ForegroundColor Yellow
    }
} else {
    Write-Host 'Ouvido local nao instalado: rode scripts\instalar-local.ps1 (ou acenda outra lampada de ouvido na interface).' -ForegroundColor Yellow
}

$mvnLocal = Join-Path $raiz 'tools\maven\bin\mvn.cmd'
$mvn = if (Test-Path $mvnLocal) { $mvnLocal } else { 'mvn' }
foreach ($ferramenta in @('java', $mvn)) {
    if (-not (Get-Command $ferramenta -ErrorAction SilentlyContinue)) {
        Write-Host "Falta o '$ferramenta'. Rode: powershell -ExecutionPolicy Bypass -File scripts\instalar-local.ps1 -InstalarFerramentas" -ForegroundColor Red
        Write-Host 'Depois FECHE e reabra o PowerShell (o PATH so atualiza em um terminal novo) e rode este script de novo.' -ForegroundColor Red
        exit 1
    }
}
if (-not (Get-Command ollama -ErrorAction SilentlyContinue)) {
    Write-Host "Aviso: 'ollama' nao encontrado; o cerebro local nao vai funcionar ate instalar (winget install Ollama.Ollama)." -ForegroundColor Yellow
}

# gravacoes e falas temporarias ficam no disco do Jarvis (nao no C:, que pode estar cheio)
$temporarios = Join-Path $raiz 'data\temporarios'
New-Item -ItemType Directory -Force -Path $temporarios | Out-Null
if ($temporarios -notmatch '\s') {
    & $mvn spring-boot:run "-Dspring-boot.run.jvmArguments=-Djava.io.tmpdir=$temporarios"
} else {
    & $mvn spring-boot:run
}
