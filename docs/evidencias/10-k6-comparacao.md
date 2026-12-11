| Métrica | Experimento A (10 VUs) | Experimento B (30 VUs) |
|---|---:|---:|
| Tempo médio | 0,40 ms | 1,01 ms |
| Mediana | 0,52 ms | 1,00 ms |
| p(90) | 1,00 ms | 2,00 ms |
| **p(95)** | 1,00 ms | 2,51 ms |
| p(99) | 1,50 ms | 4,33 ms |
| Máximo | 7,50 ms | 96,25 ms |
| Total de requisições | 1247987 | 1417601 |
| **Throughput (RPS)** | 20797,0 req/s | 23621,8 req/s |
| **Taxa de erros (http_req_failed)** | 0,00 % | 0,00 % |
| Checks aprovados | 100,00 % | 100,00 % |

Variação de A para B: tempo médio 154,9 %, p(95) 150,6 %, RPS 13,6 %.
