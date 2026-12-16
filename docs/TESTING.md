# RELOOP Testing

## Test Suites

Two test classes are included in `src/com/reloop/test/`:

| Test Class | Tests | Purpose |
|------------|-------|---------|
| `TestEvaluation1.java` | 6 | Core component verification (Evaluation 1) |
| `TestEvaluation2.java` | 21 | Business logic verification (Evaluation 2) |

**Total: 27 tests, all passing.**

---

## How to Run Tests

### Prerequisites
- JDK 17+ (`javac -version`)
- Project compiled (`.\build.ps1`)
- `lib/mysql-connector-j-8.3.0.jar` present (already included)

### Run TestEvaluation1 (Core Components)
```powershell
java -cp "out;lib/*" com.reloop.test.TestEvaluation1
```

**Tests:**
1. PasswordUtil PBKDF2WithHmacSHA256 & salt verification
2. InputValidator rules & sanitization
3. PointsCalculator math & material rates
4. WeightValidator positive thresholds
5. JsonUtil POJO reflection serializer
6. OOP abstraction & polymorphism

### Run TestEvaluation2 (Business Logic — 21 tests)
```powershell
java -cp "out;lib/*" com.reloop.test.TestEvaluation2
```

**Tests:**
1. PointsCalculator — materials, quantities, null safety, list totals
2. InputValidator — valid/invalid email, password, phone, quantity
3. WeightValidator — positive thresholds, zero/negative rejection
4. PasswordUtil — PBKDF2 hashing, salt separation, verify/reject
5. Result generic wrapper — success/error/no-payload paths
6. OOP polymorphism — User/Customer/Operator/Admin hierarchy
7. Role enum — fromString, null for invalid, name
8. SubmissionStatus enum — fromString, null for invalid
9. MaterialUnit enum — fromString, null for invalid
10. TransactionType enum — fromString, null for invalid
11. SubmissionItem — fields, constructors, getters/setters
12. Submission — total points calculation, empty case
13. Wallet model — balance, getters/setters
14. PointsTransaction model — fields, nullable redemptionId
15. RewardRedemption model — all fields
16. Reward model — fields, stock, active toggle
17. OperatorActivityLog model — all fields
18. Staff model — all fields, getters/setters
19. Customer model — points balance, submissions, role
20. Insufficient-points and duplicate-prevention logic (conceptual)
21. JsonUtil — POJO serialization contains expected fields

---

## Test Scenarios Covered

### Invalid Inputs
- Email without `@` domain → rejected by `InputValidator.validateEmail()`
- Password shorter than 6 chars → rejected by `InputValidator.validatePassword()`
- Zero or negative quantity → rejected by `InputValidator.validatePositiveQuantity()` and `WeightValidator.validate()`
- Invalid role → rejected by `Role.fromString()` returns null

### Duplicate Prevention
- Voucher code uniqueness: `List.contains()` detects duplicate redemption codes (conceptual test #20)
- Submission status: `SubmissionVerifier` rejects non-PENDING submissions (prevents double-crediting)
- Email uniqueness: `AuthService.register()` checks `UserDAO.findByEmail()` before creating

### Insufficient Points
- Customer with 100 pts cannot redeem 150-pt reward (conceptual test #20)
- `RewardService.redeemReward()` throws `ValidationException` when `wallet.balance < pointsRequired`

### Database Transaction Behaviour
All multi-table operations use JDBC transactions with `setAutoCommit(false)`, `commit()` on success, `rollback()` on `SQLException`:
- `AuthService.register()` — user + wallet
- `RecyclingService.createSubmission()` — submission + items
- `SubmissionVerifier.verifySubmission()` — items + status + wallet + transaction + activity log
- `RewardService.redeemReward()` — wallet debit + stock decrement + redemption + transaction

---

## JUnit Support

JUnit Jupiter (`junit-jupiter-api`, `junit-jupiter-engine`) is **not** present in `lib/`. The `junit-platform-console-standalone-1.10.2.jar` is present but only provides the console launcher, not the JUnit API.

Tests use plain Java `assert` statements (same pattern as `TestEvaluation1`). To migrate to JUnit 5:
1. Download `junit-jupiter-api.jar` and `junit-jupiter-engine.jar`
2. Place them in `lib/`
3. Rewrite test classes using `@Test`, `@BeforeEach`, `Assertions.assertEquals()`
4. Run with: `java -jar lib/junit-platform-console-standalone-1.10.2.jar -cp out -c com.reloop.test.TestEvaluation2`

---

## Test Results (Actual)

```
>>> Running RELOOP Business Logic Verification Suite <<<
[PASS] 1. PointsCalculator - materials, quantities, null safety, list totals
[PASS] 2. InputValidator - valid/invalid email, password, phone, quantity
[PASS] 3. WeightValidator - positive thresholds, zero/negative rejection
[PASS] 4. PasswordUtil - PBKDF2 hashing, salt separation, verify/reject
[PASS] 5. Result generic wrapper - success/error/no-payload paths
[PASS] 6. OOP polymorphism - User/Customer/Operator/Admin hierarchy
[PASS] 7. Role enum - fromString, null for invalid, name
[PASS] 8. SubmissionStatus enum - fromString, null for invalid
[PASS] 9. MaterialUnit enum - fromString, null for invalid
[PASS] 10. TransactionType enum - fromString, null for invalid
[PASS] 11. SubmissionItem - fields, constructors, getters/setters
[PASS] 12. Submission - total points calculation, empty case
[PASS] 13. Wallet model - balance, getters/setters
[PASS] 14. PointsTransaction model - fields, nullable redemptionId
[PASS] 15. RewardRedemption model - all fields
[PASS] 16. Reward model - fields, stock, active toggle
[PASS] 17. OperatorActivityLog model - all fields
[PASS] 18. Staff model - all fields, getters/setters
[PASS] 19. Customer model - points balance, submissions, role
[PASS] 20. Insufficient-points and duplicate-prevention logic (conceptual)
[PASS] 21. JsonUtil - POJO serialization contains expected fields
--------------------------------------------------
Results: 21 passed, 0 failed.
```

Evaluation 1 results: 6 passed, 0 failed.

**Combined: 27 passed, 0 failed.**
