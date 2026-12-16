# RELOOP Database

## Overview

RELOOP uses **MySQL 8.0** with a normalized relational schema. All access is via JDBC `PreparedStatement`. Two SQL scripts manage the schema:

- `database/schema.sql` — Core schema (Evaluation 1) with seed data
- `database/migration_eval2.sql` — Evaluation 2 additions (staff, activity logs, status enum changes)

---

## Connection Configuration

Edit `config/db.properties`:

```properties
db.url=jdbc:mysql://localhost:3306/reloop
db.user=root
db.password=YOUR_MYSQL_PASSWORD_HERE
```

`DBConnection` reads this file via `FileInputStream` + `java.util.Properties` and returns `java.sql.Connection` objects.

---

## Schema (Core Tables)

### `users`
Platform accounts for all three roles.

| Column | Type | Constraints |
|--------|------|-------------|
| id | INT | PK, AI |
| name | VARCHAR(100) | NOT NULL |
| email | VARCHAR(120) | NOT NULL, UNIQUE |
| password_hash | VARCHAR(255) | NOT NULL (format: salt:hash PBKDF2) |
| role | ENUM | 'CUSTOMER','OPERATOR','ADMIN' NOT NULL |
| phone | VARCHAR(20) | NULL |
| station_id | INT | NULL, FK → recycling_stations(id) (operators only) |
| active | BOOLEAN | NOT NULL DEFAULT TRUE |
| created_at | TIMESTAMP | DEFAULT CURRENT_TIMESTAMP |

### `recycling_stations`
Collection kiosk locations.

| Column | Type | Constraints |
|--------|------|-------------|
| id | INT | PK, AI |
| name | VARCHAR(100) | NOT NULL, UNIQUE |
| address | VARCHAR(200) | NOT NULL |
| area | VARCHAR(80) | NOT NULL |
| open_time | TIME | NOT NULL |
| close_time | TIME | NOT NULL |
| status | ENUM | 'ACTIVE','MAINTENANCE','INACTIVE' DEFAULT 'ACTIVE' |

### `materials`
Accepted recyclable material types with point rates.

| Column | Type | Constraints |
|--------|------|-------------|
| id | INT | PK, AI |
| name | VARCHAR(60) | NOT NULL, UNIQUE |
| description | VARCHAR(255) | NULL |
| unit | ENUM | 'KG','PIECE' NOT NULL |
| points_per_unit | INT | NOT NULL, CHECK > 0 |
| active | BOOLEAN | NOT NULL DEFAULT TRUE |

### `station_materials`
Junction table mapping stations to accepted materials.

| Column | Type | Constraints |
|--------|------|-------------|
| station_id | INT | PK, FK → recycling_stations(id) |
| material_id | INT | PK, FK → materials(id) |

### `wallets`
Customer reward point balances.

| Column | Type | Constraints |
|--------|------|-------------|
| id | INT | PK, AI |
| customer_id | INT | NOT NULL, UNIQUE, FK → users(id) |
| balance | INT | NOT NULL DEFAULT 0, CHECK >= 0 |

### `submissions`
Customer drop-off requests.

| Column | Type | Constraints |
|--------|------|-------------|
| id | INT | PK, AI |
| customer_id | INT | NOT NULL, FK → users(id) |
| station_id | INT | NOT NULL, FK → recycling_stations(id) |
| operator_id | INT | NULL, FK → users(id) |
| status | ENUM | 'PENDING','UNDER_REVIEW','VERIFIED','REJECTED' DEFAULT 'PENDING' |
| reject_reason | VARCHAR(255) | NULL |
| material_condition | VARCHAR(80) | NULL (Eval 2) |
| verification_notes | VARCHAR(255) | NULL (Eval 2) |
| created_at | TIMESTAMP | DEFAULT CURRENT_TIMESTAMP |
| verified_at | TIMESTAMP | NULL |

### `submission_items`
Line items within a submission.

| Column | Type | Constraints |
|--------|------|-------------|
| id | INT | PK, AI |
| submission_id | INT | NOT NULL, FK → submissions(id) |
| material_id | INT | NOT NULL, FK → materials(id) |
| quantity | DECIMAL(10,2) | NOT NULL, CHECK > 0 |
| points_earned | INT | NOT NULL DEFAULT 0 |

### `rewards`
Partner reward catalog.

| Column | Type | Constraints |
|--------|------|-------------|
| id | INT | PK, AI |
| name | VARCHAR(120) | NOT NULL, UNIQUE |
| partner_business | VARCHAR(120) | NOT NULL |
| description | VARCHAR(255) | NOT NULL |
| category | VARCHAR(60) | NOT NULL DEFAULT 'Voucher' |
| points_required | INT | NOT NULL, CHECK > 0 |
| discount_value | VARCHAR(60) | NULL |
| stock | INT | NOT NULL DEFAULT 50 |
| active | BOOLEAN | NOT NULL DEFAULT TRUE |
| created_at | TIMESTAMP | DEFAULT CURRENT_TIMESTAMP |

### `reward_redemptions`
Completed customer redemptions.

| Column | Type | Constraints |
|--------|------|-------------|
| id | INT | PK, AI |
| customer_id | INT | NOT NULL, FK → users(id) |
| reward_id | INT | NOT NULL, FK → rewards(id) |
| points_spent | INT | NOT NULL, CHECK > 0 |
| voucher_code | VARCHAR(40) | NOT NULL, UNIQUE |
| status | ENUM | 'COMPLETED','AVAILABLE','EXPIRED' DEFAULT 'COMPLETED' |
| redeemed_at | TIMESTAMP | DEFAULT CURRENT_TIMESTAMP |

### `points_transactions`
Audit ledger for wallet balance changes.

| Column | Type | Constraints |
|--------|------|-------------|
| id | INT | PK, AI |
| wallet_id | INT | NOT NULL, FK → wallets(id) |
| submission_id | INT | NULL, FK → submissions(id) |
| redemption_id | INT | NULL, FK → reward_redemptions(id) |
| points | INT | NOT NULL |
| type | ENUM | 'EARNED','REDEEMED' NOT NULL |
| description | VARCHAR(255) | NULL |
| created_at | TIMESTAMP | DEFAULT CURRENT_TIMESTAMP |

### `seed_history`
Tracks applied seed keys for idempotent re-seeding.

| Column | Type | Constraints |
|--------|------|-------------|
| seed_key | VARCHAR(80) | PK |
| applied_at | TIMESTAMP | DEFAULT CURRENT_TIMESTAMP |

---

## Evaluation 2 Tables

### `staff`
Station personnel managed by admin.

| Column | Type | Constraints |
|--------|------|-------------|
| id | INT | PK, AI |
| name | VARCHAR(100) | NOT NULL |
| role_title | VARCHAR(80) | NOT NULL |
| station_id | INT | NOT NULL, FK → recycling_stations(id) |
| phone | VARCHAR(20) | NOT NULL |
| shift_info | VARCHAR(80) | NOT NULL |
| active | BOOLEAN | NOT NULL DEFAULT TRUE |
| created_at | TIMESTAMP | DEFAULT CURRENT_TIMESTAMP |

Indexes: `idx_staff_station`, `idx_staff_active`

### `operator_activity_logs`
Audit trail of operator verify/reject actions.

| Column | Type | Constraints |
|--------|------|-------------|
| id | INT | PK, AI |
| operator_id | INT | NOT NULL, FK → users(id) |
| submission_id | INT | NOT NULL, FK → submissions(id) |
| action | VARCHAR(40) | NOT NULL ('VERIFY'/'REJECT') |
| details | VARCHAR(255) | NULL |
| created_at | TIMESTAMP | DEFAULT CURRENT_TIMESTAMP |

Indexes: `idx_activity_operator`, `idx_activity_submission`, `idx_activity_created`

---

## Seed Data

Running `database/schema.sql` seeds:
- 12 materials (plastic, paper, cardboard, glass, metal, e-waste, etc.)
- 7 recycling stations (6 ACTIVE, 1 MAINTENANCE)
- Station-material mappings

Running `java -cp "out;lib/*" com.reloop.seed.DataSeeder` seeds:
- 31 users (customers, operators, admins) with PBKDF2 password hashes
- 20+ customer wallets
- 55 submissions (verified, pending, rejected)
- 14 rewards
- 18 reward redemptions
- 50 points transactions
- 6 staff members

Default demo accounts:
- `customer@reloop.com` / `customer123` (Customer)
- `operator@reloop.com` / `operator123` (Operator, Station 1)
- `admin@reloop.com` / `admin123` (Admin)

---

## Running Migrations

```powershell
# Core schema
mysql -u root -p < database/schema.sql

# Evaluation 2 migration (safe to re-run)
mysql -u root -p reloop < database/migration_eval2.sql
```

The migration uses `CREATE TABLE IF NOT EXISTS` and a stored procedure to conditionally add columns only if missing — it is idempotent.

---

## Integrity

- All foreign keys enforced by InnoDB
- `wallets.balance` has CHECK constraint >= 0
- `rewards.points_required` and `materials.points_per_unit` have CHECK > 0
- `submission_items.quantity` has CHECK > 0
- `reward_redemptions.voucher_code` is UNIQUE (prevents duplicate vouchers)
- `users.email` is UNIQUE (prevents duplicate accounts)
