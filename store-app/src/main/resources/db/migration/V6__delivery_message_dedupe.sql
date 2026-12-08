CREATE TABLE delivery_processed_message (
    message_id UUID PRIMARY KEY,
    order_id BIGINT NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    processed_at TIMESTAMPTZ NOT NULL
);
