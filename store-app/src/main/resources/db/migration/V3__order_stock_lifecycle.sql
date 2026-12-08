ALTER TABLE warehouse_stock ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN stock_status VARCHAR(32) NOT NULL DEFAULT 'NONE';

-- Infer lifecycle for existing skeleton-era orders; new orders explicitly update it.
UPDATE orders SET stock_status = CASE
    WHEN status IN ('STOCK_RESERVED', 'PAYMENT_PENDING', 'PAYMENT_FAILED', 'PAYMENT_CONFIRMED') THEN 'RESERVED'
    WHEN status IN ('DISPATCHED', 'DELIVERED') THEN 'FINALISED'
    WHEN status IN ('CANCELLED', 'REFUNDED') THEN 'RELEASED'
    ELSE 'NONE' END;

ALTER TABLE warehouse_stock ADD CONSTRAINT ck_stock_quantities
    CHECK (quantity_on_hand >= 0 AND quantity_reserved >= 0 AND quantity_reserved <= quantity_on_hand);
ALTER TABLE order_item ADD CONSTRAINT ck_order_item_quantity CHECK (quantity > 0);
ALTER TABLE orders ADD CONSTRAINT ck_order_total CHECK (total_amount >= 0);
ALTER TABLE product ADD CONSTRAINT ck_product_price CHECK (price >= 0);
CREATE INDEX idx_orders_customer_created ON orders (customer_id, created_at);
CREATE INDEX idx_orders_status_id ON orders (status, id);
CREATE INDEX idx_stock_product_id ON warehouse_stock (product_id, id);
