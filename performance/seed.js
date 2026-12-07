// Popula o banco com uma massa de agendamentos ANTES dos experimentos de carga,
// para que o cálculo de disponibilidade não seja trivial (dias com vários horários ocupados).
//
//   k6 run performance/seed.js            (BASE_URL e SEED_DAYS opcionais via -e)
//
// É idempotente: rodar de novo apenas recebe 409 (horário já ocupado) para o que já existe.
// Resultado esperado (60 dias): 800 tentativas -> 700 criados, 90 x 409, 10 x 422, 65 cancelados, 635 ativos.
import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';
import { BASE_URL, SERVICE_IDS, seededDates, slotTimes } from './lib/config.js';

const created = new Counter('agendamentos_criados');
const conflicts = new Counter('agendamentos_conflito');
const cancelled = new Counter('agendamentos_cancelados');

export const options = {
  scenarios: {
    seed: { executor: 'per-vu-iterations', vus: 1, iterations: 1, maxDuration: '5m' },
  },
};

export default function () {
  const headers = { 'Content-Type': 'application/json' };
  const dates = seededDates();
  const times = slotTimes();
  let n = 0;
  const totals = { criados: 0, conflitos: 0, foraExpediente: 0, cancelados: 0 };

  dates.forEach((date, d) => {
    times.forEach((time, i) => {
      // ~2/3 dos horários ocupados, com padrão diferente a cada dia
      if ((i + d) % 3 === 0) return;
      const serviceId = SERVICE_IDS[(i + d) % SERVICE_IDS.length];
      const body = JSON.stringify({
        clientName: `Cliente Carga ${++n}`,
        clientContact: `(11) 9${String(n).padStart(4, '0')}-0000`,
        serviceId,
        startDateTime: `${date}T${time}:00`,
      });
      const res = http.post(`${BASE_URL}/appointments`, body, { headers, tags: { name: 'seed' } });
      if (res.status === 201) {
        created.add(1);
        totals.criados++;
        // ~10% dos agendamentos são cancelados (continuam no banco, mas não ocupam horário)
        if (n % 10 === 0) {
          const c = http.patch(`${BASE_URL}/appointments/${res.json('id')}/cancel`, null, { tags: { name: 'seed' } });
          if (c.status === 200) { cancelled.add(1); totals.cancelados++; }
        }
      } else if (res.status === 409) {
        conflicts.add(1);
        totals.conflitos++; // serviço de 50 min sobrepondo o próximo horário, ou massa já existente
      } else if (res.status === 422) {
        totals.foraExpediente++; // serviço de 50 min às 17:30 terminaria após as 18:00 (RN08)
      }
      check(res, { 'seed: 201, 409 ou 422 (regras de negócio)': (r) => [201, 409, 422].includes(r.status) });
    });
  });
  console.log(`Seed: ${dates.length} dias, ${n} tentativas -> ${totals.criados} criados, `
    + `${totals.conflitos} conflitos (409), ${totals.foraExpediente} fora do expediente (422), `
    + `${totals.cancelados} cancelados, `
    + `${totals.criados - totals.cancelados} ativos`);
}
