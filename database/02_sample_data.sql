-- =====================================================================
-- File    : database/02_sample_data.sql
-- Purpose : Demo data for Inventory & Order Management System
-- Run     : AFTER 01_schema.sql
-- Logins  : admin / Admin@123   |   staff1 / Staff@123   |   staff2 / Staff@123
-- Note    : Passwords below are BCrypt hashes, never plain text.
-- =====================================================================
USE inventory_management_db;

-- 1. Roles
INSERT INTO roles (id, name, description) VALUES
  (1, 'ADMIN', 'Full access to all modules'),
  (2, 'STAFF', 'Limited access: products, customers, orders');

-- 2. Users (password column holds BCrypt hashes)
INSERT INTO users (id, full_name, username, email, password, phone, enabled, role_id) VALUES
  (1, 'System Administrator', 'admin', 'admin@ims.example.com', '$2b$12$pxvJR0v7t0BLdliAi6PweOSrcvZo.FCgdR5rQC36CVHiMhkDNynC2', '9890000001', 1, 1),
  (2, 'Rahul Sharma', 'staff1', 'staff1@ims.example.com', '$2b$12$m1ARj4BwwTKvyx53lsR.h.N/Vwip43Z5DzbRbgtjeSGHM4ErB7iFu', '9890000002', 1, 2),
  (3, 'Priya Patil', 'staff2', 'staff2@ims.example.com', '$2b$12$bR6vj3az9GK.6clTxP9x1ekZ6obux2X6OZbDlkS6qouCuOMr9hAOG', '9890000003', 1, 2);

-- 3. Categories
INSERT INTO categories (id, name, description) VALUES
  (1, 'Electronics', 'Monitors, speakers, webcams and other electronic devices'),
  (2, 'Computer Accessories', 'Keyboards, mice and storage devices'),
  (3, 'Mobile Accessories', 'Chargers, cables and phone covers'),
  (4, 'Office Stationery', 'Paper, pens and desk supplies'),
  (5, 'Furniture', 'Office chairs and tables'),
  (6, 'Networking', 'Routers and networking equipment');

-- 4. Suppliers
INSERT INTO suppliers (id, name, contact_person, email, phone, address, city) VALUES
  (1, 'TechSource Distributors', 'Suresh Iyer', 'sales@techsource.example.com', '9822000001', 'Plot 14, Hinjewadi Phase 1', 'Pune'),
  (2, 'Global Gadgets Pvt Ltd', 'Meera Shah', 'info@globalgadgets.example.com', '9822000002', 'Unit 5, Andheri East', 'Mumbai'),
  (3, 'Office Mart Suppliers', 'Ramesh Gupta', 'orders@officemart.example.com', '9822000003', 'Shop 9, Sitabuldi', 'Nagpur'),
  (4, 'Prime Furniture Works', 'Dinesh Patil', 'contact@primefurniture.example.com', '9822000004', 'MIDC Satpur', 'Nashik'),
  (5, 'NetLink Traders', 'Arjun Reddy', 'sales@netlink.example.com', '9822000005', 'Electronic City Phase 2', 'Bengaluru');

-- 5. Customers
INSERT INTO customers (id, name, email, phone, address, city) VALUES
  (1, 'Amit Verma', 'amit.verma@example.com', '9876500011', '12 MG Road', 'Pune'),
  (2, 'Sneha Kulkarni', 'sneha.k@example.com', '9876500012', '45 Shivaji Nagar', 'Pune'),
  (3, 'Rohan Mehta', 'rohan.mehta@example.com', '9876500013', '7 Linking Road', 'Mumbai'),
  (4, 'Anjali Deshmukh', NULL, '9876500014', '22 Residency Road', 'Nagpur'),
  (5, 'Vikram Singh', 'vikram.singh@example.com', '9876500015', '88 Park Street', 'Kolkata'),
  (6, 'Neha Joshi', 'neha.joshi@example.com', '9876500016', '3 FC Road', 'Pune'),
  (7, 'Karan Malhotra', NULL, '9876500017', '19 Civil Lines', 'Delhi'),
  (8, 'Pooja Nair', 'pooja.nair@example.com', '9876500018', '56 Marine Drive', 'Kochi');

-- 6. Products (quantity = final stock after all transactions below)
INSERT INTO products (id, sku, name, description, category_id, supplier_id, purchase_price, selling_price, quantity, min_stock_level, active) VALUES
  (1, 'ELC-001', 'LED Monitor 22 inch', 'Full HD IPS LED monitor with HDMI port', 1, 1, 6800, 8499, 38, 10, 1),
  (2, 'ELC-002', 'Bluetooth Speaker', 'Portable wireless speaker, 10 hours battery', 1, 2, 1100, 1599, 60, 15, 1),
  (3, 'ELC-003', 'Webcam HD 1080p', 'USB webcam with built-in microphone', 1, 1, 1300, 1899, 35, 10, 1),
  (4, 'CMP-001', 'Wireless Mouse', '2.4 GHz wireless optical mouse', 2, 1, 250, 399, 167, 25, 1),
  (5, 'CMP-002', 'Mechanical Keyboard', 'Backlit mechanical keyboard, blue switches', 2, 1, 1800, 2599, 44, 10, 1),
  (6, 'CMP-003', 'USB 3.0 Pen Drive 64GB', 'High speed 64 GB USB 3.0 flash drive', 2, 2, 380, 549, 145, 30, 1),
  (7, 'MOB-001', 'Fast Charger 25W', '25W USB-C fast wall charger', 3, 2, 450, 699, 98, 20, 1),
  (8, 'MOB-002', 'USB-C Cable 1m', 'Durable braided USB-C charging cable', 3, 2, 90, 199, 196, 40, 1),
  (9, 'MOB-003', 'Phone Back Cover', 'Shockproof silicone back cover', 3, 2, 60, 149, 19, 20, 1),
  (10, 'OFF-001', 'A4 Paper Ream 500 Sheets', '75 GSM A4 copier paper, 500 sheets', 4, 3, 210, 299, 275, 50, 1),
  (11, 'OFF-002', 'Ball Pen Box (50 pcs)', 'Blue ball pens, box of 50', 4, 3, 150, 249, 84, 20, 1),
  (12, 'OFF-003', 'Stapler Heavy Duty', 'Heavy duty stapler, 100 sheet capacity', 4, 3, 120, 199, 5, 10, 1),
  (13, 'FUR-001', 'Ergonomic Office Chair', 'Adjustable chair with lumbar support', 5, 4, 4200, 5999, 21, 5, 1),
  (14, 'FUR-002', 'Computer Table', 'Wooden computer table with drawer', 5, 4, 3100, 4499, 13, 5, 1),
  (15, 'NET-001', 'WiFi Router Dual Band', 'AC1200 dual band wireless router', 6, 5, 1500, 2199, 28, 8, 1);

-- 7. Orders
INSERT INTO orders (id, order_number, customer_id, created_by, order_date, status, subtotal, discount_amount, total_amount) VALUES
  (1, 'ORD-20261118-001', 1, 2, '2026-11-18 11:20:00', 'DELIVERED', 18195, 0, 18195),
  (2, 'ORD-20261122-001', 2, 3, '2026-11-22 15:05:00', 'DELIVERED', 4793, 100, 4693),
  (3, 'ORD-20261127-001', 3, 2, '2026-11-27 12:40:00', 'SHIPPED', 32994, 1500, 31494),
  (4, 'ORD-20261130-001', 5, 2, '2026-11-30 17:30:00', 'CONFIRMED', 7143, 0, 7143),
  (5, 'ORD-20261201-001', 4, 3, '2026-12-01 10:10:00', 'PENDING', 8071, 200, 7871),
  (6, 'ORD-20261201-002', 6, 2, '2026-12-01 14:45:00', 'CANCELLED', 5244, 0, 5244);

-- 8. Order items (unit_price is the selling price at the time of sale)
INSERT INTO order_items (id, order_id, product_id, quantity, unit_price, line_total) VALUES
  (1, 1, 1, 2, 8499, 16998),
  (2, 1, 4, 3, 399, 1197),
  (3, 2, 5, 1, 2599, 2599),
  (4, 2, 7, 2, 699, 1398),
  (5, 2, 8, 4, 199, 796),
  (6, 3, 13, 4, 5999, 23996),
  (7, 3, 14, 2, 4499, 8998),
  (8, 4, 15, 2, 2199, 4398),
  (9, 4, 6, 5, 549, 2745),
  (10, 5, 10, 20, 299, 5980),
  (11, 5, 11, 6, 249, 1494),
  (12, 5, 12, 3, 199, 597),
  (13, 6, 2, 3, 1599, 4797),
  (14, 6, 9, 3, 149, 447);

-- 9. Inventory transactions (full stock history, oldest first)
INSERT INTO inventory_transactions (id, product_id, order_id, performed_by, transaction_type, quantity_change, quantity_before, quantity_after, reason, created_at) VALUES
  (1, 1, NULL, 1, 'STOCK_IN', 40, 0, 40, 'Opening stock', '2026-11-01 09:00:00'),
  (2, 2, NULL, 1, 'STOCK_IN', 60, 0, 60, 'Opening stock', '2026-11-01 09:00:00'),
  (3, 3, NULL, 1, 'STOCK_IN', 35, 0, 35, 'Opening stock', '2026-11-01 09:00:00'),
  (4, 4, NULL, 1, 'STOCK_IN', 120, 0, 120, 'Opening stock', '2026-11-01 09:00:00'),
  (5, 5, NULL, 1, 'STOCK_IN', 45, 0, 45, 'Opening stock', '2026-11-01 09:00:00'),
  (6, 6, NULL, 1, 'STOCK_IN', 150, 0, 150, 'Opening stock', '2026-11-01 09:00:00'),
  (7, 7, NULL, 1, 'STOCK_IN', 100, 0, 100, 'Opening stock', '2026-11-01 09:00:00'),
  (8, 8, NULL, 1, 'STOCK_IN', 200, 0, 200, 'Opening stock', '2026-11-01 09:00:00'),
  (9, 9, NULL, 1, 'STOCK_IN', 22, 0, 22, 'Opening stock', '2026-11-01 09:00:00'),
  (10, 10, NULL, 1, 'STOCK_IN', 300, 0, 300, 'Opening stock', '2026-11-01 09:00:00'),
  (11, 11, NULL, 1, 'STOCK_IN', 90, 0, 90, 'Opening stock', '2026-11-01 09:00:00'),
  (12, 12, NULL, 1, 'STOCK_IN', 8, 0, 8, 'Opening stock', '2026-11-01 09:00:00'),
  (13, 13, NULL, 1, 'STOCK_IN', 25, 0, 25, 'Opening stock', '2026-11-01 09:00:00'),
  (14, 14, NULL, 1, 'STOCK_IN', 15, 0, 15, 'Opening stock', '2026-11-01 09:00:00'),
  (15, 15, NULL, 1, 'STOCK_IN', 30, 0, 30, 'Opening stock', '2026-11-01 09:00:00'),
  (16, 4, NULL, 1, 'STOCK_IN', 50, 120, 170, 'Restock from TechSource Distributors', '2026-11-15 10:30:00'),
  (17, 1, 1, 2, 'ORDER_SALE', -2, 40, 38, 'Sale for ORD-20261118-001', '2026-11-18 11:20:00'),
  (18, 4, 1, 2, 'ORDER_SALE', -3, 170, 167, 'Sale for ORD-20261118-001', '2026-11-18 11:20:00'),
  (19, 5, 2, 3, 'ORDER_SALE', -1, 45, 44, 'Sale for ORD-20261122-001', '2026-11-22 15:05:00'),
  (20, 7, 2, 3, 'ORDER_SALE', -2, 100, 98, 'Sale for ORD-20261122-001', '2026-11-22 15:05:00'),
  (21, 8, 2, 3, 'ORDER_SALE', -4, 200, 196, 'Sale for ORD-20261122-001', '2026-11-22 15:05:00'),
  (22, 9, NULL, 1, 'ADJUSTMENT', -3, 22, 19, 'Damaged items found during stock audit', '2026-11-25 16:10:00'),
  (23, 10, NULL, 1, 'STOCK_OUT', -5, 300, 295, 'Issued for internal office use', '2026-11-26 09:45:00'),
  (24, 13, 3, 2, 'ORDER_SALE', -4, 25, 21, 'Sale for ORD-20261127-001', '2026-11-27 12:40:00'),
  (25, 14, 3, 2, 'ORDER_SALE', -2, 15, 13, 'Sale for ORD-20261127-001', '2026-11-27 12:40:00'),
  (26, 6, 4, 2, 'ORDER_SALE', -5, 150, 145, 'Sale for ORD-20261130-001', '2026-11-30 17:30:00'),
  (27, 15, 4, 2, 'ORDER_SALE', -2, 30, 28, 'Sale for ORD-20261130-001', '2026-11-30 17:30:00'),
  (28, 10, 5, 3, 'ORDER_SALE', -20, 295, 275, 'Sale for ORD-20261201-001', '2026-12-01 10:10:00'),
  (29, 11, 5, 3, 'ORDER_SALE', -6, 90, 84, 'Sale for ORD-20261201-001', '2026-12-01 10:10:00'),
  (30, 12, 5, 3, 'ORDER_SALE', -3, 8, 5, 'Sale for ORD-20261201-001', '2026-12-01 10:10:00'),
  (31, 2, 6, 2, 'ORDER_SALE', -3, 60, 57, 'Sale for ORD-20261201-002', '2026-12-01 14:45:00'),
  (32, 9, 6, 2, 'ORDER_SALE', -3, 19, 16, 'Sale for ORD-20261201-002', '2026-12-01 14:45:00'),
  (33, 2, 6, 2, 'ORDER_CANCEL', 3, 57, 60, 'Stock restored: ORD-20261201-002 cancelled', '2026-12-01 16:00:00'),
  (34, 9, 6, 2, 'ORDER_CANCEL', 3, 16, 19, 'Stock restored: ORD-20261201-002 cancelled', '2026-12-01 16:00:00');