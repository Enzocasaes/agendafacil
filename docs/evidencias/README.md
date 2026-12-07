# Evidências

Pasta para guardar as evidências usadas no relatório e no vídeo. Sugestão de nomes e conteúdo:

| Arquivo sugerido | O que salvar | Como gerar |
|---|---|---|
| `01-swagger.png` | Swagger UI com os endpoints | `./mvnw spring-boot:run` → http://localhost:8080/swagger-ui.html |
| `02-swagger-post-201.png` | Um POST com sucesso (201) no Swagger | "Try it out" em `POST /appointments` |
| `03-swagger-post-409.png` | O mesmo horário de novo → 409 "Horário indisponível" | Repetir o POST |
| `04-mvn-test.png` | Saída do `./mvnw test` com `Tests run: 61, Failures: 0` | `./mvnw test` |
| `05-cucumber-report.png` + `cucumber.html` | Relatório HTML do Cucumber | `./mvnw test -Dtest=RunCucumberTest` → copiar `target/cucumber-reports/cucumber.html` |
| `06-fault-injection.png` | Saída do `./mvnw test -Dgroups=fault-injection` | — |
| `07-fault-injection-surefire.txt` | Relatório do Surefire dos testes de falha | copiar `target/surefire-reports/*FaultTest.txt` |
| `08-k6-experimento-A.png` / `09-k6-experimento-B.png` | Resumo final do k6 de cada experimento | `scripts/run-performance.*` |
| `10-comparacao.png` | Tabela de `performance/results/comparacao.md` | — |

Os arquivos `performance/results/experimento-A.json` e `experimento-B.json` (exportados com `--summary-export`) já
ficam versionados na pasta `performance/results/`.

> Dica: a pasta `target/` é apagada a cada build e não vai para o git. Copie para cá o que precisar guardar.
