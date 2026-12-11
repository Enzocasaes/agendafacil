# Evidências

Esta pasta contém evidências persistentes da execução dos três desafios. Diferentemente de `target/`, estes arquivos
devem ser versionados no Git.

| Arquivo | Evidência |
|---|---|
| `04-mvn-test-resumo.md` | Total da suíte automatizada e resultado por classe |
| `05-cucumber-report.html` | Relatório navegável dos 20 cenários BDD |
| `05-cucumber-report.json` | Resultado estruturado do Cucumber |
| `06-fault-injection-surefire.txt` | Relatórios dos 9 testes de Fault Injection |
| `08-k6-experimento-A.txt` | Saída completa do experimento oficial A: 10 VUs por 1 minuto |
| `09-k6-experimento-B.txt` | Saída completa do experimento oficial B: 30 VUs por 1 minuto |
| `10-k6-comparacao.md` | Tabela comparativa das métricas obrigatórias |

## Atualização automática

Na raiz do projeto, execute:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\collect-evidence.ps1
```

O script executa todos os testes, confere os relatórios e atualiza as cópias desta pasta. Para apenas recopiá-los
depois de uma execução já concluída, use `-SkipTests`.

As demonstrações do Swagger (201, 409 e cancelamento) são mostradas ao vivo no vídeo, usando o banco isolado do
profile `video`. O roteiro contém os corpos JSON e a ordem exata das operações.
