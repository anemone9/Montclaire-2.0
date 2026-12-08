# Evidence — Failure scenario 2 (Lost package), submitted build

One real run on the submitted code. Nothing here is a template.

## Run

| Item | Value |
|---|---|
| Date / time zone | 24 October 2026, AEDT (UTC+11). JSON fields are UTC (`Z`). |
| Commit | `e2eb3c0` (`main`; application code identical to `cda6eb5`) |
| Data | continues from the [bank-outage run](../bank-outage-2026-10-24/README.md) on the same day (order 1 already delivered); no reset in between |
| Launch | services restarted with `STORE_DB_PORT=5433 DELIVERY_LOSS_PROBABILITY=1 STORE_PROCESSING_POLL_MS=1000 bash scripts/run-local.sh`, so DeliveryCo loses every package |
| Trigger | `python3 scripts/demo-member-b.py happy --product "The Meridian"` |
| Order | **2**, The Meridian × 1, $1,200.00, warehouse 1 |

The script exits 0 as soon as the order is `DISPATCHED` / `FINALISED`; it does not wait for the
loss. The loss, cancellation and refund below come from the logs and the database afterwards.

## Files

- `order-script-output.txt`: script output, taken right after DeliveryCo accepted the order
- `db-after.txt`: Store database queries after the refund
- `logs/`: full Store, Bank, DeliveryCo and EmailService logs of this launch

## Before

| Source | Observed |
|---|---|
| Bank `/simulation/accounts` | `customer-1` $8,700.00, `store` $1,300.00 |
| `warehouse_stock` (The Meridian) | warehouse 1 on hand 4, warehouse 2 on hand 2 (total 6), reserved 0 |
| `warehouse_stock` (all products) | on hand 51 |

## Timeline (AEDT)

| Time | Component | Event |
|---|---|---|
| 23:35:16.059 | Store | `Order 2 PLACED -> STOCK_RESERVED, product=1, quantity=1, warehouses=1` |
| 23:35:16.357 | Store → Bank | `OUT Bank transfer order=2 key=order:2:payment amount=1200.00` |
| 23:35:16.424 | Bank | `BANK committed key=order:2:payment order=2 success=true` |
| 23:35:16.449 | Store | `Order 2 PAYMENT_PENDING -> PAYMENT_CONFIRMED, stock=RESERVED` |
| 23:35:19.486 | Store → DeliveryCo | `OUT DeliveryCo order=2 warehouses=1` |
| 23:35:19.573 | Store | `Order 2 DISPATCHING -> DISPATCHED, stock=FINALISED` |
| 23:35:20.356 | DeliveryCo | `DELIVERY stage confirmed order=2 stage=REQUEST_RECEIVED lost=true messageId=d579cd33-…` |
| 23:35:20.370 | Store | `Order 2 DISPATCHED -> CANCELLED, stock=RESTORED` |
| 23:35:20.588 | Store → Bank | `OUT Bank transfer order=2 key=order:2:refund amount=1200.00` |
| 23:35:20.592 | Bank | `BANK committed key=order:2:refund order=2 success=true` |
| 23:35:20.598 | Store | `Order 2 CANCELLED -> REFUNDED, stock=RESTORED` |
| 23:35:20.617 / .624 / .630 | Store | `OUT EmailService confirmed event=order:2:cancelled` / `:lost` / `:refund` |
| 23:35:20.655 – .658 | EmailService | "Order cancelled", "Your order was lost and refund will be executed shortly", "Refund completed" |

## After

| Source | Observed |
|---|---|
| Bank `/simulation/transfers` | `order:2:payment` $1,200 and `order:2:refund` $1,200, both `success=true` (one each) |
| Bank `/simulation/accounts` | `customer-1` back to **$8,700.00**, `store` back to $1,300.00 |
| `orders` | id 2, `REFUNDED`, stock status `RESTORED`, $1,200.00 |
| `payment` | order 2, $1,200.00, `REFUNDED` |
| `delivery` | order 2, `LOST` |
| `processing_task` | order 2, `DONE`, attempts 3 (payment, dispatch, refund), `last_error` null |
| `delivery_processed_message` | one row for order 2 (`d579cd33-…`) |
| `integration_email_outbox` | `order:2:cancelled`, `order:2:lost`, `order:2:refund`, all published |
| `warehouse_stock` (The Meridian) | warehouse 1 on hand 4 → **3**, warehouse 2 unchanged at 2 (total 6 → 5) |
| `warehouse_stock` (all products) | on hand 51 → **50** |

## Stock note

`RESTORED` is only a compensation marker on the order. The physical watch left the warehouse
when DeliveryCo accepted it, and a lost package is gone, so the order is cancelled with
`cancelAfterFailure(orderId, stockRecoverable = false)` and quantity on hand stays reduced (4 → 3).

## Not covered by this run

- The loss is forced by `DELIVERY_LOSS_PROBABILITY=1`, not a random draw.
- No duplicate delivery message was replayed in this run.
