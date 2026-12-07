// Gera a tabela comparativa dos experimentos A e B a partir dos JSON exportados pelo k6.
// Não faz requisições HTTP: só lê os arquivos e grava performance/results/comparacao.md.
//
//   k6 run -q performance/compare.js
const read = (name) => {
  try { return JSON.parse(open(`./results/${name}.json`)); } catch (e) { return null; }
};
const experiments = [
  { id: 'A', vus: 10, data: read('experimento-A') },
  { id: 'B', vus: 30, data: read('experimento-B') },
];

export const options = { vus: 1, iterations: 1, summaryTrendStats: [] };
export default function () {}

const fmt = (v, digits = 2) => (v === undefined || v === null ? 'n/d' : Number(v).toFixed(digits).replace('.', ','));
const metric = (data, name) => (data && data.metrics ? data.metrics[name] || {} : {});

function row(exp) {
  const d = exp.data;
  const dur = metric(d, 'http_req_duration{name:availability}');
  const reqs = metric(d, 'http_reqs{name:availability}');
  const failed = metric(d, 'http_req_failed{name:availability}');
  const checks = metric(d, 'checks');
  const seconds = d && d.state ? d.state.testRunDurationMs / 1000 : null;
  const rps = reqs.count && seconds ? reqs.count / seconds : reqs.rate;
  return {
    exp, avg: dur.avg, med: dur.med, p90: dur['p(90)'], p95: dur['p(95)'], p99: dur['p(99)'], max: dur.max,
    count: reqs.count, rps, errors: failed.value !== undefined ? failed.value * 100 : undefined,
    checks: checks.value !== undefined ? checks.value * 100 : undefined,
  };
}

export function handleSummary() {
  const rows = experiments.filter((e) => e.data).map(row);
  let md = '| Métrica | ' + rows.map((r) => `Experimento ${r.exp.id} (${r.exp.vus} VUs)`).join(' | ') + ' |\n';
  md += '|---|' + rows.map(() => '---:').join('|') + '|\n';
  const line = (label, key, unit = '', digits = 2) =>
    `| ${label} | ` + rows.map((r) => `${fmt(r[key], digits)}${unit}`).join(' | ') + ' |\n';
  md += line('Tempo médio', 'avg', ' ms');
  md += line('Mediana', 'med', ' ms');
  md += line('p(90)', 'p90', ' ms');
  md += line('**p(95)**', 'p95', ' ms');
  md += line('p(99)', 'p99', ' ms');
  md += line('Máximo', 'max', ' ms');
  md += line('Total de requisições', 'count', '', 0);
  md += line('**Throughput (RPS)**', 'rps', ' req/s', 1);
  md += line('**Taxa de erros (http_req_failed)**', 'errors', ' %');
  md += line('Checks aprovados', 'checks', ' %');
  if (rows.length === 2 && rows[0].avg && rows[1].avg) {
    const pct = (a, b) => fmt(((b - a) / a) * 100, 1) + ' %';
    md += `\nVariação de A para B: tempo médio ${pct(rows[0].avg, rows[1].avg)}, `
      + `p(95) ${pct(rows[0].p95, rows[1].p95)}, RPS ${pct(rows[0].rps, rows[1].rps)}.\n`;
  }
  return { stdout: '\n' + md + '\n', 'performance/results/comparacao.md': md };
}
