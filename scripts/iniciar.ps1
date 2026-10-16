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
$modelo = Join-Path $raiz 'tools\whisper\models\ggml-small.bin'
$servidor = Get-ChildItem -Path (Join-Path $raiz 'tools\whisper') -Recurse -Filter 'whisper-server.exe' -ErrorAction SilentlyContinue | Select-Object -First 1

$noAr = Test-NetConnection -ComputerName 127.0.0.1 -Port $porta -InformationLevel Quiet -WarningAction SilentlyContinue
if ($noAr) {
    Write-Host "Ouvido local ja esta no ar na porta $porta."
} elseif ($servidor -and (Test-Path $modelo)) {
    Write-Host 'Iniciando o ouvido local (whisper.cpp)...'
    $argumentos = @('-m', $modelo, '--host', '127.0.0.1', '--port', "$porta", '--inference-path', '/v1/audio/transcriptions', '-l', 'pt')
    Start-Process -FilePath $servidor.FullName -ArgumentList $argumentos -WindowStyle Minimized | Out-Null
    Start-Sleep -Seconds 3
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

& $mvn spring-boot:run
