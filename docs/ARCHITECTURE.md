# RELOOP Architecture

## Overview

RELOOP follows a layered, n-tier architecture built entirely in Core Java SE. The application consists of a built-in Java HTTP server (`com.sun.net.httpserver.HttpServer`) that exposes RESTful JSON APIs and serves static HTML/CSS/JS frontend assets. All persistence is handled via JDBC against a MySQL 8.0 database.

There is no Spring Boot, no Hibernate, no third-party web framework — just standard Java SE APIs.

---

## Layered Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                      Presentation Layer                      │
│  (index.html, customer.html, operator.html, admin.html)     │
│  Vanilla JS + CSS, browser-based SPAs consuming JSON APIs   │
└─────────────────────────────────────────────────────────────┘
                              ▲ HTTP/JSON (REST)
┌─────────────────────────────────────────────────────────────┐
│                      Handler Layer                           │
│  com.reloop.handler.* — BaseHttpHandler + concrete handlers │
│  • AuthHandler, StationHandler, MaterialHandler             │
│  • SubmissionHandler, WalletHandler, RewardHandler          │
│  • AdminHandler, StaffHandler, CSVReportHandler             │
│  • PublicStatsHandler                                       │
│  CORS, Bearer token auth, JSON request/response             │
└─────────────────────────────────────────────────────────────┘
                              ▲
┌─────────────────────────────────────────────────────────────┐
│                      Service Layer                           │
│  com.reloop.service.* — Business logic orchestrator          │
│  • AuthService, RecyclingService, SubmissionVerifier        │
│  • WalletService, RewardService, AdminService               │
│  • StaffService, CSVReportService, SessionManager           │
│  • PointsCalculator, WeightValidator                        │
│  JDBC transactions, validation, business rules              │
└─────────────────────────────────────────────────────────────┘
                              ▲
┌─────────────────────────────────────────────────────────────┐
│                      DAO Layer                               │
│  com.reloop.dao.* — Data Access Objects                      │
│  PreparedStatement-based CRUD, transactional Connection     │
│  passing for multi-table atomic operations                  │
└─────────────────────────────────────────────────────────────┘
                              ▲
┌─────────────────────────────────────────────────────────────┐
│                      Model Layer                             │
│  com.reloop.model.* — POJOs / domain entities                │
│  User, Customer, Operator, Admin, Material, Submission,     │
│  Wallet, Reward, Staff, OperatorActivityLog, etc.           │
└─────────────────────────────────────────────────────────────┘
                              ▲
┌─────────────────────────────────────────────────────────────┐
│                      Utility Layer                           │
│  com.reloop.util.* — Cross-cutting helpers                   │
│  Result<T>, PasswordUtil, InputValidator, StringParseUtil,  │
│  JsonUtil, ResponseBuilder                                   │
└─────────────────────────────────────────────────────────────┘
```

---

## Package Responsibilities

### `com.reloop.model`
Domain entities and value objects. Demonstrates **OOP inheritance**: `User` is an abstract base class extended by `Customer`, `Operator`, and `Admin`, each overriding `getDashboardType()`. Enums (`Role`, `SubmissionStatus`, `MaterialUnit`, `TransactionType`) provide type-safe constants.

### `com.reloop.exception`
Custom checked exceptions extending a common `ReloopException` base: `DatabaseException`, `ValidationException`, `AuthenticationException`, `ResourceNotFoundException`. Enables granular error handling without exposing raw `SQLException` to handlers.

### `com.reloop.dao`
Data Access Objects using **JDBC `PreparedStatement`** for all SQL operations. DAOs accept an optional `Connection` parameter so multiple DAO operations can participate in a single JDBC transaction (ACID commit/rollback). `DBConnection` reads `config/db.properties` via `FileInputStream` + `Properties`.

### `com.reloop.service`
Business logic orchestrator. Coordinates multiple DAOs within transactions:
- `SubmissionVerifier` — verify/reject with wallet credit + activity logging in one transaction
- `RewardService` — atomic reward redemption (debit wallet + decrement stock + create redemption) in one transaction
- `AuthService` — registration with user + wallet creation in one transaction
- `AdminService` — analytics using Java Streams, lambdas, `HashMap`, `TreeMap`, `PriorityQueue`
- `CSVReportService` — background CSV generation via `ExecutorService` thread pool

### `com.reloop.handler`
HTTP handlers extending `BaseHttpHandler`. Route API paths, extract Bearer tokens, enforce role-based access control (Customer/Operator/Admin), serialize JSON responses.

### `com.reloop.util`
Cross-cutting utilities:
- `Result<T>` — generic result wrapper (success/error without throwing exceptions)
- `PasswordUtil` — PBKDF2WithHmacSHA256 hashing with per-password salt
- `InputValidator` + `StringParseUtil` — regex-free validation using `charAt()`, `indexOf()`, `substring()`
- `JsonUtil` — zero-dependency JSON serializer/parser

### `com.reloop.seed`
`DataSeeder` — idempotent database seeder that inserts demo users, stations, materials, rewards, submissions, redemptions, and staff using ACID transactions.

---

## Key Design Patterns & Java Concepts

| Concept | Implementation |
|---------|---------------|
| **OOP Inheritance** | `User` (abstract) → `Customer`, `Operator`, `Admin`; polymorphic `getDashboardType()` |
| **Generics** | `Result<T>` generic result wrapper used by all services |
| **Collections** | `ArrayList`, `HashMap`, `HashSet`, `TreeMap`, `PriorityQueue`, `ConcurrentHashMap` |
| **Streams & Lambdas** | `AdminService.getTopCustomersByPoints()` uses `stream().filter().sorted().collect()` |
| **Concurrency** | `SessionManager` uses `ConcurrentHashMap`; `CSVReportService` uses `ExecutorService` (fixed thread pool of 2) |
| **JDBC** | `PreparedStatement` everywhere, `Connection` passing for multi-DAO transactions |
| **Transactions** | `con.setAutoCommit(false)`, `con.commit()`, `con.rollback()` in `SubmissionVerifier`, `RewardService`, `RecyclingService`, `AuthService` |
| **Exception Handling** | Checked custom exceptions, try-with-resources for `Connection`/`PreparedStatement`/`ResultSet` |
| **File I/O / CSV** | `java.nio.file.Files`, `BufferedWriter`; character-by-character CSV escaping (zero regex) |

---

## No-Regex Rule

The project strictly avoids all regular expressions:
- No `java.util.regex.Pattern` or `Matcher`
- No `String.matches()`, `String.replaceAll()`, `String.split(regex)`
- Email validation (`StringParseUtil.isValidEmail`) uses `charAt()`, `indexOf()`, `substring()`, `contains()`
- Phone validation uses `charAt()` + `Character.isDigit()`
- CSV escaping uses `charAt()` and `StringBuilder`

---

## Entry Point

`com.reloop.Main` is the application entry point. It:
1. Verifies MySQL connectivity via `DBConnection`
2. Runs `DataSeeder` to ensure demo data exists
3. Starts `HttpServerApp` on port 8080 with a fixed thread pool of 10
