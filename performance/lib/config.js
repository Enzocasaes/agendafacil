// Configuração compartilhada pelos scripts k6.
export const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

// Massa de dados: SEED_DAYS dias a partir de "amanhã + 1" (evita a borda do dia atual).
export const SEED_DAYS = parseInt(__ENV.SEED_DAYS || '60', 10);
export const FIRST_DAY_OFFSET = 2;

export const SERVICE_IDS = [1, 2, 3, 4];

/** Datas (yyyy-MM-dd) usadas na massa de dados, calculadas a partir da data local. */
export function seededDates() {
  const dates = [];
  const today = new Date();
  for (let i = 0; i < SEED_DAYS; i++) {
    const d = new Date(today.getFullYear(), today.getMonth(), today.getDate() + FIRST_DAY_OFFSET + i);
    const mm = String(d.getMonth() + 1).padStart(2, '0');
    const dd = String(d.getDate()).padStart(2, '0');
    dates.push(`${d.getFullYear()}-${mm}-${dd}`);
  }
  return dates;
}

/** Horários de início de 30 em 30 min entre 08:00 e 17:30. */
export function slotTimes() {
  const times = [];
  for (let m = 8 * 60; m <= 17 * 60 + 30; m += 30) {
    times.push(`${String(Math.floor(m / 60)).padStart(2, '0')}:${String(m % 60).padStart(2, '0')}`);
  }
  return times;
}
