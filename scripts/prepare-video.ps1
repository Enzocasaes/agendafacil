param(
    [switch]$SkipTests,
    [switch]$SkipDockerPull
)

$ErrorActionPreference = "Stop"
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$DockerDesktop = "C:\Program Files\Docker\Docker\Docker Desktop.exe"
$Obs = "C:\Program Files\obs-studio\bin\64bit\obs64.exe"

Set-Location $RepoRoot

Write-Host "==> Conferindo Java 21 usado pelo Maven Wrapper"
$mavenVersion = (& .\mvnw.cmd -version | Out-String)
if ($mavenVersion -notmatch "Java version: 21\.") {
    throw "O Maven Wrapper não está usando Java 21. Confira JAVA_HOME."
}
Write-Host "Java 21 OK"

if (-not (Test-Path -LiteralPath $Obs)) {
    throw "OBS Studio não encontrado em $Obs"
}
$obsVersion = (Get-Item -LiteralPath $Obs).VersionInfo.ProductVersion
Write-Host "OBS Studio $obsVersion OK"

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    throw "Docker não encontrado. Instale o Docker Desktop antes de continuar."
}

$dockerReady = $false
try {
    $dockerReady = [bool](docker info --format "{{.ServerVersion}}" 2>$null)
} catch { $dockerReady = $false }

if (-not $dockerReady) {
    if (-not (Test-Path -LiteralPath $DockerDesktop)) { throw "Docker Desktop não encontrado." }
    Write-Host "==> Iniciando Docker Desktop"
    Start-Process -FilePath $DockerDesktop -WindowStyle Hidden
    for ($i = 0; $i -lt 60 -and -not $dockerReady; $i++) {
        Start-Sleep -Seconds 2
        try { $dockerReady = [bool](docker info --format "{{.ServerVersion}}" 2>$null) } catch { }
    }
    if (-not $dockerReady) { throw "O engine do Docker não ficou pronto em 2 minutos." }
}
Write-Host "Docker OK"

if (-not $SkipDockerPull) {
    Write-Host "==> Preparando a imagem do k6"
    docker pull grafana/k6:latest
    if ($LASTEXITCODE -ne 0) { throw "Não foi possível baixar a imagem do k6." }
}
docker run --rm grafana/k6:latest version
if ($LASTEXITCODE -ne 0) { throw "Não foi possível executar o k6 via Docker." }

Write-Host "==> Gerando pacote e evidências"
& (Join-Path $PSScriptRoot "collect-evidence.ps1") -SkipTests:$SkipTests
if ($LASTEXITCODE -ne 0) { throw "Falha ao coletar evidências." }

& .\mvnw.cmd -q -DskipTests package
if ($LASTEXITCODE -ne 0) { throw "Falha ao empacotar a aplicação." }

Write-Host ""
Write-Host "Preparação concluída. Próximos comandos:"
Write-Host "  1. .\scripts\start-video-demo.ps1"
Write-Host "  2. Grave os blocos do roteiro em docs\roteiro-video.md"
Write-Host "  3. .\scripts\run-video-performance.ps1"
Write-Host "  4. .\scripts\stop-video-demo.ps1"

