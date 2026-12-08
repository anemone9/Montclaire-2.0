#!/usr/bin/env bash
# Isolated test infrastructure only. Both builds use the same database and HTTP workload.
set -euo pipefail
: "${BASELINE_JAR:?set the path to the original Store jar}"
: "${DB_CONTAINER:?set the benchmark PostgreSQL container name}"
: "${STORE_DB_PORT:?set the dedicated PostgreSQL port}"
: "${REDIS_PORT:?set the dedicated Redis port}"
out=${1:?supply a new output directory}
shift
mkdir -p "$out"
[[ -z "$(ls -A "$out")" ]] || { echo 'Output directory must be empty' >&2; exit 1; }
port=${BENCH_PORT:-28080}
export METRICS_PORT=${BENCH_METRICS_PORT:-29091}
export STORE_PROCESSING_ENABLED=false STORE_DELIVERY_TRACKING_ENABLED=false SPRING_RABBITMQ_DYNAMIC=false
export STORE_LIMITS_ENABLED=false
app_pid=''
stop_app() {
    if [[ -n "$app_pid" ]]; then kill "$app_pid" 2>/dev/null || true; wait "$app_pid" || true; app_pid=''; fi
}
trap stop_app EXIT
for variant in original sql redis; do
    jar=store-app/target/store-app-0.0.1-SNAPSHOT.jar
    unset METRICS_URL
    export STORE_CATALOG_CACHE_ENABLED=false
    if [[ "$variant" == original ]]; then jar=$BASELINE_JAR; fi
    if [[ "$variant" == redis ]]; then
        export STORE_CATALOG_CACHE_ENABLED=true METRICS_URL="http://127.0.0.1:$METRICS_PORT/actuator/prometheus"
    fi
    "${JAVA_HOME}/bin/java" -Xmx512m -jar "$jar" --server.port="$port" > "$out/$variant.app.log" 2>&1 &
    app_pid=$!
    for i in {1..60}; do
        kill -0 "$app_pid"
        if curl -fsS "http://127.0.0.1:$port/api/products" -o "$out/$variant.products.json" 2>/dev/null; then break; fi
        sleep 1
    done
    kill -0 "$app_pid"
    cmp "$out/original.products.json" "$out/$variant.products.json"
    python3 perf/measure.py "$variant" "$port" "$out" "$@"
    stop_app
done
