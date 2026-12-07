# Fault Injection

## Abordagem

- Testes em `src/test/java/com/agendafacil/faultinjection/`, marcados com `@Tag("fault-injection")`.
- A aplicação **real** sobe (`@SpringBootTest`, porta aleatória, H2 em memória) e é chamada por HTTP (RestAssured).
- Os repositórios são trocados por **spies** do Mockito (`@MockitoSpyBean`): por padrão executam o código real, e
  em cada teste **um único método** recebe a falha com `doThrow(...)` ou `doAnswer(...)`.
- Em **todos** os testes verificamos: (1) a **resposta HTTP** (status, mensagem amigável, formato padrão, sem stack
  trace), (2) a **consistência do banco** pelo repositório real **e** pela API (GET por id, disponibilidade) e,
  quando faz sentido, (3) a **recuperação**: removida a falha, a mesma operação funciona.
- Os spies são resetados automaticamente após cada teste, então a falha não vaza para o próximo.

```bash
./mvnw test -Dgroups=fault-injection
```

> **Detalhe técnico:** repositórios Spring Data são proxies JDK de interfaces. Para eles, o `@MockitoSpyBean` cria um
> spy que **delega** ao bean original, e `invocation.callRealMethod()` não funciona. Quando precisamos executar o
> comportamento real e depois falhar ("o INSERT acontece e a conexão cai"), usamos o helper
> `callRealBehavior(invocation)` da classe base, que chama a resposta de delegação do próprio spy.

## Cenário 1: RF02, falha na persistência do agendamento

Classe: `CreateAppointmentPersistenceFaultTest`

| Item | Descrição |
|---|---|
| Funcionalidade | RF02: `POST /appointments` |
| Ponto de injeção | `AppointmentRepository.save(Appointment)` e `ScheduleLockRepository.acquire(Long)` |
| Falhas injetadas | **(a)** `save` lança `DataAccessResourceFailureException` (o banco cai na hora de gravar). **(b)** `save` executa o INSERT de verdade e **depois** lança a exceção (a conexão cai antes do commit). **(c)** `acquire` lança `CannotAcquireLockException` (timeout de lock) |
| Comportamento esperado | 503 com "Serviço temporariamente indisponível: falha ao acessar o banco de dados. Nenhuma alteração foi realizada...", **nenhum agendamento no banco** e o horário **continua disponível** em `/availability` |
| Resultado obtido | ✅ 3/3 testes passando. Em (b), o INSERT chegou a gerar id, mas o rollback da transação (`@Transactional`) removeu o registro: `count() == 0`. Após remover a falha, o mesmo POST retorna 201 |
| Melhorias | Retry com backoff para falhas transitórias (Spring Retry/Resilience4j); header `Retry-After` no 503; idempotency key no POST para o cliente poder repetir sem duplicar |

## Cenário 2: RF04, falha ao gravar o cancelamento

Classe: `CancelAppointmentFaultTest`

| Item | Descrição |
|---|---|
| Funcionalidade | RF04: `PATCH /appointments/{id}/cancel` |
| Pré-condição | Agendamento ATIVO às 14:00 criado **sem falha** |
| Ponto de injeção | `AppointmentRepository.save(Appointment)` durante o cancelamento |
| Falhas injetadas | **(a)** `save` lança `DataAccessResourceFailureException`. **(b)** `save` + `flush` executam o `UPDATE status='CANCELADO'` no banco e **depois** a exceção é lançada |
| Comportamento esperado | 503; o agendamento **continua ATIVO** e `cancelledAt` continua nulo (no banco e na API); o horário **continua ocupado** em `/availability`; um novo POST no mesmo horário continua recebendo 409 |
| Resultado obtido | ✅ 2/2 testes passando. Em (b), o UPDATE foi enviado ao banco, mas o rollback restaurou `ATIVO`. Após remover a falha, o cancelamento retorna 200 e o horário é liberado |
| Melhorias | Mesmas do cenário 1. Para cancelamento, a operação é naturalmente idempotente do ponto de vista do cliente: repetir após um 503 é seguro |

## Cenário 3: RF05/RF01, latência acima do timeout

Classe: `ReadLatencyFaultTest` (timeout configurado em **1 s** neste teste; 3 s na aplicação)

| Item | Descrição |
|---|---|
| Funcionalidade | RF05: `GET /appointments/availability` e RF01: `GET /services` |
| Ponto de injeção | `AppointmentRepository.findByStatusAndStartDateTimeBeforeAndEndDateTimeAfter(...)` e `ServiceOfferingRepository.findAll(Sort)` |
| Falha injetada | `doAnswer` com `Thread.sleep(5000)` antes de executar a consulta real (banco lento) |
| Comportamento esperado | 503 "...a operação excedeu o tempo limite..." em **menos de 2,5 s** (sem esperar os 5 s); os outros endpoints continuam respondendo durante a falha; nenhum dado alterado; sem a falha, volta a responder 200 |
| Resultado obtido | ✅ 4/4 testes passando: disponibilidade em ~1 s com 503; **10 requisições simultâneas** com banco lento respondem 503 em menos de 4 s no total (o servidor não trava); `/services` com 503 no prazo; teste de controle sem falha responde 200 em menos de 1 s |
| Melhorias | Circuit breaker (Resilience4j) para parar de chamar o banco depois de N timeouts seguidos; `statement timeout` também no banco/JDBC (para a consulta parar lá também); cache do catálogo de serviços, para que o RF01 nem dependa do banco |

### Como o timeout foi implementado

`TimeLimiter` (em `service/`) executa a consulta em uma **virtual thread** (Java 21) e espera no máximo
`agendafacil.read-timeout-ms`. Se o tempo estoura, a tarefa é **cancelada (interrompida)** e é lançada
`ServiceTimeoutException`, que vira 503.

Por que não usar só `@Transactional(timeout = ...)`? Porque o timeout transacional do Spring só é **verificado quando
um novo comando SQL vai ser executado**: ele não interrompe uma chamada que já está travada, e o cliente esperaria
os 5 s inteiros. Nas escritas (criação e cancelamento) usamos `@Transactional(timeout = 5)` como proteção extra
contra espera longa pelo lock.

## Prova de que os testes detectam defeitos

Como verificação, o `@Transactional` foi removido temporariamente de `create` e `cancel` (mutação manual).
Resultado: **4 dos 9 testes de fault injection falharam**, incluindo os dois de cancelamento (falha no save e falha
após o UPDATE), que verificam se o agendamento continua `ATIVO` depois do 503. Ou seja, os testes não passam "por acaso": eles
detectam a perda de atomicidade. O código foi restaurado em seguida.

## Resumo

| # | Cenário | Testes | Status |
|---|---|---|---|
| 1 | RF02: falha na persistência (save, após INSERT, lock) | 3 | ✅ |
| 2 | RF04: falha ao gravar o cancelamento (save, após UPDATE) | 2 | ✅ |
| 3 | RF05/RF01: latência acima do timeout (inclui concorrência e controle) | 4 | ✅ |
