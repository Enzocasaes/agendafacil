param(
    [int]$Port = 8080,
    [string]$Duration = "10s"
)

$ErrorActionPreference = "Stop"
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$PerformanceDir = (Resolve-Path (Join-Path $RepoRoot "performance")).Path
$BaseUrl = "http://host.docker.internal:$Port"

try {
    $health = Invoke-RestMethod "http://localhost:$Port/actuator/health" -TimeoutSec 3
    if ($health.status -ne "UP") { throw "Health check não retornou UP." }
} catch {
    throw "A API não está pronta. Rode primeiro .\scripts\start-video-demo.ps1"
}

docker info --format "{{.ServerVersion}}" | Out-Null
if ($LASTEXITCODE -ne 0) { throw "Docker Desktop não está pronto." }

function Invoke-K6([string[]]$Arguments) {
    docker run --rm -i --add-host host.docker.internal:host-gateway `
        -v "${PerformanceDir}:/work" -w /work -e "BASE_URL=$BaseUrl" `
        grafana/k6:latest run @Arguments
    if ($LASTEXITCODE -ne 0 -and $LASTEXITCODE -ne 99) { throw "k6 falhou (código $LASTEXITCODE)." }
}

Write-Host "==> Massa de dados da demonstração"
Invoke-K6 @("-q", "seed.js")

Write-Host "==> Experimento demonstrativo A: 10 VUs por $Duration"
Invoke-K6 @("-e", "VUS=10", "-e", "DURATION=$Duration", "availability.js")

Write-Host "==> Experimento demonstrativo B: 30 VUs por $Duration"
Invoke-K6 @("-e", "VUS=30", "-e", "DURATION=$Duration", "availability.js")

Write-Host ""
Write-Host "Demonstração concluída. Os experimentos oficiais de 1 minuto já estão em performance\results\."

