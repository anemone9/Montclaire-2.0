-- Replaces the placeholder Widget/Gadget/Gizmo catalog with the real
-- Montclaire watch lineup the frontend is actually designed around.
-- Names/prices/stock match frontend/src/lib/mockData.js so the wired-up
-- frontend shows real-looking data once it reads from /api/products
-- instead of the mock array.
--
-- Keep the three existing product rows and update them in place. Historical
-- order_item rows reference these IDs, so deleting the placeholder products
-- would make this migration fail on any database that already has orders.
DELETE FROM warehouse_stock WHERE product_id IN (SELECT id FROM product WHERE name IN ('Widget', 'Gadget', 'Gizmo'));

UPDATE product SET name = 'The Meridian', price = 1200 WHERE name = 'Widget';
UPDATE product SET name = 'The Summit', price = 1300 WHERE name = 'Gadget';
UPDATE product SET name = 'The Solstice', price = 1450 WHERE name = 'Gizmo';

INSERT INTO product (name, price) VALUES
    ('The Eclipse', 1250),
    ('The Equinox', 1375),
    ('The Cascade', 1550),
    ('The Alpine', 1450),
    ('The Glacier', 1400),
    ('The Horizon', 1350);

-- Stock split across the two V2 warehouses so multi-warehouse allocation
-- still has something to exercise; totals per product match mockData.js.
INSERT INTO warehouse_stock (warehouse_id, product_id, quantity_on_hand, quantity_reserved)
SELECT (SELECT id FROM warehouse WHERE name = 'Sydney Warehouse'), (SELECT id FROM product WHERE name = 'The Meridian'), 4, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Melbourne Warehouse'), (SELECT id FROM product WHERE name = 'The Meridian'), 2, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Sydney Warehouse'), (SELECT id FROM product WHERE name = 'The Summit'), 3, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Melbourne Warehouse'), (SELECT id FROM product WHERE name = 'The Summit'), 2, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Sydney Warehouse'), (SELECT id FROM product WHERE name = 'The Solstice'), 2, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Melbourne Warehouse'), (SELECT id FROM product WHERE name = 'The Solstice'), 1, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Sydney Warehouse'), (SELECT id FROM product WHERE name = 'The Eclipse'), 2, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Melbourne Warehouse'), (SELECT id FROM product WHERE name = 'The Eclipse'), 2, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Sydney Warehouse'), (SELECT id FROM product WHERE name = 'The Equinox'), 4, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Melbourne Warehouse'), (SELECT id FROM product WHERE name = 'The Equinox'), 4, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Sydney Warehouse'), (SELECT id FROM product WHERE name = 'The Cascade'), 2, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Melbourne Warehouse'), (SELECT id FROM product WHERE name = 'The Cascade'), 2, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Sydney Warehouse'), (SELECT id FROM product WHERE name = 'The Alpine'), 5, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Melbourne Warehouse'), (SELECT id FROM product WHERE name = 'The Alpine'), 4, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Sydney Warehouse'), (SELECT id FROM product WHERE name = 'The Glacier'), 4, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Melbourne Warehouse'), (SELECT id FROM product WHERE name = 'The Glacier'), 3, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Sydney Warehouse'), (SELECT id FROM product WHERE name = 'The Horizon'), 3, 0
UNION ALL SELECT (SELECT id FROM warehouse WHERE name = 'Melbourne Warehouse'), (SELECT id FROM product WHERE name = 'The Horizon'), 3, 0;
