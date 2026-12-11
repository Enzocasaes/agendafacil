# AgendaFácil

[![CI](https://github.com/Enzocasaes/agendafacil/actions/workflows/ci.yml/badge.svg)](https://github.com/Enzocasaes/agendafacil/actions/workflows/ci.yml)

API REST de **agendamento de serviços** (barbearia/salão), desenvolvida como trabalho final da disciplina
**Teste de Software**. O foco não é a complexidade do sistema, e sim a demonstração de três técnicas de teste:

| Desafio | Técnica | Onde está |
|---|---|---|
| 1 | **BDD** com Cucumber (Gherkin em português) | [`src/test/resources/features`](src/test/resources/features), [`docs/bdd.md`](docs/bdd.md) |
| 2 | **Fault Injection** com JUnit 5 + Mockito | [`src/test/java/.../faultinjection`](src/test/java/com/agendafacil/faultinjection), [`docs/fault-injection.md`](docs/fault-injection.md) |
| 3 | **Teste de desempenho** com k6 | [`performance/`](performance), [`performance/ANALISE.md`](performance/ANALISE.md) |

Sem interface gráfica, autenticação, pagamento ou notificações: a demonstração é feita pelo **Swagger**.

## Equipe

- Arthur Pedra
- Enzo Casaes
- Gabriel Chagas
- Leonardo Viana
- Marcus
- Pedro Henrique Maia

## Stack

- Java 21, Spring Boot 3.5 (Web, Data JPA, Validation, Actuator), Maven (com Maven Wrapper)
- H2: **modo arquivo** na aplicação (`./data/agendafacil`), **em memória** nos testes (profile `test`)
- springdoc-openapi (Swagger UI)
- Testes: JUnit 5, Cucumber 7 (`cucumber-java`, `cucumber-spring`, `cucumber-junit-platform-engine`), RestAssured, Mockito (`@MockitoSpyBean`)
- Desempenho: k6
- Docker e docker-compose (opcional)

## Funcionalidades

| RF | Endpoint | Descrição |
|---|---|---|
| RF01 | `GET /services` | Lista os serviços (id, nome, descrição, preço, duração) |
| RF02 | `POST /appointments` | Realiza um agendamento → `201` com status `ATIVO` e horário de término calculado |
| RF03 | `GET /appointments?date=&status=` · `GET /appointments/{id}` | Consulta agendamentos |
| RF04 | `PATCH /appointments/{id}/cancel` | Cancela (status `CANCELADO` + data/hora do cancelamento) |
| RF05 | `GET /appointments/availability?date=&serviceId=` | Horários livres do dia, de 30 em 30 min |

Regras de negócio RN01–RN08: veja [`docs/regras-de-negocio.md`](docs/regras-de-negocio.md). Resumo dos códigos HTTP:

| Situação | Status |
|---|---|
| Nome/contato vazios, JSON ou parâmetro inválido (RN01) | 400 |
| Serviço ou agendamento inexistente (RN02, RN05) | 404 |
| Horário ocupado (RN04) · agendamento já cancelado (RN05) | 409 |
| Data passada (RN03) · fora do horário 08:00–18:00 (RN08) | 422 |
| Falha de banco / timeout (infraestrutura) | 503 |

Todos os erros seguem o formato `{ timestamp, status, error, message, path }`, **sem stack trace**.

## Pré-requisitos

- **JDK 21** (`java -version` deve mostrar 21). Se houver mais de um JDK instalado, aponte `JAVA_HOME` para o 21:
  o `mvnw` usa o `JAVA_HOME`.
- k6 (só para o desafio 3): `winget install k6 --source winget` (Windows), `brew install k6` (macOS) ou
  [instruções oficiais](https://grafana.com/docs/k6/latest/set-up/install-k6/).
- Não é preciso instalar o Maven: use `./mvnw` (Linux/macOS/Git Bash) ou `mvnw.cmd` (Windows).

## Como rodar a aplicação

```bash
./mvnw spring-boot:run
```

| Recurso | URL |
|---|---|
| **Swagger UI** | http://localhost:8080/swagger-ui.html |
| OpenAPI (JSON) | http://localhost:8080/v3/api-docs |
| Console H2 | http://localhost:8080/h2-console (JDBC URL `jdbc:h2:file:./data/agendafacil`, usuário `sa`, sem senha) |
| Health check | http://localhost:8080/actuator/health |

Os dados ficam em `./data/` e **persistem entre execuções**. Para zerar, apague a pasta `data/`.
No primeiro start, 4 serviços são cadastrados automaticamente (Corte, Barba, Corte + Barba, Sobrancelha).

Também há uma collection do Postman com todos os endpoints: [`docs/AgendaFacil.postman_collection.json`](docs/AgendaFacil.postman_collection.json).

Exemplo rápido:

```bash
curl -X POST http://localhost:8080/appointments -H "Content-Type: application/json" \
  -d '{"clientName":"João Silva","clientContact":"(11) 99999-0000","serviceId":1,"startDateTime":"2030-01-10T10:00:00"}'
curl "http://localhost:8080/appointments/availability?date=2030-01-10&serviceId=1"
```

## Testes

```bash
./mvnw test                                   # tudo: 61 testes (unitários, integração, BDD, fault injection)
```

| O quê | Comando |
|---|---|
| Só o **BDD** (Cucumber) | `./mvnw test -Dtest=RunCucumberTest` &nbsp;ou&nbsp; `./mvnw test -Dgroups=bdd` |
| Só uma regra do BDD | `./mvnw test -Dtest=RunCucumberTest -Dcucumber.filter.tags="@RN04"` |
| Só cenários de falha do BDD | `./mvnw test -Dtest=RunCucumberTest -Dcucumber.filter.tags="@falha"` |
| Só o **Fault Injection** | `./mvnw test -Dgroups=fault-injection` |
| Só os unitários | `./mvnw test -Dtest="*ServiceTest,TimeLimiterTest"` |

> No Windows (PowerShell), coloque entre aspas os argumentos com ponto ou vírgula, por exemplo
> `.\mvnw.cmd test "-Dgroups=fault-injection"`. Se os acentos aparecerem quebrados no console, rode `chcp 65001` antes.

**Relatórios do Cucumber:** `target/cucumber-reports/cucumber.html` (abra no navegador) e `cucumber.json`.
**CI:** a cada push e pull request, o GitHub Actions ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)) roda todos os testes, mostra uma tabela
de resultados no resumo da execução e publica os relatórios do Cucumber e do Surefire como artefatos para download.
Relatórios do JUnit: `target/surefire-reports/`.

### Organização dos testes

| Pacote / pasta | Tipo | Qtde |
|---|---|---|
| `service/` | Unitários das regras de negócio (Mockito puro, sem Spring) | 27 |
| `integration/` | Integração via HTTP: formato de erro, filtros, **concorrência** (10 POSTs simultâneos → 1 criado) | 5 |
| `bdd/` + `features/*.feature` | Cucumber contra a API real (porta aleatória + RestAssured) | 20 cenários |
| `faultinjection/` | Injeção de falhas com `@MockitoSpyBean` nos repositórios | 9 |

Os testes usam um **relógio fixo** (`agendafacil.fixed-clock=2026-01-05T07:00:00` no profile `test`). Por isso as
datas dos cenários ("06/01/2026" é sempre "amanhã") e a regra de data passada são determinísticas.

## Desempenho (k6)

Scripts em [`performance/`](performance). O caminho mais simples executa tudo: sobe a aplicação, popula a massa de dados, aquece a JVM,
roda o **Experimento A (10 VUs, 1 min)** e o **Experimento B (30 VUs, 1 min)** e gera a tabela comparativa:

```bash
./scripts/run-performance.sh            # Linux / macOS / Git Bash
scripts\run-performance.bat             # Windows (duplo clique ou cmd)
.\scripts\run-performance.ps1           # Windows PowerShell (parâmetros: -Duration 1m -Port 8080 -K6 caminho\k6.exe)
```

Manualmente, com a aplicação rodando:

```bash
k6 run performance/seed.js                                                                       # massa de dados
k6 run -e VUS=10 --summary-export performance/results/experimento-A.json performance/availability.js
k6 run -e VUS=30 --summary-export performance/results/experimento-B.json performance/availability.js
k6 run -q performance/compare.js                                                                 # tabela A x B
k6 run -e VUS=10 performance/services.js                                                         # opcional: GET /services
```

Resultados em `performance/results/` e análise em [`performance/ANALISE.md`](performance/ANALISE.md).

## Preparação para gravar o vídeo

No Windows, um único comando valida Java, OBS e Docker, prepara o k6 via Docker, executa os testes, copia as
evidências persistentes e empacota a API:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\prepare-video.ps1
```

Depois use `scripts/start-video-demo.ps1`, `scripts/run-video-performance.ps1` e `scripts/stop-video-demo.ps1`.
O roteiro completo, incluindo a configuração do OBS e as falas sugeridas, está em
[`docs/roteiro-video.md`](docs/roteiro-video.md).

## Docker (opcional)

```bash
docker compose up --build                              # API em http://localhost:8080 (dados no volume agendafacil-data)
docker compose --profile perf run --rm k6-seed         # popula a massa de dados
docker compose --profile perf run --rm k6-a            # Experimento A
docker compose --profile perf run --rm k6-b            # Experimento B
docker compose down                                    # para tudo (os dados continuam no volume; use -v para apagar)
```

Para um teste rápido, passe outra duração: `docker compose --profile perf run --rm -e DURATION=10s k6-a`.
Os resultados do k6 vão para `performance/results/`, que fica montada no container. Atenção: a carga roda na mesma máquina,
passando pela rede virtual do Docker, então os números não são comparáveis aos da execução fora do Docker.

## Estrutura do repositório

```
src/main/java/com/agendafacil/
  config/        AgendaProperties (horário, slot, timeout), ClockConfig, OpenApiConfig
  controller/    ServiceOfferingController, AppointmentController
  service/       AppointmentService, AvailabilityService, ServiceOfferingService, BusinessHours, TimeLimiter
  repository/    Spring Data JPA (inclui ScheduleLockRepository: lock pessimista)
  domain/        Entidades JPA (não são expostas na API)
  dto/           Requests/responses (records) e ErrorResponse
  exception/     Exceções de domínio + GlobalExceptionHandler
  seed/          DataSeeder (serviços iniciais, idempotente)
src/test/java/com/agendafacil/   service/ · integration/ · bdd/ · faultinjection/
src/test/resources/features/     agendamento.feature · cancelamento.feature · consultas.feature
performance/                     scripts k6, resultados e ANALISE.md
scripts/                         run-performance.sh / .ps1 / .bat
docs/                            requisitos, regras de negócio, BDD, fault injection, evidências, Postman
```

## Documentação

- [Requisitos e escopo](docs/requisitos.md)
- [Regras de negócio e decisões](docs/regras-de-negocio.md)
- [Cenários BDD](docs/bdd.md)
- [Fault Injection](docs/fault-injection.md)
- [Análise de desempenho](performance/ANALISE.md)
- [Evidências](docs/evidencias/README.md)
