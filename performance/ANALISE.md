# Análise de Desempenho: `GET /appointments/availability`

> Execução de referência: **07/12/2026, 14h38**, na máquina descrita na seção 2. Se os experimentos forem
> executados novamente (por exemplo, na gravação do vídeo), atualize a seção 3 com `performance/results/comparacao.md`.

## 1. Objetivo

Medir como o endpoint de **verificação de disponibilidade (RF05)** se comporta quando a concorrência
triplica: **Experimento A (10 usuários virtuais)** contra **Experimento B (30 usuários virtuais)**, com o mesmo
endpoint, a mesma massa de dados, a mesma duração e a mesma máquina.

O RF05 foi escolhido porque é a operação de leitura mais cara da API: a cada chamada ela busca o serviço,
consulta os agendamentos ativos do dia e calcula até 20 janelas de horário verificando sobreposição.

## 2. Metodologia

| Item | Configuração |
|---|---|
| Ferramenta | k6 v2.4.0 |
| Script | [`availability.js`](availability.js), executor `constant-vus` |
| Experimento A | 10 VUs constantes por 1 minuto |
| Experimento B | 30 VUs constantes por 1 minuto |
| Requisição | `GET /appointments/availability?date=<dia aleatório da massa>&serviceId=<1..4 aleatório>` |
| Think time | 0 (cada VU dispara a próxima requisição assim que recebe a resposta: **modelo fechado, carga máxima**) |
| Massa de dados | [`seed.js`](seed.js): 60 dias, 800 tentativas → **700 agendamentos criados, 65 cancelados, 635 ativos** (~10,6 por dia); 90 tentativas recusadas com 409 e 10 com 422 pelas próprias regras de negócio |
| Aquecimento | 15 s com 10 VUs antes do Experimento A (não medido), para o JIT da JVM não penalizar só o A |
| Aplicação | Spring Boot 3.5 / Java 21.0.7, profile `perf`: H2 em **modo arquivo** recriado a cada execução, pool Hikari padrão (10 conexões), Tomcat padrão (200 threads) |
| Máquina | AMD Ryzen 5 7600X (6 núcleos / 12 threads), 15,2 GB RAM, Windows 11. **k6 e aplicação na mesma máquina** |
| Thresholds (informativos) | `p(95) < 200 ms` e `http_req_failed < 1 %`. Não interrompem o teste |

Todas as métricas usam apenas as requisições com a tag `name:availability`, então a verificação feita no `setup()` não entra na conta.

## 3. Resultados

| Métrica | Experimento A (10 VUs) | Experimento B (30 VUs) | Variação A → B |
|---|---:|---:|---:|
| **Tempo médio** | 0,40 ms | 1,01 ms | **+155 %** |
| Mediana | 0,52 ms | 1,00 ms | +94 % |
| p(90) | 1,00 ms | 2,00 ms | +100 % |
| **p(95)** | 1,00 ms | 2,51 ms | **+151 %** |
| p(99) | 1,50 ms | 4,33 ms | +188 % |
| Máximo | 7,50 ms | 96,25 ms | +1.184 % |
| Total de requisições | 1.247.987 | 1.417.601 | +14 % |
| **Throughput (RPS)** | 20.797 req/s | 23.622 req/s | **+14 %** |
| **Taxa de erros** | 0,00 % | 0,00 % | sem variação |
| Checks aprovados | 100 % | 100 % | sem variação |
| Thresholds (p95 < 200 ms, erros < 1 %) | ✓ aprovados | ✓ aprovados | |

Arquivos brutos: [`results/experimento-A.json`](results/experimento-A.json), [`results/experimento-B.json`](results/experimento-B.json)
(gerados com `--summary-export`), saídas completas em `results/experimento-*.txt` e tabela gerada automaticamente em
[`results/comparacao.md`](results/comparacao.md).

## 4. Análise

### 4.1 Aumento do tempo de resposta

Triplicar os usuários **aumentou pouco a vazão (+14 %)**, mas **mais que dobrou o tempo de resposta**
(média +155 %, p95 +151 %). Isso indica que o conjunto **aplicação + gerador de carga já estava perto da
saturação com 10 VUs**: os VUs extras do Experimento B quase não geram trabalho novo, eles só entram na fila.
A causa mais provável é a CPU da máquina, compartilhada entre a API e o k6. Como não monitoramos CPU
durante o teste (ver melhoria 8), isso é uma hipótese apoiada nas métricas abaixo, não uma medição direta.

A Lei de Little (`N = X × R`, ou seja, usuários simultâneos = vazão × tempo por iteração) confirma isso:

- A: 10 VUs ÷ 20.797 req/s ≈ **0,48 ms** por iteração (o k6 mediu 0,47 ms)
- B: 30 VUs ÷ 23.622 req/s ≈ **1,27 ms** por iteração (o k6 mediu 1,25 ms)

Com a vazão praticamente fixa, o tempo cresce quase na mesma proporção do número de usuários.

**Parte da piora está no próprio k6, não na API.** A diferença entre a duração da iteração e a duração da
requisição é o tempo gasto pelo gerador de carga (montar a URL, validar o JSON nos `check`s, agendar o VU):

| | Iteração (avg) | Requisição (avg) | Custo do k6 por iteração |
|---|---:|---:|---:|
| A (10 VUs) | 0,47 ms | 0,40 ms | ~0,08 ms |
| B (30 VUs) | 1,25 ms | 1,01 ms | ~0,24 ms (**3×**) |

O custo do lado do cliente triplicou, e o `http_req_blocked` (tempo que a requisição espera no k6 antes de sair)
chegou a 48 ms em B, contra 7 ms em A. Isso reforça a limitação 1 (seção 5): com k6 e API na mesma máquina,
não dá para atribuir toda a saturação à aplicação.

**Cuidado ao ler a variação do p95.** Pela resolução do relógio no Windows (limitação 4), os tempos aparecem
em degraus de ~0,5 ms: no Experimento A, p90 = 1,00 ms, p95 = 1,00 ms e mediana = 0,52 ms. O "+151 % no p95"
corresponde a passar de "até 1 ms" para "até 2,5 ms". A tendência é real, mas a porcentagem exata não deve ser
interpretada com precisão. A média, calculada sobre mais de um milhão de amostras, é o indicador mais confiável aqui.
O efeito é ainda mais forte na **cauda**: p99 +188 % e máximo de 7,5 ms → 96 ms (o máximo é uma única
requisição e deve ser lido como um pico isolado, não como tendência). Com mais threads disputando
CPU, aparecem picos por troca de contexto, pausas do garbage collector e espera por conexão
(30 requisições concorrentes contra um pool de **10 conexões**).

### 4.2 Erros

**Nenhum erro nos dois experimentos** (0 de ~2,7 milhões de requisições). Mesmo saturada, a aplicação não
rejeitou requisições nem estourou o timeout de leitura de 3 s (`agendafacil.read-timeout-ms`). Ela respondeu
mais devagar, mas de forma correta. Os dois thresholds informativos foram aprovados com folga
(p95 de 2,51 ms contra limite de 200 ms).

### 4.3 Conclusão

Para o volume de uma barbearia, o desempenho é mais do que suficiente: mesmo no Experimento B, 95 % das respostas
saem em cerca de 2,5 ms. O que os experimentos mostram é o **padrão de saturação**: a partir de certo ponto,
mais concorrência não traz mais vazão, só mais latência, principalmente na cauda (p99 e máximo).

## 5. Limitações observadas (ameaças à validade)

1. **k6 e aplicação na mesma máquina.** A cerca de 20 mil req/s, o próprio k6 consome boa parte da CPU, e parte da
   saturação pode vir do gerador de carga, não da API. O ideal é rodar o k6 em outra máquina.
2. **H2 embutido na mesma JVM.** Não existe latência de rede até o banco, e a base cabe inteira em memória/cache.
   Um banco real (PostgreSQL em outro servidor) teria tempos bem maiores e outro gargalo, provavelmente o pool de conexões.
3. **Massa pequena.** Com 635 agendamentos ativos, a consulta sem índice ainda é barata. O custo cresce com o volume
   (ver melhoria 1). Para testar volumes maiores, use `-e SEED_DAYS=365` no seed e no teste.
4. **Resolução do relógio no Windows.** Valores abaixo de 1 ms aparecem "quantizados" (min = 0 s, mediana de exatamente
   1,00 ms em B). Os valores sub-milissegundo devem ser lidos como ordem de grandeza.
5. **Sem think time.** Usuários reais não disparam requisições sem pausa. O teste mede a capacidade máxima, não um
   cenário de uso real. Para simular usuários, use `-e THINK_TIME=1`.
6. **Uma única execução de 1 minuto por experimento.** Não há repetição para medir variância. O recomendado é rodar
   3 vezes e usar a mediana.
7. **Ordem dos experimentos.** B sempre roda depois de A (com a JVM mais "quente"). O aquecimento de 15 s reduz, mas
   não elimina, esse efeito.

## 6. Propostas de melhoria

As melhorias 1, 2, 4, 6, 7 e 8 vêm diretamente do que foi observado no endpoint testado. As melhorias 3 e 5
são recomendações gerais para a API, que não foram medidas nestes experimentos.

| # | Melhoria | Problema que resolve | Impacto esperado |
|---|---|---|---|
| 1 | **Índice** em `appointments(status, start_date_time)` (e/ou `(start_date_time, end_date_time)`) | Hoje a busca de agendamentos do dia faz varredura completa da tabela: custo O(n) no total de agendamentos já feitos | Busca O(log n); essencial quando a base crescer (meses ou anos de histórico) |
| 2 | **Cache dos serviços** (Spring Cache + Caffeine) em `findById`/`findAll` | O catálogo quase nunca muda, mas é lido do banco em toda chamada de disponibilidade e de `/services` | Uma consulta a menos por requisição; menos uso do pool de conexões |
| 3 | **Paginação** em `GET /appointments` (`Pageable`, `?page=&size=`) | A listagem devolve todos os registros: o tempo e o tamanho da resposta crescem sem limite | Resposta de tamanho constante |
| 4 | **Ajuste do pool de conexões** (Hikari `maximum-pool-size`) junto com as threads do Tomcat | 30+ requisições simultâneas disputam 10 conexões, o que gera espera e piora a cauda (p99/máximo) | Menos espera por conexão. O tamanho deve ser medido, não "quanto maior melhor" |
| 5 | **Banco real (PostgreSQL)** em vez de H2 | H2 não é indicado para produção, e os números atuais não representam o custo real de I/O e rede | Medições realistas, além de concorrência e durabilidade adequadas |
| 6 | **Cache da disponibilidade por (data, serviço)**, invalidado ao criar ou cancelar | Muitos clientes consultando o mesmo dia recalculam o mesmo resultado | Leituras repetidas viram acesso a memória |
| 7 | **Gerador de carga separado** e **repetição** dos experimentos (3×) | Limitações 1 e 6 | Resultados mais confiáveis para comparar |
| 8 | **Monitoramento** (Actuator + Micrometer/Prometheus) durante o teste | Hoje só vemos o lado do cliente (k6) | Correlacionar latência com CPU, GC e uso do pool |

## 7. Como reproduzir

```bash
./scripts/run-performance.sh                 # Linux/macOS/Git Bash
scripts\run-performance.bat                  # Windows (chama o .ps1)
.\scripts\run-performance.ps1 -Duration 1m   # Windows PowerShell
```

Ou manualmente, com a aplicação rodando em `localhost:8080`:

```bash
k6 run performance/seed.js
k6 run -e VUS=10 --summary-export performance/results/experimento-A.json performance/availability.js
k6 run -e VUS=30 --summary-export performance/results/experimento-B.json performance/availability.js
k6 run -q performance/compare.js             # gera performance/results/comparacao.md
```