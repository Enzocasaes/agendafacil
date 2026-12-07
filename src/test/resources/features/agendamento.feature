# language: pt
@bdd @agendamento
Funcionalidade: Realizar agendamento (RF02)
  Como cliente da barbearia
  Quero agendar um serviço em um horário livre
  Para garantir meu atendimento sem conflito com outros clientes

  Contexto:
    Dado que a data e hora atual do sistema é "05/01/2026 07:00"

  @sucesso @RF02
  Cenário: Agendamento realizado com sucesso
    Quando o cliente "João Silva" com contato "(11) 99999-0000" agenda o serviço "Corte" para "06/01/2026" às "10:00"
    Então o agendamento é criado com status "ATIVO"
    E o horário de término do agendamento é "10:30"
    E o horário "10:00" do dia "06/01/2026" não deve estar disponível para o serviço "Corte"
    E devem existir 1 agendamento ativo no dia "06/01/2026"

  @falha @RN04
  Cenário: Impedir agendamento em horário ocupado, considerando a duração do serviço
    # "Corte + Barba" dura 50 min: ocupa de 10:00 até 10:50
    Dado que existe um agendamento ativo do serviço "Corte + Barba" para "06/01/2026" às "10:00"
    Quando o cliente "Maria Souza" com contato "maria@email.com" agenda o serviço "Corte" para "06/01/2026" às "10:30"
    Então a resposta deve ter status 409
    E a mensagem de erro deve ser "Horário indisponível"
    E a resposta de erro segue o formato padrão da API
    E devem existir 1 agendamento ativo no dia "06/01/2026"

  @sucesso @RN04
  Cenário: Horário que começa exatamente no término de outro agendamento é permitido
    # Intervalos semiabertos [início, fim): 10:00-10:50 não conflita com 10:50-11:10
    Dado que existe um agendamento ativo do serviço "Corte + Barba" para "06/01/2026" às "10:00"
    Quando o cliente "Carlos Lima" com contato "(11) 97777-6666" agenda o serviço "Barba" para "06/01/2026" às "10:50"
    Então o agendamento é criado com status "ATIVO"
    E devem existir 2 agendamentos ativos no dia "06/01/2026"

  @falha @RN03
  Cenário: Impedir agendamento em data passada
    Quando o cliente "João Silva" com contato "(11) 99999-0000" agenda o serviço "Corte" para "02/01/2026" às "10:00"
    Então a resposta deve ter status 422
    E a mensagem de erro deve ser "Não é permitido agendar em data/hora passada"
    E nenhum agendamento deve ter sido gravado

  @falha @RN02
  Cenário: Agendar serviço inexistente
    Quando o cliente "João Silva" com contato "(11) 99999-0000" agenda o serviço de id 999 para "06/01/2026" às "10:00"
    Então a resposta deve ter status 404
    E a mensagem de erro deve ser "Serviço não encontrado: 999"
    E nenhum agendamento deve ter sido gravado

  @falha @RN01
  Esquema do Cenário: Campos obrigatórios do cliente não podem ser vazios
    Quando o cliente "<nome>" com contato "<contato>" agenda o serviço "Corte" para "06/01/2026" às "10:00"
    Então a resposta deve ter status 400
    E a mensagem de erro deve conter "<mensagem>"
    E nenhum agendamento deve ter sido gravado

    # [vazio] = texto vazio; [espaços] = apenas espaços em branco
    Exemplos:
      | nome       | contato         | mensagem                           |
      | [vazio]    | (11) 99999-0000 | O nome do cliente é obrigatório    |
      | [espaços]  | (11) 99999-0000 | O nome do cliente é obrigatório    |
      | João Silva | [vazio]         | O contato do cliente é obrigatório |
      | João Silva | [espaços]       | O contato do cliente é obrigatório |
      | [vazio]    | [vazio]         | O nome do cliente é obrigatório    |

  @falha @RN08
  Esquema do Cenário: Impedir agendamento fora do horário de funcionamento (08:00 às 18:00)
    Quando o cliente "João Silva" com contato "(11) 99999-0000" agenda o serviço "<serviço>" para "06/01/2026" às "<início>"
    Então a resposta deve ter status 422
    E a mensagem de erro deve conter "horário de funcionamento"

    Exemplos:
      | serviço       | início | motivo                            |
      | Corte         | 07:30  | começa antes da abertura          |
      | Corte + Barba | 17:30  | termina 18:20, após o fechamento  |
      | Sobrancelha   | 18:00  | começa no horário de fechamento   |
