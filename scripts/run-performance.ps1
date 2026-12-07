# Sobe a aplicação (profile perf), popula a massa de dados e roda os experimentos A (10 VUs) e B (30 VUs).
# Resultados em performance\results\.
#
# Uso (PowerShell):  .\scripts\run-performance.ps1
#                    .\scripts\run-performance.ps1 -Duration 30s -K6 C:\tools\k6.exe
param(
    [int]$Port = 8080,
    [string]$Duration = "1m",
    [string]$ThinkTime = "0",
    [string]$K6 = $(if ($env:K6_BIN) { $env:K6_BIN } else { "k6" })
)
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")

$BaseUrl = "http://localhost:$Port"
$Results = "performance\results"
$Java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin\java.exe" } else { "java" }

if (-not (Get-Command $K6 -ErrorAction SilentlyContinue)) {
    Write-Error "k6 não encontrado. Instale com: winget install k6 --source winget  (ou use -K6 caminho\k6.exe)"
}
try { Invoke-WebRequest "$BaseUrl/actuator/health" -UseBasicParsing -TimeoutSec 2 | Out-Null
      Write-Error "Já existe algo respondendo em $BaseUrl. Pare a aplicação ou use -Port." } catch [System.Net.WebException] { }

Write-Host "==> Empacotando a aplicação"
& .\mvnw.cmd -q -DskipTests package
if ($LASTEXITCODE -ne 0) { throw "Falha no build" }

New-Item -ItemType Directory -Force $Results, "data\perf" | Out-Null
Write-Host "==> Subindo a aplicação (profile perf) em $BaseUrl"
$app = Start-Process -FilePath $Java -PassThru -NoNewWindow `
    -ArgumentList "-jar", "target\agendafacil.jar", "--spring.profiles.active=perf", "--server.port=$Port" `
    -RedirectStandardOutput "$Results\app.log" -RedirectStandardError "$Results\app-err.log"

# Executa o k6. Os logs do k6 saem no stderr: no PowerShell 5.1 isso não pode ser tratado como erro fatal.
# Com -LogFile, a saída também é gravada em UTF-8 (o Tee-Object do PS 5.1 gravaria em UTF-16).
function Invoke-K6([string[]]$K6Args, [string]$LogFile) {
    $ErrorActionPreference = "Continue"
    if ($LogFile) {
        & $K6 run @K6Args 2>&1 | ForEach-Object { $line = "$_"; Write-Host $line; $line } |
            Set-Content -Encoding UTF8 $LogFile
    } else {
        & $K6 run @K6Args 2>&1 | ForEach-Object { Write-Host "$_" }
    }
    # 99 = threshold violado; aqui os thresholds são apenas informativos
    if ($LASTEXITCODE -ne 0 -and $LASTEXITCODE -ne 99) { throw "k6 falhou (código $LASTEXITCODE)" }
    if ($LASTEXITCODE -eq 99) { Write-Host "(aviso: threshold informativo violado - veja o resumo acima)" }
}

try {
    $up = $false
    for ($i = 0; $i -lt 90 -and -not $up; $i++) {
        try { $up = (Invoke-RestMethod "$BaseUrl/actuator/health" -TimeoutSec 2).status -eq "UP" } catch { Start-Sleep 1 }
        if ($app.HasExited) { throw "A aplicação não subiu. Veja $Results\app.log" }
    }
    if (-not $up) { throw "Timeout aguardando a aplicação" }

    Write-Host "==> Populando massa de dados"
    Invoke-K6 @("-q", "-e", "BASE_URL=$BaseUrl", "performance/seed.js")

    Write-Host "==> Aquecimento da JVM (15 s, não medido)"
    Invoke-K6 @("-q", "--summary-mode=disabled", "-e", "BASE_URL=$BaseUrl", "-e", "VUS=10", "-e", "DURATION=15s",
        "performance/availability.js")

    Write-Host "==> Experimento A: 10 VUs por $Duration"
    Invoke-K6 @("-e", "BASE_URL=$BaseUrl", "-e", "VUS=10", "-e", "DURATION=$Duration", "-e", "THINK_TIME=$ThinkTime",
        "--summary-export", "$Results/experimento-A.json", "performance/availability.js") "$Results\experimento-A.txt"

    Start-Sleep 5
    Write-Host "==> Experimento B: 30 VUs por $Duration"
    Invoke-K6 @("-e", "BASE_URL=$BaseUrl", "-e", "VUS=30", "-e", "DURATION=$Duration", "-e", "THINK_TIME=$ThinkTime",
        "--summary-export", "$Results/experimento-B.json", "performance/availability.js") "$Results\experimento-B.txt"

    Write-Host "==> Comparação"
    Invoke-K6 @("-q", "performance/compare.js")
    Write-Host "Resultados salvos em $Results\ (experimento-A.json, experimento-B.json, comparacao.md)"
}
finally {
    Write-Host "==> Parando a aplicação"
    if (-not $app.HasExited) { Stop-Process -Id $app.Id -Force }
}
