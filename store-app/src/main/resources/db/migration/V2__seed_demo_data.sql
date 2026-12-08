-- Demo/test data per spec: username customer / password COMP5348.
-- Password hash below is bcrypt("COMP5348") -- verify it still matches
-- once SecurityConfig's PasswordEncoder is finalised (BCryptPasswordEncoder
-- accepts $2a/$2b/$2y hashes interchangeably, so this should just work).
INSERT INTO app_user (username, password_hash, email) VALUES
    ('customer', '$2b$12$0RCIRjon3iCRA72CCMmjN.W/jXao.ob3r/UA1ELe3fvIVqKwy7nfu', 'customer@example.com');

INSERT INTO warehouse (name, address) VALUES
    ('Sydney Warehouse', '1 Broadway, Sydney NSW'),
    ('Melbourne Warehouse', '1 Collins St, Melbourne VIC');

INSERT INTO product (name, price) VALUES
    ('Widget', 19.99),
    ('Gadget', 49.99),
    ('Gizmo', 9.99);

-- Deliberately split stock across warehouses so multi-warehouse allocation
-- (spec requirement) has something to exercise during testing/demo.
INSERT INTO warehouse_stock (warehouse_id, product_id, quantity_on_hand, quantity_reserved)
SELECT w.id, p.id, 10, 0
FROM warehouse w, product p
WHERE (w.name = 'Sydney Warehouse' AND p.name IN ('Widget', 'Gadget'))
   OR (w.name = 'Melbourne Warehouse' AND p.name IN ('Gadget', 'Gizmo'));
