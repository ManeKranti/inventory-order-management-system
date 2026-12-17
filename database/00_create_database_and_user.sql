-- =====================================================================
-- File    : database/00_create_database_and_user.sql
-- Purpose : Create the database and a dedicated application user
-- Run as  : MySQL root user (only once)
-- =====================================================================

CREATE DATABASE IF NOT EXISTS inventory_management_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

-- The user is created with a random password. MySQL shows it once in the result of this
-- statement. Copy it, then set it as the environment variable DB_PASSWORD. Never commit it.
CREATE USER IF NOT EXISTS 'ims_user'@'localhost' IDENTIFIED BY RANDOM PASSWORD;

-- The application only needs to read and change data, not create or drop tables
GRANT SELECT, INSERT, UPDATE, DELETE ON inventory_management_db.* TO 'ims_user'@'localhost';

FLUSH PRIVILEGES;