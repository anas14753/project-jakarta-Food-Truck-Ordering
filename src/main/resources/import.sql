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

INSERT INTO users (id, username, password_hash, role, created_at) VALUES (1, 'chef', 'pbkdf2_sha256$120000$Ahy3QUIxFSCMG4DMdRabVw==$DdXmbSJ6wLrR8qgY7TEMsFCSXBuUuGF40dBv5EMt1u8=', 'KITCHEN', CURRENT_TIMESTAMP);
INSERT INTO users (id, username, password_hash, role, created_at) VALUES (2, 'admin', 'pbkdf2_sha256$120000$5MSvr4AE3NQyI6Qp2HL0XQ==$NBL84HDjIhYOWVCAiWvjWDBp4YQGrJXFsvrBOuX9ii4=', 'ADMIN', CURRENT_TIMESTAMP);

ALTER TABLE category ALTER COLUMN id RESTART WITH 100;
ALTER TABLE menu_item ALTER COLUMN id RESTART WITH 100;
ALTER TABLE users ALTER COLUMN id RESTART WITH 100;
