# Presentation demo script

Click the frontend for everything that has a UI. Only use the terminal for the few things that
don't: flipping a simulated outage, killing a service, replaying a duplicate message, reading DB
rows. `scripts/demo.sh help` lists shortcuts for all of those.

## 0. Setup

```bash
docker compose up -d
STORE_DB_PORT=15432 DELIVERY_LOSS_PROBABILITY=0 STORE_ALLOWED_ORIGINS=http://localhost:5173,http://localhost:5174 bash scripts/run-local.sh
```
(`STORE_DB_PORT=15432` only needed on machines where something else already holds 5432 — check
`docker compose ps` first.)

```bash
cd frontend && npm install && npm run dev
```

Open `http://localhost:5173`. Login: `customer` / `COMP5348`.

**DB access** (for §7, or anytime you want to see real state instead of/alongside the UI):
```bash
pgcli -h localhost -p 15432 -U store -d store_db   # password: store
```
Useful queries:
```sql
select id, status, stock_status, total_amount from orders order by id desc limit 5;
select order_id, phase, status, bank_reference from payment order by order_id desc limit 5;
select order_id, status, updated_at from delivery order by order_id desc limit 5;
```

**Check customer balance** (bank-service's own data, not in Postgres):
```bash
./scripts/demo.sh balance   # or: curl -s localhost:8081/simulation/accounts
```

**Full reset** (only if data gets messy — stop all 4 services first):
```bash
docker compose down -v && rm -f data/bank.mv.db data/delivery.mv.db && docker compose up -d
```
bank-service/deliveryco-service each keep a local H2 file at `data/bank.mv.db` /
`data/delivery.mv.db` (repo root — not `bank-service/data/`) that `docker compose down -v`
never touches. Simplest: don't wipe between runs at all, just let order IDs climb.

---

## 1. Happy path
Shop → pick product → Buy → Checkout → enter address → Place order → Track order → reload a
few times, watch stepper reach Delivered.

## 2. Bank outage + recovery
```bash
./scripts/demo.sh mode bank UNAVAILABLE
```
Place an order on the frontend → reload Order detail, stuck before "Paid". Show the real state
in pgcli (`select status, stock_status from orders where id=N`) — clearer than the stepper alone.
```bash
./scripts/demo.sh mode bank NORMAL
```
Reload again → progresses to Dispatched/Delivered. (Real run with timestamps already captured
at `docs/evidence/bank-outage-2026-10-23/` if needed as backup.)

## 2b. Lost-in-transit package
Restart deliveryco only with loss forced on:
```bash
# Ctrl+C the run-local.sh terminal, then:
STORE_DB_PORT=15432 DELIVERY_LOSS_PROBABILITY=1 bash scripts/run-local.sh
```
Place an order → reload Order detail → stepper collapses to **"Order cancelled."** Refund queued,
stock NOT restored (unit is genuinely gone — see `DeliveryStatusListenerIntegrationTest.
lostPackageCancelsOrderAndEnqueuesRefundWithoutRestoringStock`). Restart again with
`DELIVERY_LOSS_PROBABILITY=0` afterwards.

## 2c. Cancel / refund
Place an order → **wait until the stepper shows "Paid"** before clicking Cancel (cancelling
earlier, while still "Placed", means no payment was ever taken — nothing to refund, it just
shows "Order cancelled" instead). Once Paid, click **Cancel order** → reload → stepper shows
**"Refunded."** All clicks, no terminal.

## 3. Kill a service
**Prerequisite: start with `./scripts/demo.sh start`, not `run-local.sh`, before this section.**
`run-local.sh` watches all 4 PIDs and tears down the other 3 the instant one dies — kills the
whole stack instead of just bank-service. `demo.sh start` launches all 4 independently so one
dying doesn't affect the rest.

Easiest — one command:
```bash
./scripts/demo.sh kill bank       # or delivery / email / store
```
Place an order while it's dead → retries forever. Bring it back:
```bash
./scripts/demo.sh revive bank
```
Picks up the same durable task (nothing was in memory). Terminal fallback if the script isn't
available: `lsof -nP -iTCP:8081 -sTCP:LISTEN` to find the PID, then `kill <pid>`. IntelliJ
alternative: run each `*Application.java` as its own Run Configuration, then use the Services
panel's ⏹️ Stop / ▶️ Rerun per service.

## 4. Duplicate message
```bash
./scripts/demo.sh replay <orderId> PICKED_UP
```
No visible frontend change (that's the point — correctly deduped). Proof: `select * from
delivery_processed_message where order_id=<orderId>;` — row already existed, nothing doubled.

## 5. Concurrency
Visual: two browser tabs, same low-stock product, click Place order on both near-simultaneously
— one wins, one gets a stock error.

Rigorous, run live:
```bash
./scripts/demo.sh concurrency
```
| Test | Module | Proves |
|---|---|---|
| `OrderWorkflowIntegrationTest#concurrentOrdersCannotOversell` | store-app | Two threads, same stock, only one order succeeds |
| `OrderWorkflowIntegrationTest#concurrentRepeatedCancellationReleasesExactlyOnce` | store-app | Double-cancel releases stock once |
| `OrderWorkflowIntegrationTest#cancellationAndDispatchClaimCannotBothWin` | store-app | Cancel vs. dispatch race, one wins |
| `BankTransferIntegrationTest#concurrentDuplicatesShareOneReferenceAndDebitOnce` | bank-service | One debit, shared reference |
| `DeliveryAcceptanceIntegrationTest#concurrentDuplicateAcceptanceCreatesOneDelivery` | deliveryco-service | One delivery job |

Not in the live lineup: `PaymentDispatchIntegrationTest#duplicateWorkersCannotClaimActiveLeaseAndStaleResultCannotAdvanceTask`
mocks `BankClient`, and Mockito's inline mock maker currently fails on this machine's default
JDK 24 (`Mockito cannot mock this class`) — a JDK-version/tooling gap, not a bug in the test or
the code it covers. Still a real test in the 56-count; just skip it if asked to run the full
suite live and it comes up red — explain it as exactly this, not a code defect.

Mechanism: optimistic `@Version` locking + DB-unique idempotency keys — the database arbitrates,
not app-level locks, so it holds across separate JVM instances too.

## 6. Test counts
56 methods total (JUnit 5, real Spring context / Postgres / H2, no mocks):

| Module | Methods |
|---|---|
| store-app | 46 |
| bank-service | 5 |
| deliveryco-service | 5 |
| emailservice | 1 |

~20 functional (business rules under normal conditions) / ~36 non-functional (reliability,
idempotency, concurrency §5, security/CSRF/CORS, transactional integrity). Run all: `mvn test`.

## 7. Schema walkthrough
Use pgcli (§0) live, or the captured run at `docs/evidence/bank-outage-2026-10-23/` as backup.
store-app log is the sequence audit trail: `tail -f data/logs/store-app.log`.

---

## Suggested order on the day
1. Happy path — baseline
2. Bank outage (§2) — breaks, recovers
3. Cancel (§2c) — all clicks, remember to wait for "Paid" first
4. Lost-in-transit (§2b)
5. Concurrency (§5) — two-tab visual + name the automated tests
6. Kill a service (§3) — `./scripts/demo.sh kill bank` / `revive bank`
7. Schema (§7) — only if asked

Keep §4, §6 in reserve for direct questions.
