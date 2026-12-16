-- RELOOP database schema (Complete Smart Recycling & Reward Management System)
-- Run with:  mysql -u root -p < database/schema.sql

CREATE DATABASE IF NOT EXISTS reloop CHARACTER SET utf8mb4;
USE reloop;

CREATE TABLE IF NOT EXISTS recycling_stations (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(100) NOT NULL UNIQUE,
    address     VARCHAR(200) NOT NULL,
    area        VARCHAR(80)  NOT NULL,
    open_time   TIME NOT NULL,
    close_time  TIME NOT NULL,
    status      ENUM('ACTIVE','MAINTENANCE','INACTIVE') NOT NULL DEFAULT 'ACTIVE'
);

CREATE TABLE IF NOT EXISTS materials (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    name             VARCHAR(60) NOT NULL UNIQUE,
    description      VARCHAR(255) NULL,
    unit             ENUM('KG','PIECE') NOT NULL,
    points_per_unit  INT NOT NULL CHECK (points_per_unit > 0),
    active           BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS station_materials (
    station_id  INT NOT NULL,
    material_id INT NOT NULL,
    PRIMARY KEY (station_id, material_id),
    FOREIGN KEY (station_id)  REFERENCES recycling_stations(id),
    FOREIGN KEY (material_id) REFERENCES materials(id)
);

CREATE TABLE IF NOT EXISTS users (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    email         VARCHAR(120) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,          -- format: salt:hash (PBKDF2)
    role          ENUM('CUSTOMER','OPERATOR','ADMIN') NOT NULL,
    phone         VARCHAR(20),
    station_id    INT NULL,                       -- only operators have a station
    active        BOOLEAN NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (station_id) REFERENCES recycling_stations(id)
);

CREATE TABLE IF NOT EXISTS wallets (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    customer_id INT NOT NULL UNIQUE,
    balance     INT NOT NULL DEFAULT 0 CHECK (balance >= 0),
    FOREIGN KEY (customer_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS submissions (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    customer_id   INT NOT NULL,
    station_id    INT NOT NULL,
    operator_id   INT NULL,
    status        ENUM('PENDING','VERIFIED','REJECTED') NOT NULL DEFAULT 'PENDING',
    reject_reason VARCHAR(255),
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    verified_at   TIMESTAMP NULL,
    FOREIGN KEY (customer_id) REFERENCES users(id),
    FOREIGN KEY (station_id)  REFERENCES recycling_stations(id),
    FOREIGN KEY (operator_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS submission_items (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    submission_id INT NOT NULL,
    material_id   INT NOT NULL,
    quantity      DECIMAL(10,2) NOT NULL CHECK (quantity > 0),
    points_earned INT NOT NULL DEFAULT 0,
    FOREIGN KEY (submission_id) REFERENCES submissions(id),
    FOREIGN KEY (material_id)   REFERENCES materials(id)
);

CREATE TABLE IF NOT EXISTS rewards (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    name             VARCHAR(120) NOT NULL UNIQUE,
    partner_business VARCHAR(120) NOT NULL,
    description      VARCHAR(255) NOT NULL,
    category         VARCHAR(60)  NOT NULL DEFAULT 'Voucher',
    points_required  INT NOT NULL CHECK (points_required > 0),
    discount_value   VARCHAR(60),
    stock            INT NOT NULL DEFAULT 50,
    active           BOOLEAN NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS reward_redemptions (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    customer_id  INT NOT NULL,
    reward_id    INT NOT NULL,
    points_spent INT NOT NULL CHECK (points_spent > 0),
    voucher_code VARCHAR(40) NOT NULL UNIQUE,
    status       ENUM('COMPLETED','AVAILABLE','EXPIRED') NOT NULL DEFAULT 'COMPLETED',
    redeemed_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (customer_id) REFERENCES users(id),
    FOREIGN KEY (reward_id)   REFERENCES rewards(id)
);

CREATE TABLE IF NOT EXISTS points_transactions (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    wallet_id     INT NOT NULL,
    submission_id INT NULL,
    redemption_id INT NULL,
    points        INT NOT NULL,
    type          ENUM('EARNED','REDEEMED') NOT NULL,
    description   VARCHAR(255) NULL,
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (wallet_id)     REFERENCES wallets(id),
    FOREIGN KEY (submission_id) REFERENCES submissions(id),
    FOREIGN KEY (redemption_id) REFERENCES reward_redemptions(id)
);

CREATE TABLE IF NOT EXISTS seed_history (
    seed_key   VARCHAR(80) PRIMARY KEY,
    applied_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- ---------- Seed reference materials (safe to re-run) ----------
INSERT IGNORE INTO materials (name, description, unit, points_per_unit, active) VALUES
 ('Plastic Bottles', 'Clean PET water & beverage bottles (cap removed)', 'PIECE', 2, TRUE),
 ('Aluminium Cans', 'Crushed or intact beverage aluminium cans', 'PIECE', 3, TRUE),
 ('Paper', 'Dry newspapers, notebooks, and office paper', 'KG', 10, TRUE),
 ('Cardboard', 'Flattened corrugated shipping boxes and cartons', 'KG', 8, TRUE),
 ('Glass Jars', 'Clean food & sauce glass jars without lids', 'PIECE', 4, TRUE),
 ('Glass Bottles', 'Intact glass beverage bottles, sorted by colour', 'PIECE', 4, TRUE),
 ('Steel Cans', 'Rinsed tin and steel food cans', 'PIECE', 3, TRUE),
 ('E-waste', 'Small electronics, cables, chargers, and peripherals', 'PIECE', 15, TRUE),
 ('Plastic', 'Sorted rigid HDPE/LDPE plastic containers & packaging', 'KG', 10, TRUE),
 ('Aluminium', 'Bulk clean aluminium scrap and foil trays', 'KG', 20, TRUE),
 ('Glass', 'Sorted recyclable container glass', 'KG', 6, TRUE),
 ('Metal', 'Clean household ferrous & non-ferrous metal scrap', 'KG', 15, TRUE);

-- ---------- Seed reference stations (safe to re-run) ----------
INSERT IGNORE INTO recycling_stations (name, address, area, open_time, close_time, status) VALUES
 ('GreenMart Central Station', 'Ground Floor Parking, GreenMart', 'City Centre', '08:00:00', '20:00:00', 'ACTIVE'),
 ('FreshBasket Eastside Station', 'Gate 2, FreshBasket Supermarket', 'Model Town', '09:00:00', '21:00:00', 'ACTIVE'),
 ('MetroMart Railway Station', 'Beside MetroMart Entrance', 'Railway Road', '07:30:00', '19:30:00', 'ACTIVE'),
 ('EcoPoint Recycling Hub', 'Unit 7, EcoPoint Industrial Park', 'North District', '09:00:00', '21:00:00', 'ACTIVE'),
 ('Riverside Collection Centre', '45 Riverside Avenue, Near River Bridge', 'Riverside', '07:30:00', '19:30:00', 'ACTIVE'),
 ('City Green Recycling Station', 'Block B, City Green Mall Parking', 'Downtown', '10:00:00', '22:00:00', 'ACTIVE'),
 ('Sustainable Earth Depot', '120 Greenfield Road, Industrial Zone', 'West End', '08:30:00', '19:00:00', 'MAINTENANCE');

-- Map accepted materials dynamically by station & material names
INSERT IGNORE INTO station_materials (station_id, material_id)
SELECT s.id, m.id
FROM recycling_stations s
CROSS JOIN materials m
WHERE NOT (s.name = 'MetroMart Railway Station' AND m.name = 'Glass Jars');
