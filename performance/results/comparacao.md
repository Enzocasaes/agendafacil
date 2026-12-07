| Métrica | Experimento A (10 VUs) | Experimento B (30 VUs) |
|---|---:|---:|
| Tempo médio | 0,37 ms | 0,97 ms |
| Mediana | 0,52 ms | 1,00 ms |
| p(90) | 0,64 ms | 2,00 ms |
| **p(95)** | 1,00 ms | 2,43 ms |
| p(99) | 1,05 ms | 4,01 ms |
| Máximo | 12,05 ms | 128,69 ms |
| Total de requisições | 1341583 | 1461757 |
| **Throughput (RPS)** | 22357,0 req/s | 24359,8 req/s |
| **Taxa de erros (http_req_failed)** | 0,00 % | 0,00 % |
| Checks aprovados | 100,00 % | 100,00 % |

Variação de A para B: tempo médio 162,1 %, p(95) 142,8 %, RPS 9,0 %.
