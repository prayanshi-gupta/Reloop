# RELOOP Data Flow

This document describes how data flows through the system for each user role, including the HTTP endpoints, service methods, DAO operations, and database tables involved.

---

## 1. Customer Registration

```
Browser (POST /api/auth/register)
    │
    ▼
AuthHandler.handle()  →  validates role ≠ null
    │
    ▼
AuthService.register()
    │  ├─ InputValidator.validateRegistration()  (name, email, password, role)
    │  ├─ UserDAO.findByEmail()  →  reject if email exists
    │  ├─ PasswordUtil.hashPassword()  →  PBKDF2 salt:hash
    │  ├─ JDBC Transaction (setAutoCommit false)
    │  │    ├─ UserDAO.create()  →  INSERT INTO users
    │  │    └─ WalletDAO.create()  →  INSERT INTO wallets (customer only)
    │  └─ con.commit()
    │
    ▼
SessionManager.createSession()  →  UUID token, ConcurrentHashMap store
    │
    ▼
JSON response: { success: true, data: { token, userId, name, email, role } }
```

**Tables:** `users`, `wallets`

---

## 2. Customer Login

```
Browser (POST /api/auth/login)
    │
    ▼
AuthService.login()
    │  ├─ UserDAO.findByEmail()
    │  ├─ PasswordUtil.verifyPassword()  →  constant-time comparison
    │  └─ SessionManager.createSession()
    │
    ▼
JSON response with session token
```

**Tables:** `users`

---

## 3. Customer Submit Recycling

```
Browser (POST /api/submissions/create)
    │  body: { stationId, items: [{materialId, quantity}] }
    ▼
SubmissionHandler.handleCreate()
    │
    ▼
RecyclingService.createSubmission()
    │  ├─ StationDAO.findById()  →  station must be ACTIVE
    │  ├─ JDBC Transaction
    │  │    ├─ SubmissionDAO.create()  →  INSERT INTO submissions (PENDING)
    │  │    ├─ For each item:
    │  │    │    ├─ MaterialDAO.findById()  →  validate material active
    │  │    │    ├─ SubmissionItemDAO.create()  →  INSERT INTO submission_items
    │  │    └─ con.commit()
    │
    ▼
JSON response with submission object
```

**Tables:** `submissions`, `submission_items`

---

## 4. Operator Verify/Reject Submission

```
Browser (POST /api/submissions/verify or /reject)
    │  body: { submissionId, items:[{materialId, quantity}], reason }
    ▼
SubmissionHandler.handleVerify() / handleReject()
    │
    ▼
SubmissionVerifier.verifySubmission() / rejectSubmission()
    │  ├─ SubmissionDAO.findById()  →  must be PENDING
    │  ├─ Station authorization check  →  operator's station matches submission's station
    │  ├─ WeightValidator.validate()  →  quantity > 0
    │  ├─ PointsCalculator.calculatePoints()  →  qty * pointsPerUnit
    │  ├─ JDBC Transaction
    │  │    ├─ SubmissionItemDAO.deleteBySubmissionId()  →  clear old items
    │  │    ├─ SubmissionItemDAO.create()  →  insert verified items
    │  │    ├─ SubmissionDAO.updateStatus()  →  VERIFIED / REJECTED
    │  │    ├─ WalletDAO.creditPoints()  →  UPDATE wallets SET balance = balance + points
    │  │    ├─ TransactionDAO.create()  →  INSERT INTO points_transactions (EARNED)
    │  │    ├─ OperatorActivityLogDAO.create()  →  INSERT INTO operator_activity_logs
    │  │    └─ con.commit()
    │
    ▼
JSON response: points awarded
```

**Tables:** `submissions`, `submission_items`, `wallets`, `points_transactions`, `operator_activity_logs`

---

## 5. Customer Reward Redemption

```
Browser (POST /api/rewards/redeem)
    │  body: { rewardId }
    ▼
RewardService.redeemReward()
    │  ├─ RewardDAO.findById()  →  reward exists, active, stock > 0
    │  ├─ JDBC Transaction
    │  │    ├─ WalletDAO.findByCustomerId()  →  check balance >= points_required
    │  │    ├─ WalletDAO.debitPoints()  →  UPDATE wallets SET balance = balance - points
    │  │    ├─ RewardDAO.decrementStock()  →  UPDATE rewards SET stock = stock - 1
    │  │    ├─ RedemptionDAO.create()  →  INSERT INTO reward_redemptions (voucher code)
    │  │    ├─ TransactionDAO.create()  →  INSERT INTO points_transactions (REDEEMED)
    │  │    └─ con.commit()
    │
    ▼
JSON response: redemption with voucher code
```

**Tables:** `rewards`, `wallets`, `reward_redemptions`, `points_transactions`

---

## 6. Customer View Wallet & Transactions

```
Browser (GET /api/wallet/balance or /api/wallet/transactions)
    ▼
WalletService.getWalletByCustomerId() / getTransactions()
    │  ├─ WalletDAO.findByCustomerId()  →  SELECT FROM wallets
    │  └─ TransactionDAO.findByWalletId()  →  SELECT FROM points_transactions
    │
    ▼
JSON response
```

**Tables:** `wallets`, `points_transactions`

---

## 7. Customer View Redemptions

```
Browser (GET /api/rewards/redemptions)
    ▼
RewardService.getCustomerRedemptions()
    │  └─ RedemptionDAO.findByCustomerId()  →  JOIN rewards, users
    │
    ▼
JSON response
```

**Tables:** `reward_redemptions`, `rewards`, `users`

---

## 8. Customer View Leaderboard

```
Browser (GET /api/admin/leaderboard)
    ▼
AdminService.getTopCustomersByPoints()
    │  ├─ UserDAO.findAll()  →  all users
    │  ├─ Java Stream: filter Customer, distinct by HashSet,
    │  │    sort by currentPointsBalance descending, limit 50
    │  └─ Collect to ArrayList with rank assignment
    │
    ▼
JSON response: ranked customer list
```

**Tables:** `users`, `wallets` (via Customer.currentPointsBalance)

---

## 9. Operator View Pending Submissions

```
Browser (GET /api/submissions/pending)
    ▼
RecyclingService.getPendingSubmissionsForStation()
    │  └─ SubmissionDAO.findPendingByStationId()  →  status = 'PENDING'
    │
    ▼
JSON response: pending submissions with items
```

**Tables:** `submissions`, `submission_items`

---

## 10. Operator View Verification History

```
Browser (GET /api/submissions/operator-activity)
    ▼
OperatorActivityLogDAO.findRecent(100)
    │  └─ SELECT FROM operator_activity_logs JOIN users
    │  (filtered by operatorId if not admin)
    │
    ▼
JSON response: activity log entries
```

**Tables:** `operator_activity_logs`, `users`

---

## 11. Admin Dashboard

```
Browser (GET /api/admin/overview)
    ▼
AdminService.getAdminDashboardData()
    │  ├─ AuditDAO.getSystemOverview()  →  KPI counts
    │  ├─ StationDAO.getStationSummaries()
    │  ├─ UserDAO.findAll()
    │  ├─ MaterialDAO.findAll()
    │  ├─ RewardDAO.findAll()
    │  ├─ RedemptionDAO.findRecentAll(25)
    │  └─ SubmissionDAO.getDailyCollectionTrend(30)
    │
    ▼
JSON response: aggregated dashboard data
```

**Tables:** `users`, `recycling_stations`, `materials`, `rewards`, `reward_redemptions`, `submissions`, `submission_items`

---

## 12. Admin Staff Management

```
Browser (GET/POST /api/staff*)
    ▼
StaffHandler → StaffService → StaffDAO
    │  ├─ getAllStaff()  →  SELECT FROM staff
    │  ├─ createStaff()  →  INSERT INTO staff (validated)
    │  ├─ updateStaff()  →  UPDATE staff
    │  └─ deleteStaff()  →  DELETE FROM staff
    │
    ▼
JSON response
```

**Tables:** `staff`

---

## 13. CSV Report Generation

```
Browser (POST /api/reports/generate)
    │  body: { type: "submissions|leaderboard|redemptions|monthly_statistics" }
    ▼
CSVReportHandler → CSVReportService.generateAsync()
    │  ├─ ExecutorService.submit()  →  background thread pool (2 threads)
    │  │    ├─ CSVReportService.generate()  →  Files.createDirectories, BufferedWriter
    │  │    │    ├─ Submissions: SubmissionDAO.findRecentAll + SubmissionItemDAO
    │  │    │    ├─ Leaderboard: AdminService.getTopCustomersByPoints
    │  │    │    ├─ Redemptions: RedemptionDAO.findRecentAll
    │  │    │    └─ Monthly: AdminService.getMonthlyRecyclingStatistics
    │  │    └─ CSV character-by-character escaping (no regex)
    │  └─ Callback: log result to server console
    │
    ▼
HTTP 200: { status: "started", type: "..." }
```

**Tables:** All (read-only report generation)
**Files:** `reports/reloop_<type>_<timestamp>.csv`

---

## 14. Database Transaction Flow (ACID)

All multi-table operations follow this pattern:

```
Connection con = DBConnection.getConnection()
con.setAutoCommit(false)
try:
    DAO operation 1 (INSERT/UPDATE)
    DAO operation 2 (INSERT/UPDATE)
    DAO operation 3 (INSERT/UPDATE)
    con.commit()
catch SQLException:
    con.rollback()
    throw DatabaseException
finally:
    con.setAutoCommit(true)  (restored)
con.close()  (try-with-resources)
```

**Transaction boundaries:**
- `AuthService.register()` — user + wallet creation
- `RecyclingService.createSubmission()` — submission + items
- `SubmissionVerifier.verifySubmission()` — items + status + wallet + transaction + activity log
- `SubmissionVerifier.rejectSubmission()` — status + activity log
- `RewardService.redeemReward()` — wallet debit + stock decrement + redemption + transaction

---

## 15. No Duplicate Processing Prevention

- **Submission status check:** `SubmissionVerifier` rejects submissions that are not `PENDING` (already VERIFIED or REJECTED)
- **Operator activity log:** Every verification/rejection is recorded in `operator_activity_logs` with operator ID, submission ID, action, and details — providing an audit trail
- **Voucher code uniqueness:** `reward_redemptions.voucher_code` has UNIQUE constraint; `RewardService.generateVoucherCode()` generates random codes to minimize collision
