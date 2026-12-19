-- Puts the test database back to the seed state before each API test.
TRUNCATE TABLE cart_item, cart;
DELETE FROM product;
INSERT INTO product (sku, name, unit_price, stock) VALUES
    ('KB-001',  'Mechanical keyboard',        89.90, 25),
    ('MS-002',  'Wireless mouse',             24.50, 40),
    ('HD-003',  'Noise cancelling headphones', 149.00, 10),
    ('CB-004',  'USB-C cable 2m',              9.99, 100),
    ('MN-005',  '27-inch monitor',           279.00, 5),
    ('ST-006',  'Laptop stand',               34.00, 3);
