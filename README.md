# RELOOP: Smart Recycling & Rewards Platform
## College Java Project – CE-4 Final Implementation

RELOOP is a smart recycling platform where citizens bring everyday recyclables (plastic bottles, aluminium cans, paper, cardboard, glass) to community collection kiosks, collection operators inspect and record verified quantities, and a Core Java backend engine calculates and credits reward points to customer digital wallets. Customers can redeem accumulated points for partner rewards (vouchers, discounts), and administrators manage staff, monitor submissions, view analytics, and generate CSV reports.

---

## Table of Contents

1. [Quick Start (Windows PowerShell)](#1-quick-start-windows-powershell)
2. [Database Setup & Seeding](#2-database-setup--seeding)
3. [Demo Accounts](#3-demo-accounts)
4. [Features](#4-features)
5. [API Endpoints](#5-api-endpoints)
6. [Java Class Inventory](#6-java-class-inventory)
7. [Technology Stack](#7-technology-stack)
8. [End-to-End Workflows](#8-end-to-end-workflows)
9. [Testing](#9-testing)
10. [Documentation](#10-documentation)
11. [Known Limitations](#11-known-limitations)

---

## 1. Quick Start (Windows PowerShell)

### Prerequisites:
1. **JDK 17 or higher** installed (`javac -version`)
2. **MySQL 8.0** installed and service running
3. **MySQL Connector/J JAR** in `lib/` (pre-packaged: `lib/mysql-connector-j-8.3.0.jar`)

### Step 1: Initialize Database
```powershell
mysql -u root -p < database/schema.sql
mysql -u root -p reloop < database/migration_eval2.sql
```
*(Enter your MySQL root password when prompted)*

### Step 2: Configure Database Credentials
Edit `config/db.properties` and enter your MySQL password:
```properties
db.url=jdbc:mysql://localhost:3306/reloop
db.user=root
db.password=YOUR_MYSQL_PASSWORD_HERE
```

### Step 3: Compile the Complete Project
```powershell
.\build.ps1
```
Or manually:
```powershell
javac -d out -cp "lib/*" (Get-ChildItem -Recurse src -Filter *.java).FullName
```

### Step 4: Seed Data (optional, recommended for demo)
```powershell
java -cp "out;lib/*" com.reloop.seed.DataSeeder
```

### Step 5: Run the Application
```powershell
java -cp "out;lib/*" com.reloop.Main
```

### Step 6: Open in Web Browser
- **Public Landing Page**: `http://localhost:8080/`
- **Customer Portal**: `http://localhost:8080/customer.html`
- **Operator Verification Desk**: `http://localhost:8080/operator.html`
- **Admin Console**: `http://localhost:8080/admin.html`

---

## 2. Database Setup & Seeding

Two SQL scripts are provided:

| Script | Purpose |
|--------|---------|
| `database/schema.sql` | Creates all core tables (users, wallets, submissions, materials, stations, rewards, redemptions, transactions) with seed data |
| `database/migration_eval2.sql` | Adds Evaluation 2 tables: `staff`, `operator_activity_logs`, extra status values, condition/notes columns |

The `DataSeeder` class inserts demo users, wallets, stations, materials, rewards, submissions, redemptions, and staff records idempotently.

---

## 3. Demo Accounts

The system seeds these test accounts:

| Role | Email | Password |
|------|-------|----------|
| Customer | `customer@reloop.com` | `customer123` |
| Customer | `emma@reloop.com` | `customer123` |
| Operator | `operator@reloop.com` | `operator123` (Station 1) |
| Operator | `vikram@reloop.com` | `operator123` (Station 1) |
| Admin | `admin@reloop.com` | `admin123` |

Additional seeded accounts are visible on the landing page demo-account dropdown.

---

## 4. Features

### Customer
- User registration and login with PBKDF2 password hashing
- Submit recycling drop-off requests (material + quantity + station)
- View recycling submission history (pending, verified, rejected)
- Browse active rewards catalog with point costs
- Redeem points for rewards (with sufficient-balance validation)
- View redemption history with voucher codes
- View wallet balance and transaction history (earned/redeemed)
- View top recyclers leaderboard

### Recycling Station Operator
- View pending submissions at assigned station
- Verify submissions with measured quantities (credits customer wallet)
- Reject submissions with reason
- View personal verification activity history
- View station statistics (pending, verified, rejected counts)

### Admin
- View platform dashboard with key metrics (users, stations, quantity recycled, points distributed)
- Manage station staff (create, edit, delete)
- View top recyclers leaderboard
- Manage materials (add, update points/activation)
- Manage stations (activate/maintenance/inactive)
- Manage rewards catalog (create, update stock/points)
- Toggle user active/inactive status
- Generate CSV reports (submissions, leaderboard, redemptions, monthly statistics)
- View recent submissions monitoring

---

## 5. API Endpoints

| Endpoint | Method | Role | Description |
|----------|--------|------|-------------|
| `/api/auth/register` | POST | Public | Register new user |
| `/api/auth/login` | POST | Public | Authenticate and get session token |
| `/api/auth/me` | GET | Any | Get current user profile |
| `/api/auth/logout` | POST | Any | Logout and invalidate session |
| `/api/stations` | GET | Any | List recycling stations |
| `/api/materials` | GET | Any | List recyclable materials |
| `/api/submissions/create` | POST | Customer | Create recycling submission |
| `/api/submissions/customer` | GET | Customer | Get customer submission history |
| `/api/submissions/pending` | GET | Operator/Admin | Get pending submissions for station |
| `/api/submissions/verify` | POST | Operator/Admin | Verify a submission |
| `/api/submissions/reject` | POST | Operator/Admin | Reject a submission |
| `/api/submissions/station-history` | GET | Operator/Admin | Station verification history |
| `/api/submissions/operator-activity` | GET | Operator/Admin | Operator activity log |
| `/api/wallet/balance` | GET | Customer | Get wallet balance |
| `/api/wallet/transactions` | GET | Customer | Get wallet transaction history |
| `/api/rewards` | GET | Any | List active rewards |
| `/api/rewards/redeem` | POST | Customer | Redeem points for a reward |
| `/api/rewards/redemptions` | GET | Customer/Admin | Get redemption history |
| `/api/admin/overview` | GET | Admin | Admin dashboard data |
| `/api/admin/leaderboard` | GET | Admin | Top customers by points |
| `/api/admin/trend` | GET | Admin | Collection trend (days param) |
| `/api/staff` | GET | Admin | List staff (optionally by station) |
| `/api/staff/create` | POST | Admin | Create staff member |
| `/api/staff/update/{id}` | POST | Admin | Update staff member |
| `/api/staff/delete/{id}` | POST | Admin | Delete staff member |
| `/api/reports/generate` | POST | Admin | Generate CSV report (background) |
| `/api/reports/types` | GET | Admin | List available report types |
| `/api/public/stats` | GET | Public | Public platform statistics |

---

## 6. Java Class Inventory (73 classes)

All classes are actively implemented with full fields, methods, constructors, and real application logic.

### Model Package (`com.reloop.model`)
User, Customer, Operator, Admin, Material, MaterialUnit, RecyclingStation, StationMaterial, Submission, SubmissionItem, SubmissionStatus, Wallet, PointsTransaction, TransactionType, Reward, RewardRedemption, Staff, OperatorActivityLog, UserSession, Role

### Exception Package (`com.reloop.exception`)
ReloopException, DatabaseException, ValidationException, AuthenticationException, ResourceNotFoundException

### DAO Package (`com.reloop.dao`)
DBConnection, UserDAO, MaterialDAO, StationDAO, SubmissionDAO, SubmissionItemDAO, WalletDAO, TransactionDAO, AuditDAO, RewardDAO, RedemptionDAO, StaffDAO, OperatorActivityLogDAO

### Service Package (`com.reloop.service`)
PointsCalculator, WeightValidator, SessionManager, AuthService, RecyclingService, SubmissionVerifier, WalletService, AdminService, RewardService, StaffService, CSVReportService

### Handler Package (`com.reloop.handler`)
BaseHttpHandler, StaticFileHandler, AuthHandler, StationHandler, MaterialHandler, SubmissionHandler, WalletHandler, RewardHandler, AdminHandler, StaffHandler, CSVReportHandler, PublicStatsHandler

### Util Package (`com.reloop.util`)
Result, PasswordUtil, InputValidator, StringParseUtil, JsonUtil, ResponseBuilder

### Seed Package (`com.reloop.seed`)
DataSeeder

### Server Package (`com.reloop.server`)
HttpServerApp

### Main & Test
Main, TestEvaluation1, TestEvaluation2

---

## 7. Technology Stack

| Component | Technology | Rationale |
|-----------|------------|-----------|
| **Backend** | Core Java SE (JDK 17/21/26) | 100% Core Java. Zero Spring Boot, zero Hibernate, zero Python, zero Node.js. |
| **HTTP Layer** | `com.sun.net.httpserver.HttpServer` | Built into standard Java SE runtime. Zero third-party web frameworks. |
| **Database** | MySQL 8.0 with JDBC | Normalized relational schema, foreign keys, ACID transactions via `setAutoCommit(false)`. |
| **Security** | PBKDF2WithHmacSHA256 | 16-byte random salt per password, stored as `salt:hash`. |
| **JSON** | Pure Standard Java (`JsonUtil.java`) | Zero-dependency JSON serializer/parser using StringBuilder and collections. |
| **Concurrency** | `ExecutorService`, `ConcurrentHashMap` | Thread-safe session registry, background CSV report generation via thread pool. |
| **Collections** | `ArrayList`, `HashMap`, `HashSet`, `TreeMap`, `PriorityQueue`, `ConcurrentHashMap` | Used throughout services for analytics, leaderboard, deduplication, grouping. |
| **Streams/Lambdas** | `stream()`, `filter()`, `map()`, `sorted()`, `Collectors` | Used in AdminService for leaderboard and material grouping analytics. |
| **Frontend** | HTML5, CSS3, Vanilla JavaScript | Modern design system: Forest Green, Ivory, Champagne Gold. |
| **File/CSV** | `java.nio.file`, `BufferedWriter` | Character-by-character CSV escaping (zero regex). |

**Strict Restrictions:**
- **No regular expressions anywhere** — no `Pattern`, `Matcher`, `String.matches()`, `String.replaceAll()`, or regex-based `String.split()`. Email/phone validation and CSV parsing use `charAt()`, `indexOf()`, `substring()`, `contains()`, and manual loops.
- **No hardcoded credentials in documentation** — database password must be set in `config/db.properties` by the user.

---

## 8. End-to-End Workflows

### Customer Recycling Workflow
1. Customer registers/logs in at `customer.html`
2. Clicks "Submit Recycling" — selects station, material, quantity
3. Backend creates submission as `PENDING`, stores line items in MySQL
4. Customer sees submission in "Recent Submissions" with status `Pending`
5. Operator verifies submission — wallet is credited, status becomes `VERIFIED`
6. Customer sees updated wallet balance and transaction history

### Customer Reward Redemption Workflow
1. Customer browses rewards catalog at `customer.html`
2. Clicks "Redeem" on a reward — confirms sufficient points
3. Backend executes JDBC transaction: debits wallet, decrements reward stock, creates redemption record with voucher code
4. Customer sees voucher code and redemption in "My Redemptions"
5. Wallet transaction history shows `REDEEMED` entry

### Operator Verification Workflow
1. Operator logs in at `operator.html`
2. Sees pending submissions at their assigned station
3. Clicks "Verify" — enters measured weight/quantity
4. Backend calculates points, verifies submission, credits customer wallet
5. Operator activity log records the verification
6. Submission moves to `VERIFIED` status

### Admin Management Workflow
1. Admin logs in at `admin.html`
2. Views dashboard metrics (users, stations, quantity recycled, points distributed)
3. Manages staff (create/edit/delete station personnel)
4. Views leaderboard of top recyclers
5. Generates CSV reports for submissions, leaderboard, redemptions, or monthly statistics
6. Monitors recent submissions across all stations

---

## 9. Testing

Two test suites are included:

### TestEvaluation1 (Core Component Verification)
Tests: PasswordUtil PBKDF2 hashing, InputValidator rules, PointsCalculator math, WeightValidator thresholds, JsonUtil serialization, OOP polymorphism.

```powershell
java -cp "out;lib/*" com.reloop.test.TestEvaluation1
```

### TestEvaluation2 (Business Logic Verification — 21 tests)
Tests: Points calculation, input validation (email/password/phone/quantity), weight validation, password security, Result generic wrapper, OOP polymorphism, all enum types, model classes (SubmissionItem, Submission, Wallet, PointsTransaction, RewardRedemption, Reward, OperatorActivityLog, Staff, Customer), insufficient-points and duplicate-prevention logic, JsonUtil serialization.

```powershell
java -cp "out;lib/*" com.reloop.test.TestEvaluation2
```

**Note on JUnit:** JUnit Jupiter jars are not present in the `lib/` directory. Tests use plain Java assertions (same pattern as TestEvaluation1). To add JUnit 5, place `junit-jupiter-api.jar` and `junit-jupiter-engine.jar` in `lib/` and use the `junit-platform-console-standalone-1.10.2.jar` already present to run them.

All tests pass: 6 (Eval 1) + 21 (Eval 2) = 27 passed, 0 failed.

---

## 10. Documentation

| Document | Path | Description |
|----------|------|-------------|
| Architecture | `docs/ARCHITECTURE.md` | Layered architecture, packages, design patterns, OOP principles |
| Data Flow | `docs/DATA_FLOW.md` | Request/response flow for each role, database transaction flow |
| Database | `docs/DATABASE.md` | Schema, tables, relationships, seed data, migration |
| Testing | `docs/TESTING.md` | Test suites, how to run, test coverage, known limitations |
| User Guide | `docs/USER_GUIDE.md` | Step-by-step instructions for each role |

---

## 11. Known Limitations

1. **MySQL dependency** — The application requires a running MySQL 8.0 instance. No embedded database fallback.
2. **In-memory sessions** — Sessions are stored in `ConcurrentHashMap` and are lost on server restart. No persistent session store.
3. **Single file upload** — Customer submissions support one material type per line item; multiple items are supported but each requires a separate API line item entry.
4. **No file attachment** — Submissions do not support photo uploads of materials.
5. **CSV reports** — Generated on the server filesystem; file path is logged to server console (not downloadable via browser).
6. **JUnit dependency** — JUnit Jupiter not included; tests use assertion-based approach.

---

**Built for CE-4 Programming in Java course project viva — 17 December 2026.**
