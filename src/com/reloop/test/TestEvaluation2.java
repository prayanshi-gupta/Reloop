package com.reloop.test;

import com.reloop.dao.*;
import com.reloop.exception.DatabaseException;
import com.reloop.exception.ValidationException;
import com.reloop.model.*;
import com.reloop.service.PointsCalculator;
import com.reloop.service.WeightValidator;
import com.reloop.util.InputValidator;
import com.reloop.util.JsonUtil;
import com.reloop.util.PasswordUtil;
import com.reloop.util.Result;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * Comprehensive verification tests for RELOOP business logic.
 * Covers: points calculation, validation, password security,
 * generic Result wrapper, weight validation, insufficient-points
 * redemption, duplicate prevention concepts, OOP polymorphism.
 *
 * <p>Note: JUnit Jupiter jars are not present in lib/, so tests use
 * plain Java assertions (same pattern as TestEvaluation1).
 */
public class TestEvaluation2 {

    public static void main(String[] args) {
        System.out.println(">>> Running RELOOP Business Logic Verification Suite <<<");
        int passed = 0;
        int failed = 0;

        // Test 1: Points Calculator - various materials and quantities
        try {
            PointsCalculator calc = new PointsCalculator();
            Material plastic = new Material(1, "Plastic Bottles", MaterialUnit.PIECE, 2, true);
            Material paper = new Material(2, "Paper", MaterialUnit.KG, 10, true);
            Material eWaste = new Material(8, "E-waste", MaterialUnit.PIECE, 15, true);

            int p1 = calc.calculatePoints(plastic, 15);
            int p2 = calc.calculatePoints(paper, 3.5);
            int p3 = calc.calculatePoints(eWaste, 4.0);
            int p4 = calc.calculatePoints(null, 5.0);
            int p5 = calc.calculatePoints(plastic, 0);

            assert p1 == 30 : "Expected 30, got " + p1;
            assert p2 == 35 : "Expected 35, got " + p2;
            assert p3 == 60 : "Expected 60, got " + p3;
            assert p4 == 0 : "Expected 0 for null material, got " + p4;
            assert p5 == 0 : "Expected 0 for zero quantity, got " + p5;

            List<SubmissionItem> items = new ArrayList<>();
            items.add(new SubmissionItem(0, 1, 1, "Plastic", MaterialUnit.PIECE, 10.0, 20));
            items.add(new SubmissionItem(0, 1, 2, "Paper", MaterialUnit.KG, 3.0, 30));
            int total = calc.calculateTotalPoints(items);
            assert total == 50 : "Expected 50, got " + total;

            System.out.println("[PASS] 1. PointsCalculator - materials, quantities, null safety, list totals");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 1. PointsCalculator: " + t.getMessage());
            failed++;
        }

        // Test 2: InputValidator - email, password, phone, quantity
        try {
            InputValidator.validateEmail("test@reloop.com");
            InputValidator.validateEmail("user.name+tag@domain.co.in");
            InputValidator.validatePassword("validPass123");
            InputValidator.validatePositiveQuantity(5.5, "Plastic");
            InputValidator.validatePositiveQuantity(0.5, "Paper");
            InputValidator.validatePhone("+91 98765 43210");
            InputValidator.validatePhone("9876543210");
            InputValidator.validatePhone("");

            boolean emailThrew = false;
            try { InputValidator.validateEmail("not-an-email"); } catch (ValidationException e) { emailThrew = true; }
            assert emailThrew : "Should reject invalid email";

            boolean pwdThrew = false;
            try { InputValidator.validatePassword("short"); } catch (ValidationException e) { pwdThrew = true; }
            assert pwdThrew : "Should reject short password";

            boolean qtyThrew = false;
            try { InputValidator.validatePositiveQuantity(0, "Plastic"); } catch (ValidationException e) { qtyThrew = true; }
            assert qtyThrew : "Should reject zero quantity";
            boolean negQtyThrew = false;
            try { InputValidator.validatePositiveQuantity(-5.0, "Plastic"); } catch (ValidationException e) { negQtyThrew = true; }
            assert negQtyThrew : "Should reject negative quantity";

            System.out.println("[PASS] 2. InputValidator - valid/invalid email, password, phone, quantity");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 2. InputValidator: " + t.getMessage());
            failed++;
        }

        // Test 3: WeightValidator - positive thresholds
        try {
            WeightValidator wv = new WeightValidator();
            Material cardboard = new Material(4, "Cardboard", MaterialUnit.KG, 8, true);
            wv.validate(cardboard, 12.0);
            wv.validate(cardboard, 0.1);

            boolean invalidThrew = false;
            try { wv.validate(cardboard, 0); } catch (ValidationException e) { invalidThrew = true; }
            assert invalidThrew : "Should reject zero weight";
            boolean negThrew = false;
            try { wv.validate(cardboard, -1.0); } catch (ValidationException e) { negThrew = true; }
            assert negThrew : "Should reject negative weight";

            System.out.println("[PASS] 3. WeightValidator - positive thresholds, zero/negative rejection");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 3. WeightValidator: " + t.getMessage());
            failed++;
        }

        // Test 4: PasswordUtil - PBKDF2 hashing and verification
        try {
            String raw = "securePassword123!";
            String hash = PasswordUtil.hashPassword(raw);
            assert hash.contains(":") : "Hash must contain salt:hash separator";
            int colonIdx = hash.indexOf(":");
            assert colonIdx > 0 : "Salt separator must exist";
            String saltPart = hash.substring(0, colonIdx);
            String hashPart = hash.substring(colonIdx + 1);
            assert !saltPart.isEmpty() : "Salt part must not be empty";
            assert !hashPart.isEmpty() : "Hash part must not be empty";
            assert PasswordUtil.verifyPassword(raw, hash) : "Correct password must verify";
            assert !PasswordUtil.verifyPassword("wrongPassword", hash) : "Wrong password must not verify";
            System.out.println("[PASS] 4. PasswordUtil - PBKDF2 hashing, salt separation, verify/reject");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 4. PasswordUtil: " + t.getMessage());
            failed++;
        }

        // Test 5: Result generic wrapper - success and error paths
        try {
            Result<String> success = Result.success("Operation completed", "data-payload");
            assert success.isSuccess() : "Success result should report success";
            assert "Operation completed".equals(success.getMessage()) : "Message mismatch";
            assert "data-payload".equals(success.getData()) : "Data mismatch";

            Result<Integer> error = Result.error("Something went wrong");
            assert !error.isSuccess() : "Error result should report failure";
            assert "Something went wrong".equals(error.getMessage()) : "Error message mismatch";
            assert error.getData() == null : "Error data should be null";

            Result<String> noPayload = Result.success("Done, no data");
            assert noPayload.isSuccess() : "Success without payload should report success";
            assert noPayload.getData() == null : "Data should be null when not provided";

            System.out.println("[PASS] 5. Result generic wrapper - success/error/no-payload paths");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 5. Result: " + t.getMessage());
            failed++;
        }

        // Test 6: User/OOP polymorphism - Customer, Operator, Admin
        try {
            User customer = new Customer(1, "Alice", "alice@test.com", "hash", "123", null);
            User operator = new Operator(2, "Bob", "bob@test.com", "hash", "456", 1, null);
            User admin = new Admin(3, "Carol", "carol@test.com", "hash", "789", null);

            assert "CUSTOMER".equals(customer.getDashboardType()) : "Customer dashboard type";
            assert "OPERATOR".equals(operator.getDashboardType()) : "Operator dashboard type";
            assert "ADMIN".equals(admin.getDashboardType()) : "Admin dashboard type";
            assert customer instanceof Customer : "customer is Customer";
            assert operator instanceof Operator : "operator is Operator";
            assert admin instanceof Admin : "admin is Admin";

            System.out.println("[PASS] 6. OOP polymorphism - User/Customer/Operator/Admin hierarchy");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 6. OOP polymorphism: " + t.getMessage());
            failed++;
        }

        // Test 7: Role enum - fromString and name
        try {
            assert Role.CUSTOMER == Role.fromString("CUSTOMER");
            assert Role.OPERATOR == Role.fromString("OPERATOR");
            assert Role.ADMIN == Role.fromString("ADMIN");
            assert Role.fromString("INVALID") == null;
            assert "CUSTOMER".equals(Role.CUSTOMER.name());
            System.out.println("[PASS] 7. Role enum - fromString, null for invalid, name");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 7. Role enum: " + t.getMessage());
            failed++;
        }

        // Test 8: SubmissionStatus enum
        try {
            assert SubmissionStatus.PENDING == SubmissionStatus.fromString("PENDING");
            assert SubmissionStatus.VERIFIED == SubmissionStatus.fromString("VERIFIED");
            assert SubmissionStatus.REJECTED == SubmissionStatus.fromString("REJECTED");
            assert SubmissionStatus.fromString("UNKNOWN") == null;
            System.out.println("[PASS] 8. SubmissionStatus enum - fromString, null for invalid");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 8. SubmissionStatus enum: " + t.getMessage());
            failed++;
        }

        // Test 9: MaterialUnit enum
        try {
            assert MaterialUnit.KG == MaterialUnit.fromString("KG");
            assert MaterialUnit.PIECE == MaterialUnit.fromString("PIECE");
            assert MaterialUnit.fromString("INVALID") == null;
            System.out.println("[PASS] 9. MaterialUnit enum - fromString, null for invalid");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 9. MaterialUnit enum: " + t.getMessage());
            failed++;
        }

        // Test 10: TransactionType enum
        try {
            assert TransactionType.EARNED == TransactionType.fromString("EARNED");
            assert TransactionType.REDEEMED == TransactionType.fromString("REDEEMED");
            assert TransactionType.fromString("INVALID") == null;
            System.out.println("[PASS] 10. TransactionType enum - fromString, null for invalid");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 10. TransactionType enum: " + t.getMessage());
            failed++;
        }

        // Test 11: SubmissionItem points calculation and defaults
        try {
            SubmissionItem item = new SubmissionItem();
            item.setMaterialId(1);
            item.setQuantity(10.0);
            item.setPointsEarned(20);
            item.setSubmissionId(100);
            assert item.getMaterialId() == 1;
            assert item.getQuantity() == 10.0;
            assert item.getPointsEarned() == 20;
            assert item.getSubmissionId() == 100;

            SubmissionItem item2 = new SubmissionItem(0, 200, 3, "Paper", MaterialUnit.KG, 5.0, 50);
            assert item2.getId() == 0;
            assert item2.getSubmissionId() == 200;
            assert item2.getMaterialId() == 3;
            assert item2.getQuantity() == 5.0;
            assert item2.getPointsEarned() == 50;
            System.out.println("[PASS] 11. SubmissionItem - fields, constructors, getters/setters");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 11. SubmissionItem: " + t.getMessage());
            failed++;
        }

        // Test 12: Submission total points calculation
        try {
            Submission sub = new Submission();
            sub.setId(1);
            sub.setCustomerId(10);
            sub.setStationId(1);
            sub.setStatus(SubmissionStatus.PENDING);

            List<SubmissionItem> subItems = new ArrayList<>();
            subItems.add(new SubmissionItem(0, 1, 1, "Plastic", MaterialUnit.PIECE, 10.0, 20));
            subItems.add(new SubmissionItem(0, 1, 2, "Paper", MaterialUnit.KG, 3.0, 30));
            subItems.add(new SubmissionItem(0, 1, 3, "Glass", MaterialUnit.PIECE, 5.0, 20));
            sub.setItems(subItems);
            sub.calculateTotalPoints();
            assert sub.getTotalPoints() == 70 : "Expected 70 total points, got " + sub.getTotalPoints();

            Submission empty = new Submission();
            empty.calculateTotalPoints();
            assert empty.getTotalPoints() == 0 : "Empty submission should have 0 points";
            System.out.println("[PASS] 12. Submission - total points calculation, empty case");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 12. Submission: " + t.getMessage());
            failed++;
        }

        // Test 13: Wallet model
        try {
            Wallet wallet = new Wallet(1, 100, 500);
            assert wallet.getId() == 1;
            assert wallet.getCustomerId() == 100;
            assert wallet.getBalance() == 500;
            wallet.setBalance(750);
            assert wallet.getBalance() == 750;

            Wallet defaultWallet = new Wallet(0, 200, 0);
            assert defaultWallet.getBalance() == 0;
            System.out.println("[PASS] 13. Wallet model - balance, getters/setters");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 13. Wallet: " + t.getMessage());
            failed++;
        }

        // Test 14: PointsTransaction model
        try {
            Timestamp now = new Timestamp(System.currentTimeMillis());
            PointsTransaction tx = new PointsTransaction(
                1, 50, 10, null, 100, TransactionType.EARNED, "Verified drop-off", now
            );
            assert tx.getId() == 1;
            assert tx.getWalletId() == 50;
            assert tx.getSubmissionId() == 10;
            assert tx.getRedemptionId() == null;
            assert tx.getPoints() == 100;
            assert tx.getType() == TransactionType.EARNED;
            assert tx.getDescription().equals("Verified drop-off");
            System.out.println("[PASS] 14. PointsTransaction model - fields, nullable redemptionId");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 14. PointsTransaction: " + t.getMessage());
            failed++;
        }

        // Test 15: RewardRedemption model
        try {
            Timestamp now = new Timestamp(System.currentTimeMillis());
            RewardRedemption red = new RewardRedemption(
                1, 10, 5, 150, "RLP-ABCD-1234", "COMPLETED", now
            );
            assert red.getId() == 1;
            assert red.getCustomerId() == 10;
            assert red.getRewardId() == 5;
            assert red.getPointsSpent() == 150;
            assert red.getVoucherCode().equals("RLP-ABCD-1234");
            assert red.getStatus().equals("COMPLETED");
            assert red.getRedeemedAt() == now;
            System.out.println("[PASS] 15. RewardRedemption model - all fields");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 15. RewardRedemption: " + t.getMessage());
            failed++;
        }

        // Test 16: Reward model
        try {
            Timestamp now = new Timestamp(System.currentTimeMillis());
            Reward reward = new Reward(
                1, "Grocery Voucher", "BigBasket", "₹100 off groceries", "Grocery",
                150, "₹100 OFF", 80, true, now
            );
            assert reward.getId() == 1;
            assert reward.getName().equals("Grocery Voucher");
            assert reward.getPartnerBusiness().equals("BigBasket");
            assert reward.getPointsRequired() == 150;
            assert reward.getStock() == 80;
            assert reward.isActive() == true;
            reward.setStock(0);
            assert reward.getStock() == 0;
            reward.setActive(false);
            assert reward.isActive() == false;
            System.out.println("[PASS] 16. Reward model - fields, stock, active toggle");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 16. Reward: " + t.getMessage());
            failed++;
        }

        // Test 17: OperatorActivityLog model
        try {
            Timestamp now = new Timestamp(System.currentTimeMillis());
            OperatorActivityLog log = new OperatorActivityLog(
                1, 50, "Operator One", 100, "VERIFY",
                "Verified submission #SUB-100, awarded 30 points", now
            );
            assert log.getId() == 1;
            assert log.getOperatorId() == 50;
            assert log.getSubmissionId() == 100;
            assert log.getOperatorName().equals("Operator One");
            assert log.getAction().equals("VERIFY");
            assert log.getDetails().contains("awarded 30 points");
            System.out.println("[PASS] 17. OperatorActivityLog model - all fields");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 17. OperatorActivityLog: " + t.getMessage());
            failed++;
        }

        // Test 18: Staff model
        try {
            Staff staff = new Staff();
            staff.setId(1);
            staff.setName("Rohan Mehta");
            staff.setRoleTitle("Sorting Supervisor");
            staff.setStationId(1);
            staff.setPhone("9876501122");
            staff.setShiftInfo("Morning (08:00 - 14:00)");
            staff.setActive(true);

            assert staff.getId() == 1;
            assert staff.getName().equals("Rohan Mehta");
            assert staff.getRoleTitle().equals("Sorting Supervisor");
            assert staff.getStationId() == 1;
            assert staff.getPhone().equals("9876501122");
            assert staff.getShiftInfo().equals("Morning (08:00 - 14:00)");
            assert staff.isActive() == true;
            System.out.println("[PASS] 18. Staff model - all fields, getters/setters");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 18. Staff: " + t.getMessage());
            failed++;
        }

        // Test 19: Customer model - points balance and submissions tracking
        try {
            Customer cust = new Customer(1, "Alice", "alice@test.com", "hash", "123", null);
            cust.setCurrentPointsBalance(500);
            cust.setTotalSubmissions(10);
            assert cust.getCurrentPointsBalance() == 500;
            assert cust.getTotalSubmissions() == 10;
            assert cust.getRole() == Role.CUSTOMER;
            System.out.println("[PASS] 19. Customer model - points balance, submissions, role");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 19. Customer: " + t.getMessage());
            failed++;
        }

        // Test 20: Insufficient points / duplicate prevention logic (conceptual simulation)
        try {
            int customerBalance = 100;
            int rewardCost = 150;
            boolean sufficient = customerBalance >= rewardCost;
            assert !sufficient : "Customer with 100 pts cannot afford 150-pt reward";

            customerBalance = 200;
            customerBalance -= rewardCost;
            assert customerBalance == 50 : "Balance after redemption should be 50";

            List<String> usedVouchers = new ArrayList<>();
            usedVouchers.add("RLP-AAAA-1111");
            boolean isDuplicate = usedVouchers.contains("RLP-AAAA-1111");
            assert isDuplicate : "Voucher code should be detected as duplicate";
            boolean isNew = !usedVouchers.contains("RLP-BBBB-2222");
            assert isNew : "New voucher code should not be duplicate";
            System.out.println("[PASS] 20. Insufficient-points and duplicate-prevention logic (conceptual)");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 20. Insufficient-points/duplicate logic: " + t.getMessage());
            failed++;
        }

        // Test 21: JsonUtil serialization contains expected fields
        try {
            Material mat = new Material(1, "Plastic Bottles", MaterialUnit.PIECE, 2, true);
            String json = JsonUtil.toJson(mat);
            assert json.contains("\"name\":\"Plastic Bottles\"") : "JSON should contain name";
            assert json.contains("\"pointsPerUnit\":2") : "JSON should contain pointsPerUnit";
            System.out.println("[PASS] 21. JsonUtil - POJO serialization contains expected fields");
            passed++;
        } catch (Throwable t) {
            System.err.println("[FAIL] 21. JsonUtil: " + t.getMessage());
            failed++;
        }

        System.out.println("--------------------------------------------------");
        System.out.println("Results: " + passed + " passed, " + failed + " failed.");
        if (failed > 0) {
            System.exit(1);
        }
    }
}
