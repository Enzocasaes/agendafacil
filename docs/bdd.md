# BDD: cenários Cucumber

## Como está montado

- Features em **português** (`# language: pt`) em `src/test/resources/features/`.
- `RunCucumberTest` é uma suíte JUnit Platform (`@Suite` + `@IncludeEngines("cucumber")`).
- `CucumberSpringConfiguration` sobe a **aplicação real** (`@SpringBootTest(webEnvironment = RANDOM_PORT)`, profile `test`).
- `AgendaFacilSteps` faz as chamadas **HTTP via RestAssured** (teste caixa-preta). O repositório só é usado para
  **limpar o banco antes de cada cenário** (hook `@Before`) e para conferir o estado final em alguns passos.
- Banco H2 em memória; relógio fixo em **05/01/2026 07:00** (o `Contexto` de cada feature confere isso), então "06/01/2026" é sempre "amanhã".
- Tags: `@bdd` (todas), por feature (`@agendamento`, `@cancelamento`, `@consultas`), por tipo (`@sucesso`, `@falha`) e por regra (`@RN01`…`@RN08`, `@RF01`…).
- Relatórios: `target/cucumber-reports/cucumber.html` e `cucumber.json`.

```bash
./mvnw test -Dtest=RunCucumberTest                                     # todos
./mvnw test -Dtest=RunCucumberTest -Dcucumber.filter.tags="@RN04"      # só uma regra
./mvnw test -Dtest=RunCucumberTest -Dcucumber.filter.tags="@falha"     # só caminhos de falha
```

## Cenários obrigatórios

| # | Cenário (feature) | Tipo / regra | Dado | Quando | Então |
|---|---|---|---|---|---|
| 1 | Agendamento realizado com sucesso (`agendamento`) | sucesso, RF02 | agenda vazia | João agenda Corte em 06/01 às 10:00 | 201, status `ATIVO`, término 10:30, 10:00 some da disponibilidade, 1 agendamento ativo no dia |
| 2 | Impedir agendamento em horário ocupado, considerando a duração (`agendamento`) | falha, RN04 | Corte + Barba às 10:00 (ocupa até 10:50) | Maria agenda Corte às 10:30 | 409 "Horário indisponível", erro no formato padrão, continua 1 ativo |
| 3 | Impedir agendamento em data passada (`agendamento`) | falha, RN03 | hoje é 05/01/2026 | agenda para 02/01/2026 | 422 com mensagem, nada gravado |
| 4 | Cancelar agendamento e liberar o horário para um novo agendamento (`cancelamento`) | RN05 + RN06 | Corte às 14:00 (horário indisponível) | cancela | 200, `CANCELADO` com data de cancelamento, 14:00 volta à disponibilidade, Pedro agenda 14:00 com sucesso |
| 5 | Impedir cancelamento de agendamento já cancelado (`cancelamento`) | falha, RN05 | agendamento já cancelado | cancela de novo | 409 "já está cancelado", continua `CANCELADO` |
| 6 | Agendar serviço inexistente (`agendamento`) | falha, RN02 | — | agenda serviço id 999 | 404 "Serviço não encontrado: 999", nada gravado |

## Esquemas do Cenário (Scenario Outline + Examples)

**Campos obrigatórios do cliente não podem ser vazios (RN01):** 5 exemplos. Como o Gherkin apara espaços das células
da tabela, usamos os marcadores `[vazio]` (texto vazio) e `[espaços]` (só espaços), convertidos no step.

| nome | contato | mensagem esperada |
|---|---|---|
| [vazio] | (11) 99999-0000 | O nome do cliente é obrigatório |
| [espaços] | (11) 99999-0000 | O nome do cliente é obrigatório |
| João Silva | [vazio] | O contato do cliente é obrigatório |
| João Silva | [espaços] | O contato do cliente é obrigatório |
| [vazio] | [vazio] | O nome do cliente é obrigatório |

**Impedir agendamento fora do horário de funcionamento (RN08):** 3 exemplos: Corte às 07:30 (antes da abertura),
Corte + Barba às 17:30 (terminaria 18:20) e Sobrancelha às 18:00 (no fechamento).

## Cenários adicionais

| Cenário | Feature | Por que existe |
|---|---|---|
| Horário que começa exatamente no término de outro é permitido | agendamento | Documenta a decisão do intervalo semiaberto `[início, fim)` |
| Impedir cancelamento de agendamento inexistente | cancelamento | Completa a RN05 (404) |
| Consultar os serviços cadastrados (tabela de dados) | consultas | RF01, usando DataTable |
| Dia sem agendamentos: primeiro 08:00, último 17:00 para serviço de 50 min | consultas | RF05 + RN08 |
| Disponibilidade desconta agendamentos considerando a duração | consultas | RF05 + RN04: um combo de 50 min às 09:30 conflitaria com um Corte às 10:00 |
| Disponibilidade de serviço inexistente | consultas | RF05 + RN02 |

**Total: 20 execuções de cenário** (13 em agendamento, 3 em cancelamento, 4 em consultas), todas passando.
