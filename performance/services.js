// (Opcional) Teste de desempenho do endpoint GET /services (RF01).
//   k6 run -e VUS=10 --summary-export performance/results/services-10vus.json performance/services.js
import http from 'k6/http';
import { check, sleep } from 'k6';
import { BASE_URL } from './lib/config.js';

const VUS = parseInt(__ENV.VUS || '10', 10);
const THINK_TIME = parseFloat(__ENV.THINK_TIME || '0');

export const options = {
  scenarios: { services: { executor: 'constant-vus', vus: VUS, duration: __ENV.DURATION || '1m' } },
  thresholds: {
    'http_req_duration{name:services}': [{ threshold: 'p(95)<200', abortOnFail: false }],
    'http_req_failed{name:services}': [{ threshold: 'rate<0.01', abortOnFail: false }],
  },
  summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],
};

export default function () {
  const res = http.get(`${BASE_URL}/services`, { tags: { name: 'services' } });
  check(res, { 'status 200': (r) => r.status === 200, '4 serviços': (r) => r.status === 200 && r.json().length === 4 });
  if (THINK_TIME > 0) sleep(THINK_TIME);
}
