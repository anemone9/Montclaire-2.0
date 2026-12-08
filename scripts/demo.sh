#!/usr/bin/env bash
# One short command per demo beat -- see docs/demo-script.md for the full
# narration. Nothing here is new logic; it's just the exact commands from
# that doc, wrapped so you don't have to type/remember them live.
set -euo pipefail
project_dir=$(cd "$(dirname "$0")/.." && pwd)
cd "$project_dir"

BANK_URL="http://localhost:8081"
DELIVERY_URL="http://localhost:8082"
DB_HOST="localhost"; DB_PORT="${STORE_DB_PORT:-5432}"; DB_USER="store"; DB_NAME="store_db"

port_for() {
  case "$1" in
    bank) echo "${BANK_HTTP_PORT:-8081}" ;;
    delivery) echo "${DELIVERY_HTTP_PORT:-8082}" ;;
    email) echo "${EMAIL_HTTP_PORT:-8083}" ;;
    store) echo "${STORE_HTTP_PORT:-8080}" ;;
    *) echo "Service must be one of bank|delivery|email|store, got: $1" >&2; exit 1 ;;
  esac
}
jar_for() {
  case "$1" in
    bank) echo "bank-service/target/bank-service-0.0.1-SNAPSHOT.jar" ;;
    delivery) echo "deliveryco-service/target/deliveryco-service-0.0.1-SNAPSHOT.jar" ;;
    email) echo "emailservice/target/emailservice-0.0.1-SNAPSHOT.jar" ;;
    store) echo "store-app/target/store-app-0.0.1-SNAPSHOT.jar" ;;
  esac
}

usage() {
  cat <<'EOF'
Usage: scripts/demo.sh <command> [args]

  mode <bank|delivery> <MODE>   Flip the one thing with no UI control: NORMAL | UNAVAILABLE | LOSE_RESPONSE_ONCE
                                 Place/watch the order on the frontend afterwards.
  restore                       Shortcut for `mode bank NORMAL` + `mode delivery NORMAL` (safety net)
  replay <orderId> <stage>      Replay a delivery-status message to show duplicate-message dedupe
                                 stage: REQUEST_RECEIVED | PICKED_UP | IN_TRANSIT | DELIVERED
  concurrency                   Run the 5 real-thread-race tests live, one after another
  db                            Open pgcli on store_db (falls back to psql; set STORE_DB_PORT if not 5432)
  balance                       Check customer-1 / store account balances on bank-service
  start                          Start all 4 services WITHOUT run-local.sh's watchdog -- use this
                                 instead of run-local.sh if you plan to kill/revive one service,
                                 since run-local.sh tears down all 4 the moment any one dies
  kill <bank|delivery|email|store>     Kill just that one service's process (finds it by port)
  revive <bank|delivery|email|store>   Start that one service back up (same port, appends to its log)

  Scripted full scenarios (bypass the frontend entirely -- for a quick backend-only sanity
  check while rehearsing, not for the live click-through demo):
  happy, bank-outage, bank-response-loss, delivery-response-loss, cancel
EOF
}

cmd="${1:-}"
case "$cmd" in
  happy)
    python3 scripts/demo-member-b.py happy
    ;;
  bank-outage)
    python3 scripts/demo-member-b.py bank-outage --product "The Meridian"
    ;;
  bank-response-loss)
    python3 scripts/demo-member-b.py bank-response-loss
    ;;
  delivery-response-loss)
    python3 scripts/demo-member-b.py delivery-response-loss
    ;;
  cancel)
    python3 scripts/demo-member-b.py cancel
    ;;
  mode)
    target="${2:?Usage: scripts/demo.sh mode <bank|delivery> <NORMAL|UNAVAILABLE|LOSE_RESPONSE_ONCE>}"
    fault_mode="${3:?Usage: scripts/demo.sh mode <bank|delivery> <NORMAL|UNAVAILABLE|LOSE_RESPONSE_ONCE>}"
    case "$target" in
      bank) url="$BANK_URL" ;;
      delivery) url="$DELIVERY_URL" ;;
      *) echo "First arg must be 'bank' or 'delivery', got: $target" >&2; exit 1 ;;
    esac
    curl -sS -X POST "$url/simulation/mode" -H 'Content-Type: application/json' -d "{\"mode\":\"$fault_mode\"}"
    echo
    ;;
  replay)
    order_id="${2:?Usage: scripts/demo.sh replay <orderId> <stage>}"
    stage="${3:?Usage: scripts/demo.sh replay <orderId> <stage>}"
    curl -sS -X POST "$DELIVERY_URL/admin/deliveries/$order_id/replay?stage=$stage" -w '\nHTTP %{http_code}\n'
    ;;
  concurrency)
    # mvn's own INFO noise is maven's build lifecycle; the Spring Boot test
    # JVM's console output (startup banner, Hibernate, security filter
    # chain dump, etc.) is a SEPARATE stream that -q doesn't touch -- grep
    # down to just the result lines so this reads cleanly in a demo.
    run_test() {
      echo "--- $1 ---"
      mvn -pl "$2" test -Dtest="$3" 2>&1 | grep -E "^TEST:|RACE (EVIDENCE|TIMING)|Tests run:|BUILD SUCCESS|BUILD FAILURE|FAILED|AssertionError" || true
      echo
    }
    run_test "store-app: concurrentOrdersCannotOversell" store-app \
      "OrderWorkflowIntegrationTest#concurrentOrdersCannotOversell"
    run_test "store-app: concurrentRepeatedCancellationReleasesExactlyOnce" store-app \
      "OrderWorkflowIntegrationTest#concurrentRepeatedCancellationReleasesExactlyOnce"
    run_test "store-app: cancellationAndDispatchClaimCannotBothWin" store-app \
      "OrderWorkflowIntegrationTest#cancellationAndDispatchClaimCannotBothWin"
    # duplicateWorkersCannotClaimActiveLeaseAndStaleResultCannotAdvanceTask
    # (PaymentDispatchIntegrationTest) deliberately excluded here: it
    # @MockBeans BankClient, and Mockito's inline mock maker fails on this
    # machine's default JDK 24 ("Mockito cannot mock this class") -- a
    # tooling/JDK-version gap, not a bug in the test or the code it
    # covers. Still part of the real 56-test suite; just not reliable to
    # run live on this JDK, so it's left out of the demo lineup.
    run_test "bank-service: concurrentDuplicatesShareOneReferenceAndDebitOnce" bank-service \
      "BankTransferIntegrationTest#concurrentDuplicatesShareOneReferenceAndDebitOnce"
    run_test "deliveryco-service: concurrentDuplicateAcceptanceCreatesOneDelivery" deliveryco-service \
      "DeliveryAcceptanceIntegrationTest#concurrentDuplicateAcceptanceCreatesOneDelivery"
    ;;
  restore)
    curl -sS -X POST "$BANK_URL/simulation/mode" -H 'Content-Type: application/json' -d '{"mode":"NORMAL"}'
    curl -sS -X POST "$DELIVERY_URL/simulation/mode" -H 'Content-Type: application/json' -d '{"mode":"NORMAL"}'
    echo "bank + delivery FaultSwitch reset to NORMAL"
    ;;
  db)
    if command -v pgcli >/dev/null 2>&1; then
      pgcli -h "$DB_HOST" -p "$DB_PORT" -U "$DB_USER" -d "$DB_NAME"
    else
      echo "pgcli not found, falling back to psql (brew install pgcli for fuzzy autocomplete)" >&2
      psql -h "$DB_HOST" -p "$DB_PORT" -U "$DB_USER" -d "$DB_NAME"
    fi
    ;;
  balance)
    curl -sS "$BANK_URL/simulation/accounts"
    echo
    ;;
  start)
    mkdir -p data/logs
    for service in bank delivery email store; do
      port=$(port_for "$service")
      jar=$(jar_for "$service")
      if [ ! -f "$jar" ]; then
        echo "Missing $jar. Run mvn clean install first." >&2
        exit 1
      fi
      if pgrep -f "$jar" >/dev/null 2>&1; then
        echo "$service already running, skipping"
        continue
      fi
      nohup java -jar "$jar" --server.port="$port" >> "data/logs/$service.log" 2>&1 &
      echo "$service started (PID $!, port $port)"
    done
    echo "Started independently -- killing one won't take down the others. Check data/logs/*.log for 'Started'."
    ;;
  kill)
    service="${2:?Usage: scripts/demo.sh kill <bank|delivery|email|store>}"
    jar=$(jar_for "$service")
    # By jar path, not port -- emailservice has no HTTP listener at all (it's
    # a pure RabbitMQ consumer), so looking it up by port would always come
    # up empty even while it's running fine.
    pid=$(pgrep -f "$jar" 2>/dev/null || true)
    if [ -z "$pid" ]; then
      echo "No running process for $service ($jar) -- already down?" >&2
      exit 1
    fi
    kill "$pid"
    echo "Killed $service (PID $pid)"
    ;;
  revive)
    service="${2:?Usage: scripts/demo.sh revive <bank|delivery|email|store>}"
    port=$(port_for "$service")
    jar=$(jar_for "$service")
    if [ ! -f "$jar" ]; then
      echo "Missing $jar. Run mvn clean install first." >&2
      exit 1
    fi
    mkdir -p data/logs
    nohup java -jar "$jar" --server.port="$port" >> "data/logs/$service.log" 2>&1 &
    echo "Revived $service (PID $!, port $port, log data/logs/$service.log)"
    ;;
  ""|-h|--help|help)
    usage
    ;;
  *)
    echo "Unknown command: $cmd" >&2
    usage
    exit 1
    ;;
esac
