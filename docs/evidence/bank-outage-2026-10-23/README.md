# Evidence — Failure scenario 1 (Bank outage and recovery)

Captured from one real run of the final integrated build. Nothing here is a template.

## Run

| Item | Value |
|---|---|
| Date / time zone | 23 October 2026, AEDT (UTC+11). JSON fields are UTC (`Z`). |
| Commit | `c0bd577` (`main`), jars rebuilt with `mvn clean install -DskipTests` before the run |
| Infrastructure | `comp4348-postgres` on host port **5433** (`STORE_DB_PORT=5433`; 5432 was taken by another local container), `comp4348-rabbitmq` on 5672 |
| Launch | `STORE_DB_PORT=5433 DELIVERY_LOSS_PROBABILITY=0 STORE_PROCESSING_POLL_MS=1000 STORE_DELIVERY_TRACKING_ENABLED=true bash scripts/run-local.sh` |
| Trigger | `python3 scripts/demo-member-b.py bank-outage --product "The Meridian"` (exit 0) |
| Order | **7**, The Meridian × 1, $1,200.00, one warehouse (warehouse 1) |

The script's default product, The Summit, had 0 available stock, so this run used The Meridian.

## Files

- `bank-outage-demo.txt`: complete script output, including both PASS lines and the JSON snapshots taken during the outage and after recovery
- `store-app.log`, `bank-service.log`, `deliveryco-service.log`, `emailservice.log`: the full logs of this launch

## Timeline (AEDT)

| Time | Component | Event |
|---|---|---|
| 21:44:53.967 | Store | `Order 7 PLACED -> STOCK_RESERVED, product=1, quantity=1, warehouses=1` |
| 21:44:55.021 | Store | `Order 7 STOCK_RESERVED -> PAYMENT_PENDING, stock=RESERVED` |
| 21:44:55.026 | Store → Bank | `OUT Bank transfer order=7 key=order:7:payment amount=1200.00` |
| 21:44:55.085 | Store | `RETRY order=7 phase=PAYMENT attempts=1 next=2026-10-23T10:44:57.085239Z error=503 … Service Unavailable … /transfer` |
| — | Script | During the outage: `PAYMENT_PENDING` / `RESERVED`, balance unchanged, then the Bank mode is restored to `NORMAL` |
| 21:44:57.103 | Store → Bank | `OUT Bank transfer order=7 key=order:7:payment amount=1200.00` (same key) |
| 21:44:57.137 | Bank | `BANK committed key=order:7:payment order=7 success=true reference=4dc89757-34ad-4883-9cd9-cd88aed2d003` |
| 21:44:57.157 | Store | `Order 7 PAYMENT_PENDING -> PAYMENT_CONFIRMED, stock=RESERVED` |
| 21:45:00.204 | Store | `Order 7 PAYMENT_CONFIRMED -> DISPATCHING, stock=RESERVED` |
| 21:45:00.213 | Store → DeliveryCo | `OUT DeliveryCo order=7 warehouses=1` |
| 21:45:00.392 | DeliveryCo | `DELIVERY accepted order=7 warehouses=1` (DeliveryCo's first line for order 7) |
| 21:45:00.403 | Store | `Order 7 DISPATCHING -> DISPATCHED, stock=FINALISED` |
| 21:45:01.136 / 06.189 / 11.233 / 16.275 | DeliveryCo | stages `REQUEST_RECEIVED`, `PICKED_UP`, `IN_TRANSIT`, `DELIVERED` (≈5 s apart, `lost=false`) |
| 21:45:01.149 / 06.211 / 11.248 / 16.296 | EmailService | `Email sent to customer@example.com`: Request received / Picked up / In transit / Delivered |
| 21:45:16.291 | Store | `Order 7 DISPATCHED -> DELIVERED, stock=FINALISED` |

## State during the outage (from `/api/orders/7/processing`)

```json
{"phase": "PAYMENT", "attempts": 1, "nextAttemptAt": "2026-10-23T10:44:57.085239Z",
 "lastError": "503 : {\"status\":503,\"error\":\"Service Unavailable\",\"path\":\"/transfer\"}",
 "paymentStatus": "PENDING"}
```

The script also asserted `status=PAYMENT_PENDING`, `stockStatus=RESERVED`, and an unchanged customer balance of $3,500.00.

## Final state

| Source | Observed |
|---|---|
| Bank `/simulation/transfers` | exactly one record for order 7: `order:7:payment`, $1,200, `success=true`, ref `4dc89757-…` |
| Bank `/simulation/accounts` | `customer-1` $3,500.00 → **$2,300.00**; `store` $6,549.99 → **$7,749.99** |
| DeliveryCo `/simulation/deliveries` | exactly one job for order 7 (warehouse 1, product 1 × 1), `finished=true`, `lostStage=-1` |
| `orders` | id 7, `DELIVERED`, `FINALISED`, $1,200.00, version 5 |
| `payment` | order 7, $1,200.00, `SUCCEEDED`, bank_reference `4dc89757-…` |
| `processing_task` | order 7, `DONE`, attempts 3, no lease, `last_error` null |
| `warehouse_stock` (product 1) | warehouse 1 on_hand 3 / reserved 0; warehouse 2 on_hand 2 / reserved 0 |
| `/api/products` | The Meridian available 6 → **5** |
| `delivery` | order 7 `DELIVERED`, updated 10:45:16Z |

The three attempts are the failed payment, the successful payment retry, and the dispatch.

## Not covered by this run

- `bank-response-loss`, which the report says "separately checks" committed transfers with lost responses, was **not** re-run here.
- The 503 is a simulated outage, not a socket timeout, which matches the report's existing wording.
- Bank does not log the requests it rejects while `UNAVAILABLE`, so the outage appears only in the Store log.
