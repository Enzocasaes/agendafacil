$ErrorActionPreference = "Stop"
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$PidFile = Join-Path $RepoRoot "target\video-demo\app.pid"

if (-not (Test-Path -LiteralPath $PidFile)) {
    Write-Host "Nenhuma demonstração iniciada pelo script foi encontrada."
    exit 0
}

$appPid = [int](Get-Content -LiteralPath $PidFile -Raw)
$processInfo = Get-CimInstance Win32_Process -Filter "ProcessId = $appPid" -ErrorAction SilentlyContinue

if ($processInfo) {
    if ($processInfo.CommandLine -notmatch "agendafacil\.jar" -or $processInfo.CommandLine -notmatch "profiles\.active=video") {
        throw "O PID $appPid não corresponde à aplicação de demonstração; ele não será encerrado."
    }
    Stop-Process -Id $appPid -Force
    Write-Host "Aplicação de demonstração encerrada (PID $appPid)."
}

Remove-Item -LiteralPath $PidFile -Force -ErrorAction SilentlyContinue

