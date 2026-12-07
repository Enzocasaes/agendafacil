# Regras de negócio

| RN | Regra | Resposta | Onde é garantida | Testes |
|---|---|---|---|---|
| RN01 | Nome e contato do cliente são obrigatórios e não podem ser vazios (nem só espaços) | 400 | `@NotBlank` no `AppointmentRequest` + `GlobalExceptionHandler` | BDD (Esquema do Cenário, 5 exemplos), integração |
| RN02 | Só é possível agendar serviços cadastrados | 404 | `AppointmentService.create` | BDD, unitário |
| RN03 | Não é permitido agendar em data/hora passada | 422 | `AppointmentService.create` (usa o `Clock` injetado) | BDD, unitário (3 casos) |
| RN04 | Não podem existir dois agendamentos ATIVOS com sobreposição em `[início, fim)` | 409 "Horário indisponível" | `AppointmentRepository.existsActiveOverlapping` sob lock pessimista | BDD (2 cenários), unitário, integração (concorrência) |
| RN05 | Só podem ser cancelados agendamentos existentes (404) e não cancelados (409) | 404 / 409 | `AppointmentService.cancel` | BDD, unitário |
| RN06 | Agendamento cancelado não conta como conflito: o horário volta a ficar livre | — | Consultas filtram `status = ATIVO` | BDD, unitário |
| RN07 | O agendamento só é persistido como ATIVO depois de todas as validações; criação e cancelamento são transacionais | — | Ordem das validações + `@Transactional` | Fault injection (rollback após INSERT/UPDATE) |
| RN08 | Funcionamento das 08:00 às 18:00: o agendamento precisa começar **e terminar** dentro desse intervalo | 422 | `BusinessHours.contains` | BDD (Esquema do Cenário), unitário (4 casos) |

## Decisões tomadas

### Intervalos semiabertos `[início, fim)`
Dois agendamentos `[a, b)` e `[c, d)` se sobrepõem se `a < d` **e** `c < b`. Assim, um agendamento que **começa
exatamente quando o outro termina** é permitido (ex.: Corte + Barba 10:00–10:50 e Barba 10:50–11:10). Há um cenário BDD específico para esse caso.

### Ordem das validações (RN07)
1. Campos obrigatórios (400), validados antes de chegar no service
2. Serviço existe (404)
3. Não é passado (422)
4. Dentro do expediente (422)
5. **Lock** da agenda
6. Sem conflito (409)
7. Grava com status `ATIVO`

Nada é gravado antes do passo 7, e o método inteiro é `@Transactional`: se qualquer coisa falhar, inclusive o banco
depois do INSERT, a transação é desfeita (comprovado pelos testes de fault injection).

### "Agora" e data passada (RN03)
Um horário igual ao instante atual também é considerado passado (`!start.isAfter(now)`). Segundos e frações são
descartados no início do agendamento. O relógio é um bean `Clock` (fuso `America/Sao_Paulo`): em produção é o
relógio do sistema, e nos testes fica congelado em 05/01/2026 07:00.

### Expediente (RN08)
Configurável em `application.properties` (`agendafacil.opening-time`, `agendafacil.closing-time`). O último horário
possível depende da duração: Corte (30 min) pode às 17:30; Corte + Barba (50 min) só até 17:00 na grade de 30 min.

### Disponibilidade (RF05)
- Grade de 30 em 30 minutos a partir da abertura (`agendafacil.slot-minutes`).
- Um horário é oferecido se: o serviço cabe até o fechamento, não sobrepõe nenhum agendamento ATIVO e ainda não passou.
- Data passada → lista vazia (não é erro). Serviço inexistente → 404.
- A API de criação aceita qualquer minuto (ex.: 10:50); a grade de 30 min só vale para as **sugestões**.

### Concorrência: lock pessimista (item opcional)
**Problema:** duas requisições simultâneas para o mesmo horário podem passar juntas pela checagem de conflito
("check-then-act") e criar dois agendamentos sobrepostos.

**Escolha:** **lock pessimista** em uma linha única da tabela `schedule_lock`
(`SELECT ... FOR UPDATE`, via `@Lock(PESSIMISTIC_WRITE)`), adquirido dentro da transação **antes** da checagem de conflito.
Assim as criações são serializadas e a segunda requisição só checa depois que a primeira fez commit, recebendo 409.

**Por que não lock otimista (`@Version`)?** O conflito é entre linhas **diferentes** (dois agendamentos novos), e o
`@Version` só detecta alterações concorrentes na **mesma** linha. Uma constraint única em `start_date_time` também não
resolve, porque os serviços têm durações diferentes e a sobreposição não é igualdade.

**Custo:** todas as criações são serializadas. Para uma única agenda isso é irrelevante. Com várias agendas, o lock
seria por profissional/dia. As leituras (disponibilidade, listagens) não pegam o lock.

**Teste:** `AppointmentApiIntegrationTest.concurrentRequestsForSameSlot` dispara 10 POSTs simultâneos para o mesmo
horário e verifica que exatamente 1 retorna 201, 9 retornam 409 e só 1 agendamento ativo existe no banco.

O `@Version` foi usado no `Appointment` para outro caso: dois **cancelamentos** simultâneos do mesmo agendamento
(`OptimisticLockingFailureException` → 409).

### Falhas de infraestrutura
- `DataAccessException` / `TransactionException` → **503** "Serviço temporariamente indisponível: falha ao acessar o banco de dados..."
- Timeout de leitura → **503** "...a operação excedeu o tempo limite...". Foi usado 503 e não 504 porque a API não é um gateway:
  é ela própria que está indisponível naquele momento.
- Qualquer outra exceção → 500 com mensagem genérica. O stack trace vai **apenas para o log**.
