# language: pt
@bdd @cancelamento
Funcionalidade: Cancelar agendamento (RF04)
  Como cliente da barbearia
  Quero cancelar um agendamento
  Para liberar o horário quando não puder comparecer

  Contexto:
    Dado que a data e hora atual do sistema é "05/01/2026 07:00"

  @sucesso @RN05 @RN06
  Cenário: Cancelar agendamento e liberar o horário para um novo agendamento
    Dado que existe um agendamento ativo do serviço "Corte" para "06/01/2026" às "14:00"
    E o horário "14:00" do dia "06/01/2026" não deve estar disponível para o serviço "Corte"
    Quando o agendamento é cancelado
    Então a resposta deve ter status 200
    E o agendamento deve estar com status "CANCELADO" e com data de cancelamento registrada
    E o horário "14:00" do dia "06/01/2026" deve estar disponível para o serviço "Corte"
    Quando o cliente "Pedro Alves" com contato "pedro@email.com" agenda o serviço "Corte" para "06/01/2026" às "14:00"
    Então o agendamento é criado com status "ATIVO"
    E devem existir 1 agendamento ativo no dia "06/01/2026"

  @falha @RN05
  Cenário: Impedir cancelamento de agendamento já cancelado
    Dado que existe um agendamento cancelado do serviço "Barba" para "06/01/2026" às "09:00"
    Quando o agendamento é cancelado
    Então a resposta deve ter status 409
    E a mensagem de erro deve conter "já está cancelado"
    E o agendamento deve estar com status "CANCELADO" e com data de cancelamento registrada

  @falha @RN05
  Cenário: Impedir cancelamento de agendamento inexistente
    Quando o agendamento de id 999 é cancelado
    Então a resposta deve ter status 404
    E a mensagem de erro deve ser "Agendamento não encontrado: 999"
