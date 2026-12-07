# language: pt
@bdd @consultas
Funcionalidade: Consultar serviços e disponibilidade (RF01 e RF05)
  Como cliente da barbearia
  Quero ver os serviços e os horários livres
  Para escolher quando ser atendido

  Contexto:
    Dado que a data e hora atual do sistema é "05/01/2026 07:00"

  @RF01
  Cenário: Consultar os serviços cadastrados
    Quando consulto os serviços disponíveis
    Então devem ser listados os serviços:
      | nome          | duração | preço |
      | Corte         | 30      | 40.00 |
      | Barba         | 20      | 30.00 |
      | Corte + Barba | 50      | 65.00 |
      | Sobrancelha   | 15      | 20.00 |

  @RF05 @RN08
  Cenário: Dia sem agendamentos oferece horários de 30 em 30 minutos dentro do expediente
    Quando consulto a disponibilidade do serviço "Corte + Barba" para "06/01/2026"
    Então a resposta deve ter status 200
    E o primeiro horário disponível deve ser "08:00" e o último "17:00"

  @RF05 @RN04
  Cenário: Disponibilidade desconta agendamentos ativos considerando a duração do serviço
    # Corte ocupa 10:00-10:30. Um "Corte + Barba" (50 min) às 09:30 terminaria 10:20 e conflitaria.
    Dado que existe um agendamento ativo do serviço "Corte" para "06/01/2026" às "10:00"
    Quando consulto a disponibilidade do serviço "Corte + Barba" para "06/01/2026"
    Então os horários "09:00, 10:30" devem estar disponíveis
    E os horários "09:30, 10:00" não devem estar disponíveis

  @RF05 @RN02
  Cenário: Consultar disponibilidade de serviço inexistente
    Quando consulto a disponibilidade do serviço de id 999 para "06/01/2026"
    Então a resposta deve ter status 404
    E a mensagem de erro deve ser "Serviço não encontrado: 999"
