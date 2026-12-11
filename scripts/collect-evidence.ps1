param(
    [switch]$SkipTests
)

$ErrorActionPreference = "Stop"
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$EvidenceDir = Join-Path $RepoRoot "docs\evidencias"
$SurefireDir = Join-Path $RepoRoot "target\surefire-reports"
$CucumberDir = Join-Path $RepoRoot "target\cucumber-reports"

Set-Location $RepoRoot

if (-not $SkipTests) {
    Write-Host "==> Executando os testes para gerar evidências atuais"
    & .\mvnw.cmd test
    if ($LASTEXITCODE -ne 0) { throw "A suíte de testes falhou; as evidências não foram atualizadas." }
}

if (-not (Test-Path -LiteralPath $SurefireDir) -or -not (Test-Path -LiteralPath $CucumberDir)) {
    throw "Relatórios não encontrados. Execute sem -SkipTests para gerá-los."
}

New-Item -ItemType Directory -Force -Path $EvidenceDir | Out-Null

Write-Host "==> Copiando relatório do Cucumber"
Copy-Item -LiteralPath (Join-Path $CucumberDir "cucumber.html") `
    -Destination (Join-Path $EvidenceDir "05-cucumber-report.html") -Force
Copy-Item -LiteralPath (Join-Path $CucumberDir "cucumber.json") `
    -Destination (Join-Path $EvidenceDir "05-cucumber-report.json") -Force

$reportFiles = Get-ChildItem -LiteralPath $SurefireDir -Filter "TEST-*.xml" | Sort-Object Name
$suites = foreach ($report in $reportFiles) {
    [xml]$xml = Get-Content -LiteralPath $report.FullName
    $testCases = @($xml.SelectNodes("//testcase"))
    [pscustomobject]@{
        Name = $xml.testsuite.name
        Tests = $testCases.Count
        Failures = @($xml.SelectNodes("//failure")).Count
        Errors = @($xml.SelectNodes("//error")).Count
        Skipped = @($xml.SelectNodes("//skipped")).Count
    }
}

$totalTests = ($suites | Measure-Object Tests -Sum).Sum
$totalFailures = ($suites | Measure-Object Failures -Sum).Sum
$totalErrors = ($suites | Measure-Object Errors -Sum).Sum
$totalSkipped = ($suites | Measure-Object Skipped -Sum).Sum
$generatedAt = Get-Date -Format "yyyy-MM-dd HH:mm:ss zzz"

$summary = [System.Collections.Generic.List[string]]::new()
$summary.Add("# Evidência da suíte automatizada")
$summary.Add("")
$summary.Add("Gerada em **$generatedAt** pelo script ``scripts/collect-evidence.ps1``.")
$summary.Add("")
$summary.Add("| Total | Falhas | Erros | Ignorados | Resultado |")
$summary.Add("|---:|---:|---:|---:|---|")
$result = if ($totalFailures -eq 0 -and $totalErrors -eq 0) { "APROVADO" } else { "REPROVADO" }
$summary.Add("| $totalTests | $totalFailures | $totalErrors | $totalSkipped | **$result** |")
$summary.Add("")
$summary.Add("## Resultado por suíte")
$summary.Add("")
$summary.Add("| Suíte | Testes | Falhas | Erros | Ignorados |")
$summary.Add("|---|---:|---:|---:|---:|")
foreach ($suite in $suites) {
    $summary.Add("| ``$($suite.Name)`` | $($suite.Tests) | $($suite.Failures) | $($suite.Errors) | $($suite.Skipped) |")
}
$summary.Add("")
$summary.Add("> A contagem usa cada elemento ``testcase`` dos XMLs do Surefire. Isso preserva as 20 execuções do Cucumber, inclusive exemplos com nomes repetidos.")
$summary | Set-Content -LiteralPath (Join-Path $EvidenceDir "04-mvn-test-resumo.md") -Encoding UTF8

Write-Host "==> Copiando evidências de Fault Injection"
$faultReports = Get-ChildItem -LiteralPath $SurefireDir -Filter "*FaultTest.txt" | Sort-Object Name
$faultOutput = [System.Collections.Generic.List[string]]::new()
$faultOutput.Add("Fault Injection - relatórios do Maven Surefire")
$faultOutput.Add("Gerado em: $generatedAt")
$faultOutput.Add("")
foreach ($report in $faultReports) {
    $faultOutput.Add("===== $($report.Name) =====")
    $faultOutput.AddRange([string[]](Get-Content -LiteralPath $report.FullName))
    $faultOutput.Add("")
}
$faultOutput | Set-Content -LiteralPath (Join-Path $EvidenceDir "06-fault-injection-surefire.txt") -Encoding UTF8

Write-Host "==> Copiando resultados de desempenho já executados"
Copy-Item -LiteralPath (Join-Path $RepoRoot "performance\results\experimento-A.txt") `
    -Destination (Join-Path $EvidenceDir "08-k6-experimento-A.txt") -Force
Copy-Item -LiteralPath (Join-Path $RepoRoot "performance\results\experimento-B.txt") `
    -Destination (Join-Path $EvidenceDir "09-k6-experimento-B.txt") -Force
Copy-Item -LiteralPath (Join-Path $RepoRoot "performance\results\comparacao.md") `
    -Destination (Join-Path $EvidenceDir "10-k6-comparacao.md") -Force

Write-Host ""
Write-Host "Evidências atualizadas em: $EvidenceDir"
Write-Host "Resultado: $totalTests testes, $totalFailures falhas, $totalErrors erros, $totalSkipped ignorados."

