# Roteiro do vídeo: AgendaFácil

**Duração alvo:** 12 a 14 minutos · **Formato:** gravação de tela com narração.

## Ambiente pronto para gravação

Os scripts abaixo deixam a demonstração reproduzível no Windows. O k6 roda pela imagem oficial no Docker; não é
necessário instalá-lo globalmente. A aplicação usa o profile `video`, com banco separado e recriado a cada início.

### 1. Preparação única antes de gravar

Abra o PowerShell na raiz do repositório e execute:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\prepare-video.ps1
```

Esse comando confere Java 21, OBS e Docker; prepara o k6; executa os 61 testes; copia as evidências para
`docs/evidencias`; e empacota a aplicação.

### 2. Início da demonstração

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\start-video-demo.ps1
```

O Swagger e o relatório Cucumber serão abertos automaticamente. A API roda em segundo plano em
`http://localhost:8080`, com logs em `target/video-demo/`.

### 3. Desempenho durante a gravação

Para não deixar o vídeo parado por mais de dois minutos, demonstre versões de 10 segundos dos mesmos experimentos:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\run-video-performance.ps1
```

Depois, mostre os resultados oficiais de 1 minuto em `performance/results/comparacao.md`. Para executar novamente
os experimentos oficiais, use `-Duration 1m`.

### 4. Encerramento

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\stop-video-demo.ps1
```

## Configuração recomendada do OBS

- Execute `C:\Program Files\obs-studio\bin\64bit\obs64.exe`.
- Em **Configurações → Vídeo**, use resolução de saída `1920x1080` e `30 FPS`.
- Em **Configurações → Saída → Gravação**, escolha formato `MKV`. Depois use **Arquivo → Remuxar gravações** para MP4.
- Crie uma cena chamada `AgendaFácil` com **Captura de tela** e **Captura de entrada de áudio**.
- Verifique se o medidor do microfone chega à faixa amarela sem atingir o vermelho.
- Oculte notificações do Windows e feche abas com dados pessoais.
- Aumente o zoom do navegador e do editor para aproximadamente 150%.
- Faça uma gravação de teste de 20 segundos e confirme imagem, voz e tamanho do texto antes da gravação final.

## Ordem prática de gravação

Grave em blocos separados; isso facilita cortes e evita refazer tudo:

1. Abertura e escopo, mostrando o README.
2. Swagger: serviços, POST 201, conflito 409, disponibilidade e cancelamento.
3. BDD: feature, step Java, execução e relatório HTML.
4. Fault Injection: código dos pontos de falha, execução e relatório salvo.
5. Desempenho: script, demonstração curta e tabela dos experimentos oficiais.
6. Conclusão e aprendizados.

Use as falas detalhadas abaixo como guia. Não é necessário lê-las literalmente.

Cada bloco traz **o que mostrar na tela**, **o que fazer** e **o que falar**. As falas são uma sugestão: leiam antes
para soar natural, não precisam ser decoradas palavra por palavra. Se a equipe tiver mais de uma pessoa, a coluna
"Quem" sugere uma divisão. Troquem os nomes como preferirem.

| # | Bloco | Tempo | Quem |
|---|---|---|---|
| 0 | Abertura | 0:45 | Pessoa 1 |
| 1 | O sistema e as regras | 2:30 | Pessoa 1 |
| 2 | BDD com Cucumber | 3:00 | Pessoa 2 |
| 3 | Fault Injection | 3:00 | Pessoa 3 |
| 4 | Teste de desempenho com k6 | 2:30 | Pessoa 4 |
| 5 | Integração contínua (bônus) | 0:45 | Pessoa 4 |
| 6 | Conclusão | 1:00 | Pessoa 1 |

---

## Checklist antes de gravar

- [ ] Terminal com **fonte grande** (zoom de 140 % a 160 %) e tema claro, se possível.
- [ ] No Windows, rode `chcp 65001` no terminal para os acentos aparecerem certos.
- [ ] Rode `scripts\prepare-video.ps1` antes; o profile `video` já começa com banco isolado e limpo.
- [ ] Confirme que `docs/evidencias/04-mvn-test-resumo.md` mostra 61 testes aprovados.
- [ ] Deixe abertos no VS Code/IntelliJ, em abas: `agendamento.feature`, `cancelamento.feature`, `AgendaFacilSteps.java`,
      `CancelAppointmentFaultTest.java`, `ReadLatencyFaultTest.java`, `TimeLimiter.java`, `availability.js`, `performance/ANALISE.md`.
- [ ] Se o bloco 4 não for rodar ao vivo, tenha prints ou um trecho gravado da execução completa (`scripts\run-performance.bat` leva ~3 min).
- [ ] Feche notificações (e-mail, WhatsApp, Teams).
- [ ] Use uma data futura fixa nas demonstrações. Este roteiro usa **10/01/2030**.

---

## Bloco 0: Abertura (0:45)

**Tela:** README do repositório no GitHub (https://github.com/Enzocasaes/agendafacil), com o selo de CI verde.

> "Olá! Neste vídeo vamos apresentar o trabalho final da disciplina de Teste de Software. Nós desenvolvemos o
> **AgendaFácil**, uma API REST de agendamento para uma barbearia.
>
> O objetivo do trabalho não era construir um sistema complexo, e sim usar um sistema simples para aplicar três
> técnicas de teste: **BDD** com Cucumber, **injeção de falhas**, ou Fault Injection, e **teste de desempenho** com k6.
>
> A apresentação segue esta ordem: primeiro o sistema, depois cada uma das três técnicas e, no fim, o que aprendemos."

---

## Bloco 1: O sistema e as regras (2:30)

### 1.1 Stack e escopo (0:40)

**Tela:** seção "Funcionalidades" do README.

> "A API foi feita em **Java 21 com Spring Boot**, banco **H2** e documentação no **Swagger**. Não tem tela,
> login nem pagamento: deixamos isso de fora de propósito, para focar nos testes.
>
> São cinco requisitos funcionais, que formam o ciclo completo de um agendamento: **consultar os serviços**,
> **ver os horários livres**, **agendar**, **consultar** e **cancelar**.
>
> E oito regras de negócio. As principais: não pode agendar no passado, não pode haver dois agendamentos
> no mesmo horário **considerando a duração do serviço**, um agendamento cancelado libera o horário, e a barbearia
> funciona das **8h às 18h**."

### 1.2 Demonstração no Swagger (1:50)

**Fazer:** executar `scripts\start-video-demo.ps1` antes da gravação → abrir http://localhost:8080/swagger-ui.html

**Passo 1: `GET /services`**, Try it out → Execute.

> "Aqui estão os quatro serviços cadastrados automaticamente. Reparem na duração: o **Corte + Barba leva 50 minutos**.
> Isso vai ser importante já já."

**Passo 2: `POST /appointments`** com:

```json
{ "clientName": "João Silva", "clientContact": "(11) 99999-0000", "serviceId": 3, "startDateTime": "2030-01-10T10:00:00" }
```

> "Vou agendar um Corte + Barba às 10h. Voltou **201**, com status ATIVO, e o sistema calculou o horário de
> término: **10h50**."

**Passo 3:** mesmo POST, trocando para `"serviceId": 1` e `"startDateTime": "2030-01-10T10:30:00"`.

> "Agora outro cliente tenta um Corte às 10h30. O horário 10h30 em si não foi agendado por ninguém, mas o combo
> anterior vai até 10h50, então há sobreposição. A API responde **409, 'Horário indisponível'**. É a regra RN04
> considerando a duração.
>
> Reparem também no formato do erro: todo erro da API tem timestamp, status, mensagem e caminho, e **nunca
> devolve stack trace** para o cliente."

**Passo 4: `GET /appointments/availability`** com `date=2030-01-10`, `serviceId=1`.

> "Na consulta de disponibilidade, de 30 em 30 minutos, os horários 10h e 10h30 não aparecem, mas o 11h aparece."

**Passo 5: `PATCH /appointments/1/cancel`** e, em seguida, repetir a disponibilidade.

> "Cancelando o agendamento: status CANCELADO e data do cancelamento registrada. Consultando de novo, o
> 10h e o 10h30 voltaram. **Cancelado não conta como conflito.**"

---

## Bloco 2: BDD com Cucumber (3:00)

### 2.1 O conceito e a feature (1:15)

**Tela:** `src/test/resources/features/agendamento.feature`

> "A primeira técnica é o **BDD**, desenvolvimento orientado a comportamento. A ideia é escrever os testes na
> linguagem do negócio, num formato que qualquer pessoa entende: **Dado**, **Quando**, **Então**.
>
> Escrevemos tudo em português. Este é o cenário de conflito de horário: *Dado que existe um agendamento ativo de
> Corte + Barba às 10h; Quando a Maria agenda um Corte às 10h30; Então a resposta deve ter status 409 e a mensagem
> 'Horário indisponível'.*
>
> Isso é ao mesmo tempo **especificação** e **teste automatizado**. Se alguém mudar a regra no código, este texto
> quebra."

**Rolar até o Esquema do Cenário de RN01.**

> "Aqui usamos um **Esquema do Cenário com Exemplos**: o mesmo cenário roda cinco vezes, uma para cada linha da
> tabela, testando nome vazio, nome só com espaços, contato vazio e assim por diante. Um detalhe: o Gherkin apaga
> os espaços das células, então criamos os marcadores `[vazio]` e `[espaços]` para deixar o caso explícito."

### 2.2 Como funciona por baixo (0:30)

**Tela:** `AgendaFacilSteps.java`, mostrando um método `@Quando` e o `@Before`.

> "Cada frase está ligada a um método Java. Um ponto importante: os passos chamam a **API de verdade, por HTTP**, com
> o RestAssured. A aplicação sobe inteira numa porta aleatória, e o banco é limpo antes de cada cenário. Também
> **congelamos o relógio** em 5 de janeiro de 2026, então 'amanhã' e 'data passada' dão sempre o mesmo resultado."

### 2.3 Rodando (1:15)

**Fazer:**

```bash
.\mvnw.cmd test "-Dtest=RunCucumberTest"
```

> "Rodando só os testes de BDD… são **20 cenários**, cobrindo sucesso, conflito, data passada, serviço inexistente,
> cancelamento que libera horário, cancelamento duplicado e horário de funcionamento. Todos passando."

**Abrir** `docs/evidencias/05-cucumber-report.html` no navegador e expandir um cenário.

> "O Cucumber gera este relatório em HTML, com cada passo marcado em verde. Também dá para rodar só uma regra pelas
> tags, por exemplo só a RN04:"

```bash
.\mvnw.cmd test "-Dtest=RunCucumberTest" "-Dcucumber.filter.tags=@RN04"
```

---

## Bloco 3: Fault Injection (3:00)

### 3.1 O conceito (0:30)

**Tela:** `docs/fault-injection.md`, tabela de resumo.

> "A segunda técnica é a **injeção de falhas**. Em vez de testar se o sistema funciona quando tudo dá certo,
> **provocamos falhas de propósito**: o banco caindo, o banco ficando lento. E verificamos duas coisas: a
> **resposta** ao usuário e, principalmente, se os **dados continuam consistentes** depois da falha."

### 3.2 Como injetamos (1:00)

**Tela:** `CancelAppointmentFaultTest.java`, método `failureAfterUpdateIsRolledBack`.

> "Usamos o Mockito com **`@MockitoSpyBean`**. O repositório continua funcionando de verdade, e em cada teste
> escolhemos **um método** para falhar.
>
> Este é o caso mais interessante: o cancelamento. Deixamos o UPDATE **chegar ao banco**, o status vira
> CANCELADO lá dentro, e **logo depois** simulamos a conexão caindo antes do commit.
>
> E aqui estão as verificações: a resposta tem que ser **503** com mensagem amigável; o agendamento tem que
> **continuar ATIVO**, conferido direto no banco e pela API; o horário tem que **continuar ocupado**; e um novo
> agendamento no mesmo horário ainda tem que receber 409. Ou seja, a transação foi **desfeita por inteiro**, sem dado pela metade."

### 3.3 Latência e timeout (0:45)

**Tela:** `ReadLatencyFaultTest.java` (o `Thread.sleep(5000)`) e depois `TimeLimiter.java`.

> "O terceiro cenário é o banco **lento**: injetamos uma espera de 5 segundos na consulta de disponibilidade.
> Sem proteção, o cliente ficaria esperando os 5 segundos e as threads do servidor ficariam presas.
>
> Para resolver, implementamos um **timeout de verdade**: a consulta roda numa virtual thread do Java 21 e, se
> passar do limite, é cancelada e a API responde 503. O teste confirma que a resposta chega em **cerca de 1 segundo**,
> e não em 5, e que **10 requisições simultâneas** também não travam o servidor."

### 3.4 Rodando e a prova (0:45)

**Fazer:**

```bash
.\mvnw.cmd test "-Dgroups=fault-injection"
```

> "São 9 testes cobrindo os três cenários: falha ao gravar o agendamento, falha ao gravar o cancelamento e latência.
> Todos passando. Nos logs dá para ver os timeouts sendo registrados, enquanto o cliente recebe só a mensagem amigável."

**(Opcional, se der tempo, causa um bom impacto)** Comentar o `@Transactional` do método `cancel` em
`AppointmentService.java` e rodar de novo.

```bash
.\mvnw.cmd test "-Dtest=CancelAppointmentFaultTest"
```

> "E como saber se esses testes realmente pegam defeitos? Fizemos um teste: **removemos o `@Transactional`** do
> cancelamento. Vejam: os dois testes **quebram**. Olhem a mensagem: *esperava ATIVO, mas estava CANCELADO*. O
> cliente recebeu erro 503, mas o banco ficou com o agendamento cancelado. É exatamente o dado inconsistente
> que o teste existe para pegar. Ou seja, os testes não passam por acaso."

*(Desfazer a alteração depois: descomentar a linha ou rodar `git checkout -- src/main/java/com/agendafacil/service/AppointmentService.java`.)*

---

## Bloco 4: Teste de desempenho com k6 (2:30)

### 4.1 Como o teste foi montado (0:50)

**Tela:** `performance/availability.js` e depois `performance/seed.js`.

> "A terceira técnica é o **teste de desempenho** com o k6. Escolhemos o endpoint de **disponibilidade**, porque é a
> consulta mais pesada e a mais chamada: o cliente olha várias datas antes de agendar.
>
> Antes de medir, um script de **seed** popula o banco com **60 dias de agendamentos**, cerca de 635 ativos, para
> o cálculo não ficar trivial.
>
> Fizemos dois experimentos com o **mesmo script**, mudando só o número de usuários virtuais: **A com 10 usuários** e
> **B com 30**, por um minuto cada. Antes, um aquecimento de 15 segundos para o Java 'esquentar' e não prejudicar só o A."

### 4.2 Execução (0:20)

**Tela:** execução ao vivo do `scripts\run-video-performance.ps1`, que usa 10 segundos por experimento.

> "Este script faz tudo sozinho: sobe a aplicação, popula o banco, aquece, roda A, roda B e gera a tabela comparativa."

### 4.3 Resultados e análise (1:20)

**Tela:** tabela da seção 3 de `performance/ANALISE.md`.

> "Os resultados: com 10 usuários, o tempo médio foi de **0,4 milissegundo**; com 30, **1 milissegundo**. O p95, que é o
> tempo em que 95 % das requisições respondem, foi de **1 para 2,5 milissegundos**. **Zero erros** nos dois.
>
> O dado mais interessante é este: **triplicamos os usuários e a vazão subiu só 14 %**, de cerca de 20,8 mil para
> 23,6 mil requisições por segundo, enquanto o tempo de resposta **mais que dobrou**. Isso indica **saturação**: o
> conjunto já estava perto do limite com 10 usuários, e os outros 20 basicamente entraram na fila. A Lei de Little
> confirma: usuários divididos pela vazão dá exatamente o tempo de cada requisição. A causa provável é a CPU dividida
> entre a API e o k6, mas isso é uma **hipótese**, porque não monitoramos a CPU durante o teste.
>
> Também temos que ser honestos sobre as **limitações**: o k6 e a aplicação rodaram na mesma máquina; o H2 roda dentro
> da própria aplicação, sem latência de rede; a massa de dados é pequena; e fizemos uma execução por experimento.
>
> Como **melhorias**, propomos: um **índice** na tabela de agendamentos, porque hoje a busca percorre a tabela inteira;
> **cache** do catálogo de serviços; **paginação** na listagem; ajuste do **pool de conexões**; e trocar o H2 por um
> **banco real**, como o PostgreSQL."

---

## Bloco 5: Integração contínua (bônus) (0:45)

**Tela:** aba **Actions** do GitHub, abrindo uma execução verde e mostrando o resumo e os artefatos.

> "Por fim, configuramos o **GitHub Actions**: a cada push, os 61 testes rodam automaticamente, e o relatório do
> Cucumber fica disponível para download.
>
> E isso nos rendeu um aprendizado real: um teste que passava na nossa máquina **falhou no servidor do GitHub**. O
> teste das 10 requisições simultâneas usava um pool de threads que depende do número de núcleos do processador.
> Na máquina do GitHub, com menos núcleos, as requisições saíam em lotes e estouravam o tempo limite. O defeito era
> no próprio **teste**, não na aplicação, e só apareceu porque rodamos num ambiente diferente."

---

## Bloco 6: Conclusão (1:00)

**Tela:** README no GitHub ou um slide com os três números: **20 cenários BDD · 9 testes de falha · 2 experimentos de carga**.

> "Para fechar, o que cada técnica nos mostrou:
>
> O **BDD** transformou as regras de negócio em **especificação executável**: o mesmo texto que descreve a regra
> garante que ela funciona.
>
> O **Fault Injection** mostrou que não basta o sistema funcionar quando tudo dá certo: provamos que uma falha no
> meio da operação **não deixa dados pela metade**, e que um banco lento **não trava** a aplicação.
>
> E o **teste de desempenho** mostrou **onde o sistema satura** e quais melhorias fariam diferença.
>
> No total são 61 testes automatizados, rodando a cada alteração. Todo o código e a documentação estão no GitHub.
> Obrigado!"

---

## Dicas de gravação

- Gravem **um bloco por vez** e juntem depois. Assim, errar não obriga a refazer tudo.
- Comandos longos (BDD ~20 s, fault injection ~20 s, k6 ~3 min): acelerem a espera na edição ou cortem.
- Ao mostrar código, **destaquem** (selecionem) a linha que está sendo explicada.
- Se algo der errado ao vivo, não tem problema: um 409 ou 503 inesperado também pode virar demonstração.
- Os números do bloco 4 devem bater com a **execução final** de vocês. Se rodarem de novo, atualizem as falas.
