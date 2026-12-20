INSERT INTO category (id, name, display_order) VALUES (1, 'Burgers', 1);
INSERT INTO category (id, name, display_order) VALUES (2, 'Sides', 2);
INSERT INTO category (id, name, display_order) VALUES (3, 'Drinks', 3);

INSERT INTO menu_item (id, category_id, name, description, price, available) VALUES (1, 1, 'Classic Burger', 'Beef patty, lettuce, tomato and house sauce', 8.50, true);
INSERT INTO menu_item (id, category_id, name, description, price, available) VALUES (2, 1, 'Cheeseburger', 'Beef patty with cheddar cheese', 9.50, true);
INSERT INTO menu_item (id, category_id, name, description, price, available) VALUES (3, 1, 'Veggie Burger', 'Plant-based patty with fresh salad', 8.00, false);
INSERT INTO menu_item (id, category_id, name, description, price, available) VALUES (4, 2, 'Fries', 'Crispy golden fries', 3.50, true);
INSERT INTO menu_item (id, category_id, name, description, price, available) VALUES (5, 2, 'Onion Rings', 'Breaded onion rings', 4.00, true);
INSERT INTO menu_item (id, category_id, name, description, price, available) VALUES (6, 3, 'Cola', 'Chilled cola can', 2.00, true);
INSERT INTO menu_item (id, category_id, name, description, price, available) VALUES (7, 3, 'Lemonade', 'Freshly squeezed lemonade', 2.50, true);
INSERT INTO menu_item (id, category_id, name, description, price, available) VALUES (8, 3, 'Water', 'Still mineral water', 1.50, true);

INSERT INTO users (id, username, password_hash, role, created_at) VALUES (1, 'chef', '$2a$12$GICT7wCm1pD3wohlvz92aexdihJC.WE3vYVqimpJVcFDlndC.A34S', 'KITCHEN', CURRENT_TIMESTAMP);
INSERT INTO users (id, username, password_hash, role, created_at) VALUES (2, 'admin', '$2a$12$EqdLwrxhRDUIhsXuX5PtpOGDh67XD0M1JVuLxgF9NoeseQaRGC98e', 'ADMIN', CURRENT_TIMESTAMP);

ALTER TABLE category ALTER COLUMN id RESTART WITH 100;
ALTER TABLE menu_item ALTER COLUMN id RESTART WITH 100;
ALTER TABLE users ALTER COLUMN id RESTART WITH 100;
