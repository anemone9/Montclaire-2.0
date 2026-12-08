# COMP4348/5348 Group Project -- Store

Online store application per the Semester 2 2026 group project spec:
`Store` app + mock `Bank` / `DeliveryCo` / `EmailService`, split by
order-processing workflow stage (Option 2 from the task-allocation plan):

| Member | Workflow stage | Package(s) |
|---|---|---|
| A | Order Initiation (browsing, order placement, warehouse matching, auth) | `store-app` → `orderinitiation`, `auth` |
| B | Payment & Delivery Dispatch (Bank integration, DeliveryCo dispatch, stock finalisation, failure scenarios) | `store-app` → `paymentdispatch`; `bank-service` |
| C | Post-Dispatch Lifecycle (delivery tracking, EmailService, loss handling; reuse B cancellation/refund integration) | `store-app` → `postdispatch`; `deliveryco-service`; `emailservice` |

All three workflow stages are implemented and integrated on `main`:

- **Member A** (Order Initiation): database-backed session login, public product browsing,
  authenticated order placement and queries, multi-warehouse allocation, and the shared
  order/stock transition rules every other stage calls into.
- **Member B** (Payment & Delivery Dispatch): durable payment/dispatch tasks, persistent
  Bank/DeliveryCo idempotency, retries with exponential backoff, cancellation/refund
  integration, and a confirmed RabbitMQ email outbox.
- **Member C** (Post-Dispatch Lifecycle): `DeliveryStatusListener` consumes delivery-status
  events from `deliveryco-service`, persists delivery state, sends customer notifications,
  and handles a lost package as a cancellation + refund flow. Duplicate-message handling is
  idempotent via a DB-backed dedupe table (`delivery_processed_message`), demoable on demand
  via `POST /admin/deliveries/{orderId}/replay?stage=...` on deliveryco-service.

The frontend (`frontend/`) is a full React/Vite SPA wired to the real APIs (session cookie +
CSRF auth, live product/order data) — see [Frontend setup](#frontend-setup) below for the one
extra step it needs (reference assets aren't in git).

- Run all four built services: `bash scripts/run-local.sh`
- Real API demo: `python3 scripts/demo-member-b.py happy`

## Commit attribution

Commits attributed to the personal GitHub account `Anemone` in this repository were made by Xuan Tao, Member A.

## Still open

- **Frontend reference assets**: `frontend/reference/` (~128MB of product photography/video)
  is gitignored and was never committed, so a fresh clone is missing it and `npm run build`
  will fail on unresolved imports. See [Frontend setup](#frontend-setup).
- **State machine / stock transitions**: owned by A. B/C call `OrderWorkflowService`;
  do not implement separate stock arithmetic or unrestricted status setters.

## Prerequisites

- JDK 17+
- Maven 3.9+
- Docker (for PostgreSQL and RabbitMQ)

## Running locally

For the **full group environment**:

1. **Start infrastructure** (Postgres for store-app, RabbitMQ for
   messaging):
   ```bash
   docker compose up -d
   ```
   RabbitMQ management UI: http://localhost:15672 (guest/guest).

2. **Build everything**:
   ```bash
   mvn clean install
   ```

3. Wait for PostgreSQL and RabbitMQ to be healthy, then **run each service** in separate terminals:
   ```bash
   mvn -pl bank-service spring-boot:run          # :8081
   mvn -pl deliveryco-service spring-boot:run     # :8082
   mvn -pl emailservice spring-boot:run           # :8083
   mvn -pl store-app spring-boot:run              # :8080
   ```
   `DeliveryStatusListener` (Member C) consumes from `delivery.status.queue` by default; set
   `STORE_DELIVERY_TRACKING_ENABLED=false` only if you deliberately want delivery events to sit
   unconsumed in the queue.

4. Start the frontend (see [Frontend setup](#frontend-setup) for the one-time asset step):
   ```bash
   cd frontend && npm install && npm run dev   # :5173
   ```
   It talks to store-app over `http://localhost:8080/api` with `credentials: "include"` and a
   rotating CSRF token (`frontend/src/lib/api.js`). Set `STORE_ALLOWED_ORIGINS` on store-app if
   serving the frontend from another origin/port. Do not open it as a `file://` page.

## Frontend setup

`frontend/reference/` (product photography and video, ~128MB) is listed in `.gitignore` and was
never committed -- a fresh `git clone` will be missing it, and `npm run build`/`npm run dev` will
fail on unresolved imports until it's in place.

1. Obtain the original course asset bundle from the project contributors.
2. Unzip it so the contents land at `frontend/reference/` (i.e. `frontend/reference/video/`,
   `frontend/reference/other products/`, etc. -- matching what's already referenced from
   `frontend/src/lib/productMeta.js` and `frontend/src/components/ScrollStory.jsx`).
3. `cd frontend && npm install && npm run dev`.

Demo login: `customer` / `COMP5348` (seeded by `V2__seed_demo_data.sql`).

## Database & test data

- `store-app` manages its schema via Flyway
  (`store-app/src/main/resources/db/migration`):
  - `V1__init_schema.sql` -- schema matching the JPA entities
  - `V2__seed_demo_data.sql` -- demo account (`customer` / `COMP5348`, per
    spec), sample products, and stock split across two warehouses so
    multi-warehouse allocation has something to exercise
  - `V3__order_stock_lifecycle.sql` -- stock lifecycle, optimistic versions, constraints and indexes
  - `V4__checkout_details.sql` -- customer Bank mapping and order delivery/Bank snapshots
  - Add test users through JPA with a BCrypt password hash and a linked Bank account; the demo customer maps to `customer-1`.
- `V5__payment_workflow.sql` adds durable payment/dispatch tasks and the integration email outbox.
- `V6__delivery_message_dedupe.sql` adds `delivery_processed_message`, the DB-backed dedupe table for the duplicate-message failure scenario.
- `V7__real_product_catalog.sql` replaces the placeholder Widget/Gadget/Gizmo catalogue with the real Montclaire watch lineup, renaming the existing rows in place (not delete+insert) so historical `order_item` foreign keys survive.
- `V8__customer_display_name.sql` adds `app_user.full_name`, seeded for the demo customer.
- `V9__drop_unused_notification_table.sql` drops the old `notification` table; every customer email now goes through the confirmed email outbox.
- `bank-service` uses persistent file H2, initialized once via `DemoDataInitializer` (accounts `customer-1` and `store`, $10,000 starting balance); transfer receipts survive restarts. The H2 file is relative to the working directory: `bank-service/data/bank.mv.db` with `mvn -pl bank-service spring-boot:run`, or `data/bank.mv.db` with `scripts/run-local.sh`. Delete it to reseed from scratch.
- `deliveryco-service` uses persistent file H2 for idempotent requests and resumable delivery progress (`deliveryco-service/data/delivery.mv.db`, or `data/delivery.mv.db` with `scripts/run-local.sh`).
- `emailservice` logs notifications and has no database.
- To reset all test data before a demo, stop the services, run `docker compose down -v` (drops the PostgreSQL and RabbitMQ volumes), delete the two H2 files above, then start again. Flyway and `DemoDataInitializer` reseed everything on the next start.

## Project layout

```
comp4348-group-project/
├── common/            # shared event DTOs + RabbitMQ constants
├── store-app/         # main Store application (auth, orderinitiation, paymentdispatch, postdispatch)
├── bank-service/       # mock Bank (REST, :8081)
├── deliveryco-service/ # mock DeliveryCo (REST + RabbitMQ publisher, :8082)
├── emailservice/       # mock EmailService (RabbitMQ consumer, :8083)
├── frontend/            # React/Vite customer-facing SPA (wired to the real APIs)
└── docker-compose.yml   # Postgres + RabbitMQ
```
