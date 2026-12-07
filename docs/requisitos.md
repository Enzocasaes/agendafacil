# Requisitos e escopo

## Sistema

**AgendaFácil** é uma API REST para um pequeno estabelecimento (barbearia/salão) com **uma agenda única**, ou seja,
um profissional/cadeira. Clientes consultam os serviços, veem os horários livres, agendam e cancelam.

## Requisitos funcionais escolhidos

| RF | Nome | Endpoint | Resultado |
|---|---|---|---|
| RF01 | Consultar serviços | `GET /services` | Lista com id, nome, descrição, preço e duração (min), ordenada por id |
| RF02 | Realizar agendamento | `POST /appointments` | `201 Created` + header `Location`; corpo com id, cliente, serviço, início, **fim calculado** e status `ATIVO` |
| RF03 | Consultar agendamentos | `GET /appointments` (filtros opcionais `date=yyyy-MM-dd`, `status=ATIVO\|CANCELADO`) e `GET /appointments/{id}` | Lista ordenada por início, ou o agendamento |
| RF04 | Cancelar agendamento | `PATCH /appointments/{id}/cancel` | Status `CANCELADO` e `cancelledAt` preenchido |
| RF05 | Verificar disponibilidade | `GET /appointments/availability?date=&serviceId=` | Horários de início livres (`"HH:mm"`), de 30 em 30 min, descontando agendamentos ativos e respeitando a duração do serviço e o expediente |

Serviços iniciais (seed): Corte (30 min, R$ 40), Barba (20 min, R$ 30), Corte + Barba (50 min, R$ 65), Sobrancelha (15 min, R$ 20).

### Exemplo de request/response (RF02)

```http
POST /appointments
Content-Type: application/json

{ "clientName": "João Silva", "clientContact": "(11) 99999-0000", "serviceId": 3, "startDateTime": "2030-01-10T10:00:00" }
```

```json
{
  "id": 1, "clientName": "João Silva", "clientContact": "(11) 99999-0000",
  "serviceId": 3, "serviceName": "Corte + Barba", "durationMinutes": 50,
  "startDateTime": "2030-01-10T10:00:00", "endDateTime": "2030-01-10T10:50:00",
  "status": "ATIVO", "createdAt": "2030-01-05T09:12:03", "cancelledAt": null
}
```

## Fora do escopo (e por quê)

| Item | Motivo |
|---|---|
| Interface gráfica | O objetivo é demonstrar técnicas de teste; o Swagger é suficiente para a demonstração |
| Autenticação/autorização | Aumentaria a complexidade sem contribuir para BDD, fault injection ou desempenho |
| Cadastro/edição de serviços | Catálogo fixo via seed; RF01 só precisa listar |
| Vários profissionais/agendas | Uma agenda única deixa a regra de conflito (RN04) clara e fácil de testar |
| Pagamento, notificações, integrações externas | Fora do contexto da disciplina |
| Remarcação | Pode ser feita como cancelamento + novo agendamento (RN06) |
| Paginação | Apontada como melhoria na análise de desempenho |

## Justificativa do escopo

Os 5 RFs formam o ciclo completo de um agendamento (**consultar → verificar → agendar → cancelar**) e criam
pontos de teste interessantes para cada desafio:

- **BDD:** regras com bastante caso de borda e fáceis de descrever em linguagem de negócio (conflito considerando a
  duração, data passada, horário liberado após cancelamento).
- **Fault Injection:** há escrita (RF02, RF04), onde importa a **consistência após a falha** (rollback), e leitura
  (RF01, RF05), onde importa o **tempo de resposta sob falha** (timeout).
- **Desempenho:** o RF05 é a operação de leitura mais custosa (consulta + cálculo de sobreposição) e a mais chamada
  em um uso real, já que o cliente consulta várias datas antes de agendar.
