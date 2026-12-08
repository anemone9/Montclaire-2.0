#!/usr/bin/env bash
set -euo pipefail
project_dir=$(cd "$(dirname "$0")/.." && pwd)
cd "$project_dir"
mkdir -p data/logs
export BANK_BASE_URL="${BANK_BASE_URL:-http://localhost:${BANK_HTTP_PORT:-8081}}"
export DELIVERY_BASE_URL="${DELIVERY_BASE_URL:-http://localhost:${DELIVERY_HTTP_PORT:-8082}}"
service_pids=()
cleanup() {
  # ${service_pids[@]+"${service_pids[@]}"}, not "${service_pids[@]}" --
  # macOS's default bash (3.2) treats expanding an empty array as an
  # unbound variable under `set -u`, so this trap crashed with its own
  # "unbound variable" error whenever it fired before any service had
  # started (e.g. the very first port-in-use check failing).
  for service_pid in ${service_pids[@]+"${service_pids[@]}"}; do
    kill "$service_pid" 2>/dev/null || true
  done
}
trap cleanup EXIT INT TERM
for service in bank-service deliveryco-service emailservice store-app; do
  service_jar="$service/target/$service-0.0.1-SNAPSHOT.jar"
  if [[ ! -f "$service_jar" ]]; then
    echo "Missing $service_jar. Run mvn clean install first." >&2
    exit 1
  fi
  case "$service" in
    bank-service) service_port="${BANK_HTTP_PORT:-8081}" ;;
    deliveryco-service) service_port="${DELIVERY_HTTP_PORT:-8082}" ;;
    emailservice) service_port="${EMAIL_HTTP_PORT:-8083}" ;;
    store-app) service_port="${STORE_HTTP_PORT:-8080}" ;;
  esac
  if command -v lsof >/dev/null && lsof -nP -iTCP:"$service_port" -sTCP:LISTEN >/dev/null 2>&1; then
    echo "Port $service_port already in use. Set STORE_HTTP_PORT/BANK_HTTP_PORT/DELIVERY_HTTP_PORT/EMAIL_HTTP_PORT to free ports." >&2
    exit 1
  fi
  java -jar "$service_jar" --server.port="$service_port" > "data/logs/$service.log" 2>&1 &
  service_pids+=("$!")
  echo "$service PID=$! log=data/logs/$service.log"
done
echo "Wait for 'Started' in all logs, then run python3 scripts/demo-member-b.py happy. Ctrl+C stops these four services."
while true; do
  for service_pid in "${service_pids[@]}"; do
    if ! kill -0 "$service_pid" 2>/dev/null; then
      echo "Service PID=$service_pid exited. Check data/logs/. Stopping this launch." >&2
      exit 1
    fi
  done
  sleep 2
done
