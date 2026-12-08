-- Initial schema, mirroring the JPA entities in this skeleton.
-- Flyway-managed on purpose (spec: "Use Spring Boot data-access mechanisms
-- rather than raw SQL queries" refers to application code / repositories,
-- not schema migrations -- Flyway is the standard way to manage DDL).
--
-- Whoever ends up owning the ERD (see task-allocation discussion) should
-- treat this file as a starting point, not the final word -- add
-- FK/CHECK constraints and indexes as the design firms up, and update the
-- report's ERD diagram to match whatever this file becomes.

CREATE TABLE app_user (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    email         VARCHAR(255) NOT NULL
);

CREATE TABLE product (
    id    BIGSERIAL PRIMARY KEY,
    name  VARCHAR(255) NOT NULL,
    price NUMERIC(12, 2) NOT NULL
);

CREATE TABLE warehouse (
    id      BIGSERIAL PRIMARY KEY,
    name    VARCHAR(255) NOT NULL,
    address VARCHAR(255) NOT NULL
);

CREATE TABLE warehouse_stock (
    id                BIGSERIAL PRIMARY KEY,
    warehouse_id      BIGINT NOT NULL REFERENCES warehouse (id),
    product_id        BIGINT NOT NULL REFERENCES product (id),
    quantity_on_hand  INTEGER NOT NULL DEFAULT 0,
    quantity_reserved INTEGER NOT NULL DEFAULT 0,
    UNIQUE (warehouse_id, product_id)
);

CREATE TABLE orders (
    id           BIGSERIAL PRIMARY KEY,
    customer_id  BIGINT NOT NULL REFERENCES app_user (id),
    status       VARCHAR(32) NOT NULL,
    total_amount NUMERIC(12, 2) NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL
);

CREATE TABLE order_item (
    id           BIGSERIAL PRIMARY KEY,
    order_id     BIGINT NOT NULL REFERENCES orders (id),
    product_id   BIGINT NOT NULL REFERENCES product (id),
    warehouse_id BIGINT NOT NULL REFERENCES warehouse (id),
    quantity     INTEGER NOT NULL
);

CREATE TABLE payment (
    id             BIGSERIAL PRIMARY KEY,
    order_id       BIGINT NOT NULL UNIQUE REFERENCES orders (id),
    amount         NUMERIC(12, 2) NOT NULL,
    status         VARCHAR(32) NOT NULL,
    bank_reference VARCHAR(255),
    created_at     TIMESTAMPTZ NOT NULL
);

CREATE TABLE delivery (
    id         BIGSERIAL PRIMARY KEY,
    order_id   BIGINT NOT NULL UNIQUE REFERENCES orders (id),
    status     VARCHAR(32) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE notification (
    id       BIGSERIAL PRIMARY KEY,
    to_email VARCHAR(255) NOT NULL,
    subject  VARCHAR(255) NOT NULL,
    sent_at  TIMESTAMPTZ NOT NULL
);
