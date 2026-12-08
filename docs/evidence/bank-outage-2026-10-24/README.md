# Evidence — Failure scenario 1 (Bank outage and recovery), submitted build

One real run on the submitted code after a full test-data reset. Nothing here is a template.

## Run

| Item | Value |
|---|---|
| Date / time zone | 24 October 2026, AEDT (UTC+11). JSON fields are UTC (`Z`). |
| Commit | `e2eb3c0` (`main`; application code identical to `cda6eb5`) |
| Data | reset first: `docker compose down -v`, H2 files deleted |
| Launch | `STORE_DB_PORT=5433 DELIVERY_LOSS_PROBABILITY=0 STORE_PROCESSING_POLL_MS=1000 bash scripts/run-local.sh` |
| Trigger | `python3 scripts/demo-member-b.py bank-outage` (exit 0, both PASS lines) |
| Order | **1**, The Summit × 1, $1,300.00, warehouse 1 |

## Files

- `bank-outage-demo.txt`: complete script output, including both PASS lines and the JSON snapshots
- `logs/`: full Store, Bank, DeliveryCo and EmailService logs of this launch

## Timeline (AEDT)

| Time | Component | Event |
|---|---|---|
| 23:33:41.937 | Store | `Order 1 PLACED -> STOCK_RESERVED, product=2, quantity=1, warehouses=1` |
| 23:33:42.579 | Store | `Order 1 STOCK_RESERVED -> PAYMENT_PENDING, stock=RESERVED` |
| 23:33:42.585 | Store → Bank | `OUT Bank transfer order=1 key=order:1:payment amount=1300.00` |
| 23:33:42.628 | Store | `RETRY order=1 phase=PAYMENT attempts=1 … error=503 … Service Unavailable … /transfer` |
| — | Script | during the outage: `PAYMENT_PENDING` / `RESERVED`, balance unchanged; Bank mode restored to `NORMAL` |
| 23:33:44.653 | Store → Bank | `OUT Bank transfer order=1 key=order:1:payment amount=1300.00` (same key) |
| 23:33:44.676 | Bank | `BANK committed key=order:1:payment order=1 success=true reference=e4d85af9-…` |
| 23:33:44.692 | Store | `IN Bank order=1 phase=PAYMENT success=true next=DISPATCH` |
| 23:33:47.730 | Store → DeliveryCo | `OUT DeliveryCo order=1 warehouses=1` |
| 23:33:47.851 | Store | `IN DeliveryCo accepted order=1, stock=FINALISED` |
| 23:33:48.181 / 53.222 / 58.256 / 34:03.289 | DeliveryCo | stages `REQUEST_RECEIVED`, `PICKED_UP`, `IN_TRANSIT`, `DELIVERED` (`lost=false`) |
| 23:33:48.945 / 53.906 / 58.936 / 34:03.974 | EmailService | one email per stage |
| 23:34:03.292 | Store | `Order 1 DISPATCHED -> DELIVERED, stock=FINALISED` |

## Final state

| Source | Observed |
|---|---|
| Bank `/simulation/transfers` | exactly one record: `order:1:payment`, $1,300, `success=true` |
| Bank `/simulation/accounts` | `customer-1` $10,000.00 → **$8,700.00** |
| `orders` | id 1, `DELIVERED`, `FINALISED`, $1,300.00 |
| `payment` | order 1, $1,300.00, `SUCCEEDED` |
| `processing_task` | order 1, `DONE`, attempts 3 (failed payment, payment retry, dispatch), `last_error` null |
| `delivery` | order 1, `DELIVERED` |
| `warehouse_stock` (The Summit) | warehouse 1 on hand 3 → 2 |

## Not covered by this run

- The 503 is a simulated outage, not a socket timeout.
- Bank does not log the requests it rejects while `UNAVAILABLE`, so the outage appears only in the Store log.
