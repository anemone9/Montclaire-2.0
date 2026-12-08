ALTER TABLE app_user ADD COLUMN bank_account_id VARCHAR(100);
UPDATE app_user SET bank_account_id = 'customer-1' WHERE username = 'customer';
ALTER TABLE orders ADD COLUMN delivery_address VARCHAR(500);
ALTER TABLE orders ADD COLUMN customer_bank_account_id VARCHAR(100);

-- Keep old rows readable. Every new order validates and snapshots these values.
UPDATE orders SET customer_bank_account_id = u.bank_account_id
FROM app_user u WHERE u.id = orders.customer_id;
