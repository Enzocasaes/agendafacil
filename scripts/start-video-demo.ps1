param(
    [int]$Port = 8080,
    [switch]$NoOpen
)

$ErrorActionPreference = "Stop"
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$RuntimeDir = Join-Path $RepoRoot "target\video-demo"
$PidFile = Join-Path $RuntimeDir "app.pid"
$Jar = Join-Path $RepoRoot "target\agendafacil.jar"
$Java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin\java.exe" } else { "java" }
$BaseUrl = "http://localhost:$Port"

Set-Location $RepoRoot
New-Item -ItemType Directory -Force -Path $RuntimeDir | Out-Null

if (Test-Path -LiteralPath $PidFile) {
    $oldPid = [int](Get-Content -LiteralPath $PidFile -Raw)
    if (Get-Process -Id $oldPid -ErrorAction SilentlyContinue) {
        throw "A demonstração já está rodando no processo $oldPid. Use .\scripts\stop-video-demo.ps1 primeiro."
    }
    Remove-Item -LiteralPath $PidFile -Force
}

try {
    Invoke-WebRequest "$BaseUrl/actuator/health" -UseBasicParsing -TimeoutSec 2 | Out-Null
    throw "Já existe uma aplicação respondendo em $BaseUrl. Pare-a ou escolha outra porta."
} catch [System.Net.WebException] { }

if (-not (Test-Path -LiteralPath $Jar)) {
    Write-Host "==> Empacotando a aplicação"
    & .\mvnw.cmd -q -DskipTests package
    if ($LASTEXITCODE -ne 0) { throw "Falha no build." }
}

Write-Host "==> Iniciando AgendaFácil para a gravação"
$QuotedJar = '"' + $Jar + '"'
$app = Start-Process -FilePath $Java -PassThru -WindowStyle Hidden -WorkingDirectory $RepoRoot `
    -ArgumentList "-jar", $QuotedJar, "--spring.profiles.active=video", "--server.port=$Port" `
    -RedirectStandardOutput (Join-Path $RuntimeDir "app.log") `
    -RedirectStandardError (Join-Path $RuntimeDir "app-err.log")
$app.Id | Set-Content -LiteralPath $PidFile -Encoding ASCII

$ready = $false
for ($i = 0; $i -lt 90 -and -not $ready; $i++) {
    if ($app.HasExited) { throw "A aplicação encerrou. Veja target\video-demo\app.log." }
    try { $ready = (Invoke-RestMethod "$BaseUrl/actuator/health" -TimeoutSec 2).status -eq "UP" } catch { Start-Sleep 1 }
}
if (-not $ready) { throw "Timeout aguardando a aplicação." }

Write-Host "AgendaFácil pronta em $BaseUrl (PID $($app.Id))."
Write-Host "Swagger: $BaseUrl/swagger-ui.html"
Write-Host "Relatório Cucumber: docs\evidencias\05-cucumber-report.html"

if (-not $NoOpen) {
    Start-Process "$BaseUrl/swagger-ui.html"
    Start-Process (Join-Path $RepoRoot "docs\evidencias\05-cucumber-report.html")
}

