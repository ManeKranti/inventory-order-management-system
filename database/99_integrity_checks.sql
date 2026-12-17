-- =====================================================================
-- File    : database/99_integrity_checks.sql
-- Purpose : Read-only checks of the data in inventory_management_db
-- Safe    : Every statement is a SELECT. Nothing is deleted or changed.
-- How     : Run the whole script in MySQL Workbench with any user that can read the database.
--           Look at each result tab and compare with the EXPECTED line above the query.
-- Note    : "EXPECTED: 0 rows" means the check passed when the result is empty.
--           Numbers in EXPECTED lines belong to the original sample data (02_sample_data.sql).
--           After you add your own data, the information queries (marked INFO) will show other numbers.
-- =====================================================================
USE inventory_management_db;

-- ---------------------------------------------------------------------
-- 1. TABLES AND FOREIGN KEYS
-- ---------------------------------------------------------------------

-- 1.1 The nine tables
-- EXPECTED: 9 rows: categories, customers, inventory_transactions, order_items, orders,
--           products, roles, suppliers, users
SELECT table_name
FROM information_schema.tables
WHERE table_schema = 'inventory_management_db' AND table_type = 'BASE TABLE'
ORDER BY table_name;

-- 1.2 The foreign keys
-- EXPECTED: 10 rows. DELETE_RULE is CASCADE for fk_order_items_order, SET NULL for fk_invtx_order,
--           and RESTRICT for the other eight.
SELECT constraint_name, table_name, referenced_table_name, delete_rule
FROM information_schema.referential_constraints
WHERE constraint_schema = 'inventory_management_db'
ORDER BY table_name, constraint_name;

-- 1.3 INFO: rows per table
-- EXPECTED (sample data): roles 2, users 3, categories 6, suppliers 5, customers 8,
--           products 15, orders 6, order_items 14, inventory_transactions 34
SELECT 'roles' AS table_name, COUNT(*) AS row_count FROM roles
UNION ALL SELECT 'users', COUNT(*) FROM users
UNION ALL SELECT 'categories', COUNT(*) FROM categories
UNION ALL SELECT 'suppliers', COUNT(*) FROM suppliers
UNION ALL SELECT 'customers', COUNT(*) FROM customers
UNION ALL SELECT 'products', COUNT(*) FROM products
UNION ALL SELECT 'orders', COUNT(*) FROM orders
UNION ALL SELECT 'order_items', COUNT(*) FROM order_items
UNION ALL SELECT 'inventory_transactions', COUNT(*) FROM inventory_transactions;

-- ---------------------------------------------------------------------
-- 2. USERS AND ROLES
-- ---------------------------------------------------------------------

-- 2.1 Users without a valid role (orphans)
-- EXPECTED: 0 rows
SELECT u.id, u.username
FROM users u LEFT JOIN roles r ON r.id = u.role_id
WHERE r.id IS NULL;

-- 2.2 Passwords that are not BCrypt hashes (plain text would show up here)
-- EXPECTED: 0 rows
SELECT username FROM users WHERE password NOT LIKE '$2%';

-- 2.3 Duplicate usernames or emails (ignoring upper and lower case)
-- EXPECTED: 0 rows
SELECT 'username' AS field, LOWER(username) AS value, COUNT(*) AS times
FROM users GROUP BY LOWER(username) HAVING COUNT(*) > 1
UNION ALL
SELECT 'email', LOWER(email), COUNT(*)
FROM users GROUP BY LOWER(email) HAVING COUNT(*) > 1;

-- 2.4 INFO: at least one enabled ADMIN must exist
-- EXPECTED: enabled_admins is 1 or more
SELECT COUNT(*) AS enabled_admins
FROM users u JOIN roles r ON r.id = u.role_id
WHERE r.name = 'ADMIN' AND u.enabled = 1;

-- ---------------------------------------------------------------------
-- 3. PRODUCTS AND CATEGORIES
-- ---------------------------------------------------------------------

-- 3.1 Duplicate SKUs (ignoring upper and lower case)
-- EXPECTED: 0 rows
SELECT UPPER(sku) AS sku, COUNT(*) AS times
FROM products GROUP BY UPPER(sku) HAVING COUNT(*) > 1;

-- 3.2 Products without a valid category
-- EXPECTED: 0 rows
SELECT p.id, p.sku
FROM products p LEFT JOIN categories c ON c.id = p.category_id
WHERE c.id IS NULL;

-- 3.3 Products pointing to a supplier that does not exist
-- EXPECTED: 0 rows
SELECT p.id, p.sku, p.supplier_id
FROM products p LEFT JOIN suppliers s ON s.id = p.supplier_id
WHERE p.supplier_id IS NOT NULL AND s.id IS NULL;

-- 3.4 Products with negative prices, quantity or minimum level
-- EXPECTED: 0 rows
SELECT id, sku, purchase_price, selling_price, quantity, min_stock_level
FROM products
WHERE purchase_price < 0 OR selling_price < 0 OR quantity < 0 OR min_stock_level < 0;

-- 3.5 Duplicate category names (ignoring upper and lower case)
-- EXPECTED: 0 rows
SELECT LOWER(name) AS name, COUNT(*) AS times
FROM categories GROUP BY LOWER(name) HAVING COUNT(*) > 1;

-- 3.6 INFO: active products per category (categories without products show 0)
-- EXPECTED (sample data): Computer Accessories 3, Electronics 3, Furniture 2,
--           Mobile Accessories 3, Networking 1, Office Stationery 3
SELECT c.name, COUNT(p.id) AS active_products
FROM categories c LEFT JOIN products p ON p.category_id = c.id AND p.active = 1
GROUP BY c.id, c.name
ORDER BY c.name;

-- ---------------------------------------------------------------------
-- 4. SUPPLIERS AND CUSTOMERS
-- ---------------------------------------------------------------------

-- 4.1 Duplicate supplier emails, customer phones, customer emails
-- EXPECTED: 0 rows
SELECT 'supplier email' AS field, LOWER(email) AS value, COUNT(*) AS times
FROM suppliers WHERE email IS NOT NULL GROUP BY LOWER(email) HAVING COUNT(*) > 1
UNION ALL
SELECT 'customer phone', phone, COUNT(*)
FROM customers GROUP BY phone HAVING COUNT(*) > 1
UNION ALL
SELECT 'customer email', LOWER(email), COUNT(*)
FROM customers WHERE email IS NOT NULL GROUP BY LOWER(email) HAVING COUNT(*) > 1;

-- 4.2 Blank emails saved as empty text instead of NULL
-- EXPECTED: 0 rows
SELECT 'supplier' AS table_name, id, name FROM suppliers WHERE email = ''
UNION ALL
SELECT 'customer', id, name FROM customers WHERE email = '';

-- 4.3 INFO: suppliers without active products
-- EXPECTED (sample data): 0 rows
SELECT s.id, s.name
FROM suppliers s LEFT JOIN products p ON p.supplier_id = s.id AND p.active = 1
WHERE p.id IS NULL;

-- 4.4 INFO: customers without orders
-- EXPECTED (sample data): 2 rows (Karan Malhotra and Pooja Nair)
SELECT c.id, c.name
FROM customers c LEFT JOIN orders o ON o.customer_id = c.id
WHERE o.id IS NULL;

-- ---------------------------------------------------------------------
-- 5. ORDERS AND ORDER ITEMS
-- ---------------------------------------------------------------------

-- 5.1 Orders without a customer or without a creator (orphans)
-- EXPECTED: 0 rows
SELECT o.id, o.order_number
FROM orders o
LEFT JOIN customers c ON c.id = o.customer_id
LEFT JOIN users u ON u.id = o.created_by
WHERE c.id IS NULL OR u.id IS NULL;

-- 5.2 Order items without an order or without a product (orphans)
-- EXPECTED: 0 rows
SELECT i.id
FROM order_items i
LEFT JOIN orders o ON o.id = i.order_id
LEFT JOIN products p ON p.id = i.product_id
WHERE o.id IS NULL OR p.id IS NULL;

-- 5.3 Orders without any item
-- EXPECTED: 0 rows
SELECT o.id, o.order_number
FROM orders o LEFT JOIN order_items i ON i.order_id = o.id
WHERE i.id IS NULL;

-- 5.4 Order lines where line_total is not unit_price times quantity, or quantity is not positive
-- EXPECTED: 0 rows
SELECT i.id, i.order_id, i.quantity, i.unit_price, i.line_total
FROM order_items i
WHERE i.line_total <> ROUND(i.unit_price * i.quantity, 2) OR i.quantity <= 0;

-- 5.5 Orders with inconsistent totals:
--     subtotal must be the sum of the line totals, and total must be subtotal minus discount
-- EXPECTED: 0 rows
SELECT o.order_number, o.subtotal, SUM(i.line_total) AS lines_total, o.discount_amount, o.total_amount
FROM orders o JOIN order_items i ON i.order_id = o.id
GROUP BY o.id, o.order_number, o.subtotal, o.discount_amount, o.total_amount
HAVING SUM(i.line_total) <> o.subtotal OR o.subtotal - o.discount_amount <> o.total_amount;

-- 5.6 Orders with a discount larger than the subtotal
-- EXPECTED: 0 rows
SELECT order_number, subtotal, discount_amount FROM orders WHERE discount_amount > subtotal;

-- 5.7 Order numbers in the wrong format (ORD-yyyyMMdd-NNN) or duplicated
-- EXPECTED: 0 rows
SELECT order_number FROM orders WHERE order_number NOT REGEXP '^ORD-[0-9]{8}-[0-9]{3,}$'
UNION ALL
SELECT order_number FROM orders GROUP BY order_number HAVING COUNT(*) > 1;

-- 5.8 INFO: orders per status
-- EXPECTED (sample data): CANCELLED 1, CONFIRMED 1, DELIVERED 2, PENDING 1, SHIPPED 1
SELECT status, COUNT(*) AS orders, SUM(total_amount) AS total
FROM orders GROUP BY status ORDER BY status;

-- 5.9 INFO: total sales (every order except CANCELLED)
-- EXPECTED (sample data): 69396.00
SELECT COALESCE(SUM(total_amount), 0) AS total_sales FROM orders WHERE status <> 'CANCELLED';

-- ---------------------------------------------------------------------
-- 6. STOCK QUANTITIES
-- ---------------------------------------------------------------------

-- 6.1 Negative stock
-- EXPECTED: 0 rows
SELECT id, sku, quantity FROM products WHERE quantity < 0;

-- 6.2 Product quantity must equal the quantity_after of its newest stock record
-- EXPECTED: 0 rows
SELECT p.sku, p.quantity AS product_quantity, t.quantity_after AS last_record_quantity
FROM products p
JOIN inventory_transactions t
  ON t.id = (SELECT MAX(id) FROM inventory_transactions WHERE product_id = p.id)
WHERE p.quantity <> t.quantity_after;

-- 6.3 Product quantity must equal the sum of all its stock changes
-- EXPECTED: 0 rows
SELECT p.sku, p.quantity AS product_quantity, COALESCE(SUM(t.quantity_change), 0) AS history_total
FROM products p LEFT JOIN inventory_transactions t ON t.product_id = p.id
GROUP BY p.id, p.sku, p.quantity
HAVING p.quantity <> COALESCE(SUM(t.quantity_change), 0);

-- 6.4 Products that have no stock record at all
-- EXPECTED: 0 rows (every product is created with an "Opening stock" record, or has no stock)
SELECT p.sku, p.quantity
FROM products p LEFT JOIN inventory_transactions t ON t.product_id = p.id
WHERE t.id IS NULL AND p.quantity > 0;

-- 6.5 INFO: total units in stock and stock value at cost (active products)
-- EXPECTED (sample data): units 1228, cost_value 850280.00
SELECT SUM(quantity) AS units, SUM(quantity * purchase_price) AS cost_value
FROM products WHERE active = 1;

-- 6.6 INFO: low-stock products (quantity at or below the minimum level)
-- EXPECTED (sample data): 2 rows: OFF-003 (5 of 10) and MOB-003 (19 of 20)
SELECT sku, name, quantity, min_stock_level
FROM products
WHERE active = 1 AND quantity <= min_stock_level
ORDER BY quantity;

-- ---------------------------------------------------------------------
-- 7. INVENTORY TRANSACTIONS
-- ---------------------------------------------------------------------

-- 7.1 Records without a valid product or user (orphans)
-- EXPECTED: 0 rows
SELECT t.id
FROM inventory_transactions t
LEFT JOIN products p ON p.id = t.product_id
LEFT JOIN users u ON u.id = t.performed_by
WHERE p.id IS NULL OR u.id IS NULL;

-- 7.2 Records where before plus change is not after, or the values are not valid
-- EXPECTED: 0 rows
SELECT id, product_id, quantity_before, quantity_change, quantity_after
FROM inventory_transactions
WHERE quantity_before + quantity_change <> quantity_after
   OR quantity_change = 0 OR quantity_before < 0 OR quantity_after < 0;

-- 7.3 The chain of one product: each record must start where the record before ended
--     (the first record of a product starts at 0). Needs MySQL 8.
-- EXPECTED: 0 rows
SELECT x.id, x.product_id, x.quantity_before, x.previous_after
FROM (SELECT id, product_id, quantity_before,
             LAG(quantity_after, 1, 0) OVER (PARTITION BY product_id ORDER BY created_at, id) AS previous_after
      FROM inventory_transactions) x
WHERE x.quantity_before <> x.previous_after;

-- 7.4 Sales and cancellations must point to an order, and other types must not
-- EXPECTED: 0 rows
SELECT id, transaction_type, order_id
FROM inventory_transactions
WHERE (transaction_type IN ('ORDER_SALE', 'ORDER_CANCEL') AND order_id IS NULL)
   OR (transaction_type NOT IN ('ORDER_SALE', 'ORDER_CANCEL') AND order_id IS NOT NULL);

-- 7.5 Every order line must have an ORDER_SALE record with the same product and the negative quantity
-- EXPECTED: 0 rows
SELECT o.order_number, i.product_id, i.quantity
FROM order_items i
JOIN orders o ON o.id = i.order_id
LEFT JOIN inventory_transactions t
  ON t.order_id = o.id AND t.product_id = i.product_id
 AND t.transaction_type = 'ORDER_SALE' AND t.quantity_change = -i.quantity
WHERE t.id IS NULL;

-- 7.6 Every line of a CANCELLED order must have an ORDER_CANCEL record with the positive quantity
-- EXPECTED: 0 rows
SELECT o.order_number, i.product_id, i.quantity
FROM order_items i
JOIN orders o ON o.id = i.order_id
LEFT JOIN inventory_transactions t
  ON t.order_id = o.id AND t.product_id = i.product_id
 AND t.transaction_type = 'ORDER_CANCEL' AND t.quantity_change = i.quantity
WHERE o.status = 'CANCELLED' AND t.id IS NULL;

-- 7.7 Orders that are NOT cancelled must have no ORDER_CANCEL record
-- EXPECTED: 0 rows
SELECT DISTINCT o.order_number
FROM orders o JOIN inventory_transactions t ON t.order_id = o.id
WHERE o.status <> 'CANCELLED' AND t.transaction_type = 'ORDER_CANCEL';

-- 7.8 INFO: stock changes per type
-- EXPECTED (sample data): ADJUSTMENT 1 (-3), ORDER_CANCEL 2 (+6), ORDER_SALE 14 (-60),
--           STOCK_IN 16 (+1290), STOCK_OUT 1 (-5). The units add up to 1228, the units in stock.
SELECT transaction_type, COUNT(*) AS records, SUM(quantity_change) AS units
FROM inventory_transactions
GROUP BY transaction_type
ORDER BY transaction_type;

-- ---------------------------------------------------------------------
-- END. If every check marked "EXPECTED: 0 rows" returned no rows, the data is consistent.
-- ---------------------------------------------------------------------