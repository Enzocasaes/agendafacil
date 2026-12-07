// Teste de desempenho do endpoint GET /appointments/availability (RF05).
//
//   Experimento A:  k6 run -e VUS=10 --summary-export performance/results/experimento-A.json performance/availability.js
//   Experimento B:  k6 run -e VUS=30 --summary-export performance/results/experimento-B.json performance/availability.js
//
// Variáveis: VUS (padrão 10), DURATION (padrão 1m), THINK_TIME em segundos (padrão 0 = carga contínua),
//            BASE_URL (padrão http://localhost:8080), SEED_DAYS (padrão 60, deve bater com o seed).
import http from 'k6/http';
import { check, sleep } from 'k6';
import { BASE_URL, SERVICE_IDS, seededDates } from './lib/config.js';

const VUS = parseInt(__ENV.VUS || '10', 10);
const DURATION = __ENV.DURATION || '1m';
const THINK_TIME = parseFloat(__ENV.THINK_TIME || '0');

export const options = {
  scenarios: {
    availability: { executor: 'constant-vus', vus: VUS, duration: DURATION },
  },
  // Thresholds INFORMATIVOS: aparecem como ✓/✗ no resumo, mas não interrompem o teste.
  // (Os scripts de execução tratam o código de saída 99 do k6 como "threshold violado", não como erro.)
  thresholds: {
    'http_req_duration{name:availability}': [{ threshold: 'p(95)<200', abortOnFail: false }],
    'http_req_failed{name:availability}': [{ threshold: 'rate<0.01', abortOnFail: false }],
    // só para a submétrica aparecer no resumo exportado (contagem/RPS sem a requisição do setup)
    'http_reqs{name:availability}': ['count>0'],
  },
  summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],
};

const DATES = seededDates();

export function setup() {
  // Confere que a massa de dados existe antes de medir
  const res = http.get(`${BASE_URL}/appointments?status=ATIVO&date=${DATES[0]}`, { tags: { name: 'setup' } });
  const count = res.status === 200 ? res.json().length : 0;
  if (count === 0) {
    throw new Error('Massa de dados não encontrada. Rode antes: k6 run performance/seed.js');
  }
  console.log(`Massa OK: ${count} agendamentos ativos em ${DATES[0]}. VUs=${VUS}, duração=${DURATION}`);
}

export default function () {
  const date = DATES[Math.floor(Math.random() * DATES.length)];
  const serviceId = SERVICE_IDS[Math.floor(Math.random() * SERVICE_IDS.length)];

  const res = http.get(`${BASE_URL}/appointments/availability?date=${date}&serviceId=${serviceId}`,
    { tags: { name: 'availability' } });

  check(res, {
    'status 200': (r) => r.status === 200,
    'possui availableSlots': (r) => r.status === 200 && Array.isArray(r.json('availableSlots')),
  });

  if (THINK_TIME > 0) sleep(THINK_TIME);
}
