#!/usr/bin/env bash
# Sobe a aplicação (profile perf), popula a massa de dados e roda os experimentos A (10 VUs) e B (30 VUs).
# Resultados em performance/results/.
#
# Uso:   ./scripts/run-performance.sh
# Vars:  PORT (8080), DURATION (1m), THINK_TIME (0), K6_BIN (k6), JAVA_HOME
set -euo pipefail
cd "$(dirname "$0")/.."

PORT="${PORT:-8080}"
BASE_URL="http://localhost:${PORT}"
DURATION="${DURATION:-1m}"
THINK_TIME="${THINK_TIME:-0}"
K6="${K6_BIN:-k6}"
JAVA="java"; [ -n "${JAVA_HOME:-}" ] && JAVA="${JAVA_HOME}/bin/java"
RESULTS="performance/results"

command -v "$K6" >/dev/null 2>&1 || [ -x "$K6" ] || { echo "k6 não encontrado. Instale (https://grafana.com/docs/k6/latest/set-up/install-k6/) ou defina K6_BIN."; exit 1; }
if curl -s "${BASE_URL}/actuator/health" >/dev/null 2>&1; then
  echo "Já existe algo respondendo em ${BASE_URL}. Pare a aplicação ou use PORT=xxxx."; exit 1
fi

echo "==> Empacotando a aplicação"
./mvnw -q -DskipTests package

mkdir -p "$RESULTS" data/perf
echo "==> Subindo a aplicação (profile perf) em ${BASE_URL}"
"$JAVA" -jar target/agendafacil.jar --spring.profiles.active=perf --server.port="$PORT" > "$RESULTS/app.log" 2>&1 &
APP_PID=$!
trap 'echo "==> Parando a aplicação"; kill $APP_PID 2>/dev/null || true' EXIT

for i in $(seq 1 90); do
  curl -s "${BASE_URL}/actuator/health" | grep -q '"UP"' && break
  kill -0 $APP_PID 2>/dev/null || { echo "A aplicação não subiu. Veja $RESULTS/app.log"; exit 1; }
  sleep 1
done
curl -s "${BASE_URL}/actuator/health" | grep -q '"UP"' || { echo "Timeout aguardando a aplicação"; exit 1; }

# k6 devolve 99 quando algum threshold é violado: aqui os thresholds são informativos.
run_k6() {
  set +e
  "$K6" run "$@"
  local rc=$?
  set -e
  if [ $rc -ne 0 ] && [ $rc -ne 99 ]; then echo "k6 falhou (código $rc)"; exit $rc; fi
  [ $rc -eq 99 ] && echo "(aviso: threshold informativo violado - veja o resumo acima)"
  return 0
}

echo "==> Populando massa de dados"
run_k6 -q -e BASE_URL="$BASE_URL" performance/seed.js

echo "==> Aquecimento da JVM (15 s, não medido)"
run_k6 -q --summary-mode=disabled -e BASE_URL="$BASE_URL" -e VUS=10 -e DURATION=15s performance/availability.js

echo "==> Experimento A: 10 VUs por ${DURATION}"
run_k6 -e BASE_URL="$BASE_URL" -e VUS=10 -e DURATION="$DURATION" -e THINK_TIME="$THINK_TIME" \
  --summary-export "$RESULTS/experimento-A.json" performance/availability.js 2>&1 | tee "$RESULTS/experimento-A.txt"

sleep 5
echo "==> Experimento B: 30 VUs por ${DURATION}"
run_k6 -e BASE_URL="$BASE_URL" -e VUS=30 -e DURATION="$DURATION" -e THINK_TIME="$THINK_TIME" \
  --summary-export "$RESULTS/experimento-B.json" performance/availability.js 2>&1 | tee "$RESULTS/experimento-B.txt"

echo "==> Comparação"
run_k6 -q performance/compare.js
echo "Resultados salvos em $RESULTS/ (experimento-A.json, experimento-B.json, comparacao.md)"
