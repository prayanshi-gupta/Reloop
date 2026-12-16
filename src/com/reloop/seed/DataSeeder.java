package com.reloop.seed;

import com.reloop.dao.*;
import com.reloop.exception.DatabaseException;
import com.reloop.model.*;
import com.reloop.service.PointsCalculator;
import com.reloop.util.PasswordUtil;

import java.sql.*;
import java.util.*;

/**
 * Repeatable, idempotent database seeder for RELOOP.
 * Can be run standalone via `java -cp "out;lib/*" com.reloop.seed.DataSeeder`
 * or invoked automatically from Main on startup.
 *
 * Guarantees:
 * - Never overwrites existing user accounts or data.
 * - Uses seed_history marker to avoid duplicating submissions, transactions, or redemptions.
 * - Uses PointsCalculator and ACID JDBC transactions so wallet balances match transaction history 100%.
 */
public class DataSeeder {

    private static final String COMPREHENSIVE_SEED_KEY = "reloop_comprehensive_v1";

    public static void main(String[] args) {
        System.out.println("==================================================");
        System.out.println("   RELOOP Database Seeder (Repeatable & Safe)     ");
        System.out.println("==================================================");
        try (Connection con = DBConnection.getConnection()) {
            seedAll(con);
            printSummary(con);
        } catch (Exception e) {
            System.err.println("[SEED ERROR] " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    public static void seedAll(Connection con) throws Exception {
        ensureSchemaExtensions(con);

        Map<String, Integer> stationIds = seedStations(con);
        Map<String, Material> materials = seedMaterials(con);
        seedStationMaterials(con, stationIds, materials);
        Map<String, Integer> userIds = seedUsersAndWallets(con, stationIds);
        Map<String, Reward> rewards = seedRewards(con);

        if (!isSeedApplied(con, COMPREHENSIVE_SEED_KEY)) {
            seedSubmissionsAndRedemptions(con, stationIds, materials, userIds, rewards);
            markSeedApplied(con, COMPREHENSIVE_SEED_KEY);
            System.out.println("[SEED] Applied comprehensive dataset (" + COMPREHENSIVE_SEED_KEY + ")");
        } else {
            System.out.println("[SEED] Comprehensive dataset already present (" + COMPREHENSIVE_SEED_KEY + "), skipping duplicate inserts.");
        }

        if (!isSeedApplied(con, "reloop_eval2_staff_v1")) {
            seedEval2Staff(con, stationIds);
            markSeedApplied(con, "reloop_eval2_staff_v1");
            System.out.println("[SEED] Applied Evaluation 2 staff dataset (reloop_eval2_staff_v1)");
        }
    }

    private static void ensureSchemaExtensions(Connection con) throws SQLException {
        try (Statement st = con.createStatement()) {
            // Tables
            st.executeUpdate(
                "CREATE TABLE IF NOT EXISTS rewards (" +
                "id INT AUTO_INCREMENT PRIMARY KEY, " +
                "name VARCHAR(120) NOT NULL UNIQUE, " +
                "partner_business VARCHAR(120) NOT NULL, " +
                "description VARCHAR(255) NOT NULL, " +
                "category VARCHAR(60) NOT NULL DEFAULT 'Voucher', " +
                "points_required INT NOT NULL CHECK (points_required > 0), " +
                "discount_value VARCHAR(60), " +
                "stock INT NOT NULL DEFAULT 50, " +
                "active BOOLEAN NOT NULL DEFAULT TRUE, " +
                "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)"
            );
            st.executeUpdate(
                "CREATE TABLE IF NOT EXISTS reward_redemptions (" +
                "id INT AUTO_INCREMENT PRIMARY KEY, " +
                "customer_id INT NOT NULL, " +
                "reward_id INT NOT NULL, " +
                "points_spent INT NOT NULL CHECK (points_spent > 0), " +
                "voucher_code VARCHAR(40) NOT NULL UNIQUE, " +
                "status ENUM('COMPLETED','AVAILABLE','EXPIRED') NOT NULL DEFAULT 'COMPLETED', " +
                "redeemed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
                "FOREIGN KEY (customer_id) REFERENCES users(id), " +
                "FOREIGN KEY (reward_id) REFERENCES rewards(id))"
            );
            st.executeUpdate(
                "CREATE TABLE IF NOT EXISTS seed_history (" +
                "seed_key VARCHAR(80) PRIMARY KEY, " +
                "applied_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)"
            );
            st.executeUpdate(
                "CREATE TABLE IF NOT EXISTS staff (" +
                "id INT AUTO_INCREMENT PRIMARY KEY, " +
                "name VARCHAR(100) NOT NULL, " +
                "role_title VARCHAR(80) NOT NULL, " +
                "station_id INT NOT NULL, " +
                "phone VARCHAR(20) NOT NULL, " +
                "shift_info VARCHAR(80) NOT NULL, " +
                "active BOOLEAN NOT NULL DEFAULT TRUE, " +
                "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
                "FOREIGN KEY (station_id) REFERENCES recycling_stations(id))"
            );
            st.executeUpdate(
                "CREATE TABLE IF NOT EXISTS operator_activity_logs (" +
                "id INT AUTO_INCREMENT PRIMARY KEY, " +
                "operator_id INT NOT NULL, " +
                "submission_id INT NOT NULL, " +
                "action VARCHAR(40) NOT NULL, " +
                "details VARCHAR(255) NULL, " +
                "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
                "FOREIGN KEY (operator_id) REFERENCES users(id), " +
                "FOREIGN KEY (submission_id) REFERENCES submissions(id))"
            );
            st.executeUpdate(
                "ALTER TABLE submissions MODIFY COLUMN status " +
                "ENUM('PENDING','UNDER_REVIEW','VERIFIED','REJECTED') NOT NULL DEFAULT 'PENDING'"
            );
        }

        // Idempotent column checks on existing tables
        addColumnIfMissing(con, "users", "active", "ALTER TABLE users ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE AFTER station_id");
        addColumnIfMissing(con, "recycling_stations", "status", "ALTER TABLE recycling_stations ADD COLUMN status ENUM('ACTIVE','MAINTENANCE','INACTIVE') NOT NULL DEFAULT 'ACTIVE' AFTER close_time");
        addColumnIfMissing(con, "materials", "description", "ALTER TABLE materials ADD COLUMN description VARCHAR(255) NULL AFTER name");
        addColumnIfMissing(con, "points_transactions", "redemption_id", "ALTER TABLE points_transactions ADD COLUMN redemption_id INT NULL AFTER submission_id");
        addColumnIfMissing(con, "points_transactions", "description", "ALTER TABLE points_transactions ADD COLUMN description VARCHAR(255) NULL AFTER type");
        addColumnIfMissing(con, "submissions", "material_condition", "ALTER TABLE submissions ADD COLUMN material_condition VARCHAR(80) NULL AFTER reject_reason");
        addColumnIfMissing(con, "submissions", "verification_notes", "ALTER TABLE submissions ADD COLUMN verification_notes VARCHAR(255) NULL AFTER material_condition");
    }

    private static void addColumnIfMissing(Connection con, String table, String column, String alterSql) throws SQLException {
        String checkSql = "SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?";
        try (PreparedStatement ps = con.prepareStatement(checkSql)) {
            ps.setString(1, table);
            ps.setString(2, column);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) == 0) {
                    try (Statement st = con.createStatement()) {
                        st.executeUpdate(alterSql);
                    }
                }
            }
        }
    }

    private static Map<String, Integer> seedStations(Connection con) throws SQLException {
        String[][] stations = {
            {"GreenMart Central Station", "Ground Floor Parking, GreenMart", "City Centre", "08:00:00", "20:00:00", "ACTIVE"},
            {"FreshBasket Eastside Station", "Gate 2, FreshBasket Supermarket", "Model Town", "09:00:00", "21:00:00", "ACTIVE"},
            {"MetroMart Railway Station", "Beside MetroMart Entrance", "Railway Road", "07:30:00", "19:30:00", "ACTIVE"},
            {"EcoPoint Recycling Hub", "Unit 7, EcoPoint Industrial Park", "North District", "09:00:00", "21:00:00", "ACTIVE"},
            {"Riverside Collection Centre", "45 Riverside Avenue, Near River Bridge", "Riverside", "07:30:00", "19:30:00", "ACTIVE"},
            {"City Green Recycling Station", "Block B, City Green Mall Parking", "Downtown", "10:00:00", "22:00:00", "ACTIVE"},
            {"Sustainable Earth Depot", "120 Greenfield Road, Industrial Zone", "West End", "08:30:00", "19:00:00", "MAINTENANCE"}
        };

        String insertSql = "INSERT IGNORE INTO recycling_stations (name, address, area, open_time, close_time, status) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(insertSql)) {
            for (String[] s : stations) {
                ps.setString(1, s[0]);
                ps.setString(2, s[1]);
                ps.setString(3, s[2]);
                ps.setTime(4, Time.valueOf(s[3]));
                ps.setTime(5, Time.valueOf(s[4]));
                ps.setString(6, s[5]);
                ps.executeUpdate();
            }
        }

        // Ensure Sustainable Earth Depot has MAINTENANCE status if newly seeded
        try (PreparedStatement ps = con.prepareStatement("UPDATE recycling_stations SET status = 'MAINTENANCE' WHERE name = 'Sustainable Earth Depot' AND status = 'ACTIVE'")) {
            // only set if first time before comprehensive seed
            if (!isSeedApplied(con, COMPREHENSIVE_SEED_KEY)) {
                ps.executeUpdate();
            }
        }

        Map<String, Integer> map = new LinkedHashMap<>();
        try (PreparedStatement ps = con.prepareStatement("SELECT id, name FROM recycling_stations");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(rs.getString("name"), rs.getInt("id"));
            }
        }
        return map;
    }

    private static Map<String, Material> seedMaterials(Connection con) throws SQLException {
        Object[][] mats = {
            {"Plastic Bottles", "Clean PET water & beverage bottles (cap removed)", "PIECE", 2, true},
            {"Aluminium Cans", "Crushed or intact beverage aluminium cans", "PIECE", 3, true},
            {"Paper", "Dry newspapers, notebooks, and office paper", "KG", 10, true},
            {"Cardboard", "Flattened corrugated shipping boxes and cartons", "KG", 8, true},
            {"Glass Jars", "Clean food & sauce glass jars without lids", "PIECE", 4, true},
            {"Glass Bottles", "Intact glass beverage bottles, sorted by colour", "PIECE", 4, true},
            {"Steel Cans", "Rinsed tin and steel food cans", "PIECE", 3, true},
            {"E-waste", "Small electronics, cables, chargers, and peripherals", "PIECE", 15, true},
            {"Plastic", "Sorted rigid HDPE/LDPE plastic containers & packaging", "KG", 10, true},
            {"Aluminium", "Bulk clean aluminium scrap and foil trays", "KG", 20, true},
            {"Glass", "Sorted recyclable container glass", "KG", 6, true},
            {"Metal", "Clean household ferrous & non-ferrous metal scrap", "KG", 15, true}
        };

        String insertSql = "INSERT IGNORE INTO materials (name, description, unit, points_per_unit, active) VALUES (?, ?, ?, ?, ?)";
        String fillDescSql = "UPDATE materials SET description = ? WHERE name = ? AND (description IS NULL OR description = '')";
        try (PreparedStatement ps = con.prepareStatement(insertSql);
             PreparedStatement ups = con.prepareStatement(fillDescSql)) {
            for (Object[] m : mats) {
                ps.setString(1, (String) m[0]);
                ps.setString(2, (String) m[1]);
                ps.setString(3, (String) m[2]);
                ps.setInt(4, (Integer) m[3]);
                ps.setBoolean(5, (Boolean) m[4]);
                ps.executeUpdate();

                ups.setString(1, (String) m[1]);
                ups.setString(2, (String) m[0]);
                ups.executeUpdate();
            }
        }

        Map<String, Material> map = new LinkedHashMap<>();
        try (PreparedStatement ps = con.prepareStatement("SELECT * FROM materials");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Material mat = new Material(
                    rs.getInt("id"),
                    rs.getString("name"),
                    rs.getString("description"),
                    MaterialUnit.fromString(rs.getString("unit")),
                    rs.getInt("points_per_unit"),
                    rs.getBoolean("active")
                );
                map.put(mat.getName(), mat);
            }
        }
        return map;
    }

    private static void seedStationMaterials(Connection con, Map<String, Integer> stationIds, Map<String, Material> materials) throws SQLException {
        String sql = "INSERT IGNORE INTO station_materials (station_id, material_id) VALUES (?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            for (Map.Entry<String, Integer> st : stationIds.entrySet()) {
                for (Material mat : materials.values()) {
                    if ("MetroMart Railway Station".equals(st.getKey()) && "Glass Jars".equals(mat.getName())) {
                        continue;
                    }
                    ps.setInt(1, st.getValue());
                    ps.setInt(2, mat.getId());
                    ps.addBatch();
                }
            }
            ps.executeBatch();
        }
    }

    private static Map<String, Integer> seedUsersAndWallets(Connection con, Map<String, Integer> stationIds) throws Exception {
        UserDAO userDAO = new UserDAO();
        WalletDAO walletDAO = new WalletDAO();
        Map<String, Integer> userIds = new LinkedHashMap<>();

        // Primary demo accounts (only inserted if missing)
        String[][] primaryUsers = {
            {"Aarav Sharma", "customer@reloop.com", "customer123", "CUSTOMER", "+91 98765 43210", null, "true"},
            {"Vikram Singh", "operator@reloop.com", "operator123", "OPERATOR", "+91 98765 43211", "GreenMart Central Station", "true"},
            {"Platform Admin", "admin@reloop.com", "admin123", "ADMIN", "+91 98765 43212", null, "true"}
        };

        // 14 additional Indian Customers (total 20 customers including existing 6)
        String[][] customers = {
            {"Ananya Iyer", "ananya.iyer@reloop.com", "customer123", "+91 98201 11201"},
            {"Rohan Kulkarni", "rohan.kulkarni@reloop.com", "customer123", "+91 98201 11202"},
            {"Sneha Patel", "sneha.patel@reloop.com", "customer123", "+91 98201 11203"},
            {"Kabir Verma", "kabir.verma@reloop.com", "customer123", "+91 98201 11204"},
            {"Meera Nair", "meera.nair@reloop.com", "customer123", "+91 98201 11205"},
            {"Aditya Joshi", "aditya.joshi@reloop.com", "customer123", "+91 98201 11206"},
            {"Divya Menon", "divya.menon@reloop.com", "customer123", "+91 98201 11207"},
            {"Siddharth Rao", "siddharth.rao@reloop.com", "customer123", "+91 98201 11208"},
            {"Pooja Deshmukh", "pooja.deshmukh@reloop.com", "customer123", "+91 98201 11209"},
            {"Arjun Malhotra", "arjun.malhotra@reloop.com", "customer123", "+91 98201 11210"},
            {"Kavya Reddy", "kavya.reddy@reloop.com", "customer123", "+91 98201 11211"},
            {"Nikhil Gupta", "nikhil.gupta@reloop.com", "customer123", "+91 98201 11212"},
            {"Tanya Kapoor", "tanya.kapoor@reloop.com", "customer123", "+91 98201 11213"},
            {"Ishaan Chatterjee", "ishaan.chatterjee@reloop.com", "customer123", "+91 98201 11214"}
        };

        // Additional Indian Operators assigned across stations (total 8 operators)
        String[][] operators = {
            {"Vikram Singh", "vikram@reloop.com", "operator123", "+91 98401 22101", "GreenMart Central Station", "true"},
            {"Priya Nair", "priya@reloop.com", "operator123", "+91 98401 22102", "FreshBasket Eastside Station", "true"},
            {"Ahmed Khan", "ahmed@reloop.com", "operator123", "+91 98401 22103", "MetroMart Railway Station", "true"},
            {"Karthik Subramanian", "karthik.op@reloop.com", "operator123", "+91 98401 22104", "EcoPoint Recycling Hub", "true"},
            {"Neha Sharma", "neha.op@reloop.com", "operator123", "+91 98401 22105", "Riverside Collection Centre", "true"},
            {"Rajeshwari Pillai", "rajeshwari.op@reloop.com", "operator123", "+91 98401 22106", "City Green Recycling Station", "true"},
            {"Suresh Babu", "suresh.op@reloop.com", "operator123", "+91 98401 22107", "Sustainable Earth Depot", "false"}
        };

        // Additional Admins (total 3 admins)
        String[][] admins = {
            {"Sneha Kulkarni", "sneha.admin@reloop.com", "admin123", "+91 98100 33102"},
            {"Rajesh Khanna", "rajesh.admin@reloop.com", "admin123", "+91 98100 33103"}
        };

        con.setAutoCommit(false);
        try {
            for (String[] pu : primaryUsers) {
                User ex = userDAO.findByEmail(pu[1]);
                if (ex == null) {
                    Role role = Role.fromString(pu[3]);
                    String hash = PasswordUtil.hashPassword(pu[2]);
                    Integer stId = pu[5] != null ? stationIds.get(pu[5]) : null;
                    User u = role == Role.CUSTOMER
                        ? new Customer(0, pu[0], pu[1], hash, pu[4], null)
                        : role == Role.OPERATOR
                        ? new Operator(0, pu[0], pu[1], hash, pu[4], stId, null)
                        : new Admin(0, pu[0], pu[1], hash, pu[4], null);
                    u.setActive(Boolean.parseBoolean(pu[6]));
                    int id = userDAO.create(u, con);
                    userIds.put(pu[1], id);
                    if (role == Role.CUSTOMER) walletDAO.create(id, con);
                } else {
                    userIds.put(pu[1], ex.getId());
                }
            }

            for (String[] c : customers) {
                User ex = userDAO.findByEmail(c[1]);
                if (ex == null) {
                    String hash = PasswordUtil.hashPassword(c[2]);
                    Customer cust = new Customer(0, c[0], c[1], hash, c[3], null);
                    int id = userDAO.create(cust, con);
                    userIds.put(c[1], id);
                    walletDAO.create(id, con);
                } else {
                    userIds.put(c[1], ex.getId());
                }
            }

            for (String[] o : operators) {
                User ex = userDAO.findByEmail(o[1]);
                if (ex == null) {
                    String hash = PasswordUtil.hashPassword(o[2]);
                    Integer stId = stationIds.get(o[4]);
                    Operator op = new Operator(0, o[0], o[1], hash, o[3], stId, null);
                    op.setActive(Boolean.parseBoolean(o[5]));
                    int id = userDAO.create(op, con);
                    userIds.put(o[1], id);
                } else {
                    userIds.put(o[1], ex.getId());
                }
            }

            for (String[] a : admins) {
                User ex = userDAO.findByEmail(a[1]);
                if (ex == null) {
                    String hash = PasswordUtil.hashPassword(a[2]);
                    Admin adm = new Admin(0, a[0], a[1], hash, a[3], null);
                    int id = userDAO.create(adm, con);
                    userIds.put(a[1], id);
                } else {
                    userIds.put(a[1], ex.getId());
                }
            }

            // Ensure ALL existing customers (e.g. emma, john, sarah, mike, lisa) have a wallet row
            try (PreparedStatement ps = con.prepareStatement("SELECT id, email FROM users WHERE role = 'CUSTOMER'");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int cid = rs.getInt("id");
                    String email = rs.getString("email");
                    userIds.put(email, cid);
                    walletDAO.create(cid, con);
                }
            }

            con.commit();
        } catch (Exception e) {
            con.rollback();
            throw e;
        } finally {
            con.setAutoCommit(true);
        }

        return userIds;
    }

    private static Map<String, Reward> seedRewards(Connection con) throws SQLException {
        Object[][] rewardDefs = {
            {"BigBasket ₹100 Grocery Voucher", "BigBasket", "Get ₹100 instant discount on fresh groceries (min order ₹499).", "Grocery", 150, "₹100 OFF", 80},
            {"Reliance Fresh ₹150 Discount Coupon", "Reliance Fresh", "Redeem ₹150 off on fruits, vegetables, and daily essentials.", "Grocery", 220, "₹150 OFF", 60},
            {"DMart ₹200 Smart Value Voucher", "DMart", "Flat ₹200 savings at any DMart supermarket checkout counter.", "Supermarket", 300, "₹200 OFF", 50},
            {"Blinkit ₹75 Instant Delivery Pass", "Blinkit", "₹75 off on 10-minute doorstep grocery and household delivery.", "Quick Commerce", 110, "₹75 OFF", 100},
            {"Chaayos ₹100 Chai & Snacks Coupon", "Chaayos", "Enjoy ₹100 off on kulhad chai and freshly made snacks.", "Cafe & Dining", 140, "₹100 OFF", 70},
            {"Fabindia Eco-Tote & ₹250 Off", "Fabindia", "Complimentary organic cotton tote + ₹250 off sustainable apparel.", "Eco-Friendly", 350, "₹250 OFF", 40},
            {"Organic India ₹150 Wellness Voucher", "Organic India", "₹150 off on certified organic herbal teas and wellness packs.", "Eco-Friendly", 200, "₹150 OFF", 55},
            {"Decathlon ₹300 Sports & Bottle Coupon", "Decathlon India", "Save ₹300 on reusable hydration gear and outdoor essentials.", "Lifestyle", 420, "₹300 OFF", 35},
            {"Nature's Basket ₹250 Organic Credit", "Nature's Basket", "₹250 discount on gourmet organic produce and dry goods.", "Supermarket", 360, "₹250 OFF", 45},
            {"Tata Cliq ₹400 Green Living Voucher", "Tata Cliq", "₹400 off curated eco-friendly home and electronics products.", "Shopping", 550, "₹400 OFF", 30},
            {"Metro Book Store ₹120 Reading Pass", "Metro Books", "₹120 off books, recycled-paper notebooks, and stationery.", "Books & Stationery", 170, "₹120 OFF", 60},
            {"Cafe Coffee Day ₹125 Beverage Coupon", "Cafe Coffee Day", "₹125 off when you bring your own reusable tumbler.", "Cafe & Dining", 180, "₹125 OFF", 65},
            {"Zomato ₹150 Zero-Packaging Meal Off", "Zomato Eco", "₹150 discount on plastic-free partner restaurant orders.", "Food Delivery", 210, "₹150 OFF", 75},
            {"Nykaa ₹200 Refillable Beauty Voucher", "Nykaa Earth", "₹200 off conscious, refillable personal care brands.", "Personal Care", 280, "₹200 OFF", 40}
        };

        String sql = "INSERT IGNORE INTO rewards (name, partner_business, description, category, points_required, discount_value, stock, active) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, TRUE)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            for (Object[] r : rewardDefs) {
                ps.setString(1, (String) r[0]);
                ps.setString(2, (String) r[1]);
                ps.setString(3, (String) r[2]);
                ps.setString(4, (String) r[3]);
                ps.setInt(5, (Integer) r[4]);
                ps.setString(6, (String) r[5]);
                ps.setInt(7, (Integer) r[6]);
                ps.executeUpdate();
            }
        }

        Map<String, Reward> map = new LinkedHashMap<>();
        try (PreparedStatement ps = con.prepareStatement("SELECT * FROM rewards");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Reward r = new Reward(
                    rs.getInt("id"),
                    rs.getString("name"),
                    rs.getString("partner_business"),
                    rs.getString("description"),
                    rs.getString("category"),
                    rs.getInt("points_required"),
                    rs.getString("discount_value"),
                    rs.getInt("stock"),
                    rs.getBoolean("active"),
                    rs.getTimestamp("created_at")
                );
                map.put(r.getName(), r);
            }
        }
        return map;
    }

    private static void seedSubmissionsAndRedemptions(
            Connection con,
            Map<String, Integer> stationIds,
            Map<String, Material> materials,
            Map<String, Integer> userIds,
            Map<String, Reward> rewards) throws Exception {

        SubmissionDAO subDAO = new SubmissionDAO();
        SubmissionItemDAO itemDAO = new SubmissionItemDAO();
        WalletDAO walletDAO = new WalletDAO();
        TransactionDAO txDAO = new TransactionDAO();
        RedemptionDAO redDAO = new RedemptionDAO();
        RewardDAO rewardDAO = new RewardDAO();
        PointsCalculator calc = new PointsCalculator();

        String[] stNames = {
            "GreenMart Central Station",
            "FreshBasket Eastside Station",
            "MetroMart Railway Station",
            "EcoPoint Recycling Hub",
            "Riverside Collection Centre",
            "City Green Recycling Station",
            "Sustainable Earth Depot"
        };
        String[] opEmails = {
            "operator@reloop.com",
            "priya@reloop.com",
            "ahmed@reloop.com",
            "karthik.op@reloop.com",
            "neha.op@reloop.com",
            "rajeshwari.op@reloop.com",
            "suresh.op@reloop.com"
        };

        String[] custEmails = {
            "customer@reloop.com",
            "emma@reloop.com",
            "john.doe@reloop.com",
            "sarah.lee@reloop.com",
            "mike.chen@reloop.com",
            "lisa.wong@reloop.com",
            "ananya.iyer@reloop.com",
            "rohan.kulkarni@reloop.com",
            "sneha.patel@reloop.com",
            "kabir.verma@reloop.com",
            "meera.nair@reloop.com",
            "aditya.joshi@reloop.com",
            "divya.menon@reloop.com",
            "siddharth.rao@reloop.com",
            "pooja.deshmukh@reloop.com",
            "arjun.malhotra@reloop.com",
            "kavya.reddy@reloop.com",
            "nikhil.gupta@reloop.com",
            "tanya.kapoor@reloop.com",
            "ishaan.chatterjee@reloop.com"
        };

        // 32 VERIFIED submissions spread over last 85 days
        // Format: {custIdx, stationIdx, daysAgo, matName1, qty1, matName2 (or null), qty2}
        Object[][] verifiedSpecs = {
            {0, 0, 72, "Plastic", 8.0, "Paper", 6.0},            // Aarav: 80 + 60 = 140 pts
            {0, 1, 48, "Aluminium", 10.0, null, 0.0},            // Aarav: 200 pts
            {0, 0, 24, "Plastic Bottles", 65.0, "Cardboard", 12.0}, // Aarav: 130 + 96 = 226 pts
            {0, 2, 7, "Metal", 8.0, "Paper", 5.0},               // Aarav: 120 + 50 = 170 pts (Total Aarav = 736 pts)
            {1, 0, 80, "Plastic Bottles", 80.0, null, 0.0},      // Emma: 160 pts
            {1, 3, 41, "E-waste", 6.0, "Paper", 10.0},           // Emma: 90 + 100 = 190 pts
            {2, 1, 76, "Paper", 18.0, "Cardboard", 15.0},        // John: 180 + 120 = 300 pts
            {2, 4, 30, "Aluminium", 8.0, null, 0.0},             // John: 160 pts
            {3, 2, 68, "Cardboard", 22.0, null, 0.0},            // Sarah: 176 pts
            {3, 5, 19, "Plastic", 12.0, "Glass", 10.0},          // Sarah: 120 + 60 = 180 pts
            {4, 3, 62, "Plastic Bottles", 90.0, "Aluminium Cans", 40.0}, // Mike: 180 + 120 = 300 pts
            {5, 4, 58, "E-waste", 8.0, "Cardboard", 14.0},       // Lisa: 120 + 112 = 232 pts
            {6, 0, 84, "Aluminium", 12.0, "Paper", 10.0},        // Ananya: 240 + 100 = 340 pts
            {6, 1, 35, "Plastic", 15.0, "Glass Bottles", 25.0},  // Ananya: 150 + 100 = 250 pts
            {7, 2, 74, "Metal", 14.0, null, 0.0},                // Rohan: 210 pts
            {7, 0, 15, "Paper", 20.0, "Plastic", 10.0},          // Rohan: 200 + 100 = 300 pts
            {8, 3, 65, "Cardboard", 25.0, "Steel Cans", 30.0},   // Sneha: 200 + 90 = 290 pts
            {8, 5, 11, "Aluminium Cans", 70.0, null, 0.0},       // Sneha: 210 pts
            {9, 4, 54, "Glass", 20.0, "Paper", 12.0},            // Kabir: 120 + 120 = 240 pts
            {10, 5, 50, "Plastic", 18.0, "Aluminium", 6.0},      // Meera: 180 + 120 = 300 pts
            {11, 0, 44, "E-waste", 10.0, "Cardboard", 10.0},     // Aditya: 150 + 80 = 230 pts
            {12, 1, 39, "Glass Jars", 35.0, "Paper", 14.0},      // Divya: 140 + 140 = 280 pts
            {13, 2, 33, "Metal", 12.0, "Plastic Bottles", 50.0}, // Siddharth: 180 + 100 = 280 pts
            {14, 3, 28, "Aluminium", 11.0, null, 0.0},           // Pooja: 220 pts
            {15, 4, 22, "Paper", 24.0, "Cardboard", 16.0},       // Arjun: 240 + 128 = 368 pts
            {16, 5, 17, "Plastic", 14.0, "E-waste", 6.0},        // Kavya: 140 + 90 = 230 pts
            {17, 0, 13, "Aluminium Cans", 80.0, "Glass", 15.0},  // Nikhil: 240 + 90 = 330 pts
            {18, 1, 9, "Cardboard", 25.0, "Metal", 10.0},        // Tanya: 200 + 150 = 350 pts
            {19, 2, 5, "Plastic", 16.0, "Paper", 11.0},          // Ishaan: 160 + 110 = 270 pts
            {6, 3, 3, "Aluminium", 9.0, null, 0.0},              // Ananya: 180 pts
            {15, 0, 2, "Plastic Bottles", 75.0, null, 0.0},      // Arjun: 150 pts
            {9, 6, 60, "Metal", 10.0, "Cardboard", 10.0}         // Kabir at Depot before maintenance: 150 + 80 = 230 pts
        };

        // 12 PENDING submissions (recent 0-4 days, across stations 0..5)
        Object[][] pendingSpecs = {
            {0, 0, 1, "Plastic", 6.5},
            {6, 0, 0, "Paper", 12.0},
            {7, 0, 0, "Aluminium", 4.0},
            {1, 1, 2, "Cardboard", 9.0},
            {8, 1, 1, "Plastic Bottles", 45.0},
            {2, 2, 3, "Paper", 8.0},
            {10, 2, 1, "Metal", 5.5},
            {4, 3, 2, "Plastic Bottles", 35.0},
            {14, 3, 0, "E-waste", 4.0},
            {5, 4, 2, "Glass", 10.0},
            {15, 4, 1, "Cardboard", 14.0},
            {16, 5, 0, "Aluminium Cans", 30.0}
        };

        // 8 REJECTED submissions (including customer 0 = Aarav Sharma!)
        Object[][] rejectedSpecs = {
            {0, 0, 18, "Paper", 4.0, "Wet and oil-stained paper cannot be processed for recycling"},
            {1, 1, 32, "Aluminium Cans", 40.0, "Contaminated materials - mixed non-recyclable food waste"},
            {7, 2, 26, "Plastic", 7.0, "Mixed multi-layer plastic wrappers are not accepted"},
            {9, 3, 21, "E-waste", 3.0, "Swollen lithium batteries require specialized hazardous disposal"},
            {11, 4, 16, "Glass Bottles", 18.0, "Broken glass shards pose sorting safety hazard"},
            {13, 5, 12, "Cardboard", 11.0, "Cardboard boxes were soaked with rainwater"},
            {17, 0, 8, "Metal", 6.0, "Painted chemical containers are ineligible for standard scrap"},
            {19, 1, 4, "Plastic Bottles", 25.0, "Bottles contained leftover liquid and non-PET caps"}
        };

        long nowMs = System.currentTimeMillis();
        long dayMs = 86400L * 1000L;

        con.setAutoCommit(false);
        try {
            // 1. Insert VERIFIED submissions + items + credit wallet + EARNED transaction
            for (Object[] spec : verifiedSpecs) {
                int custId = userIds.get(custEmails[(Integer) spec[0]]);
                String stName = stNames[(Integer) spec[1]];
                int stId = stationIds.get(stName);
                int opId = userIds.get(opEmails[(Integer) spec[1]]);
                int daysAgo = (Integer) spec[2];

                Timestamp createdAt = new Timestamp(nowMs - daysAgo * dayMs - 3600_000L * 4);
                Timestamp verifiedAt = new Timestamp(nowMs - daysAgo * dayMs);

                Submission sub = new Submission();
                sub.setCustomerId(custId);
                sub.setStationId(stId);
                sub.setOperatorId(opId);
                sub.setStatus(SubmissionStatus.VERIFIED);
                int subId = subDAO.createWithTimestamp(sub, createdAt, verifiedAt, con);

                int totalPts = 0;
                Material m1 = materials.get((String) spec[3]);
                double q1 = (Double) spec[4];
                int p1 = calc.calculatePoints(m1, q1);
                totalPts += p1;
                itemDAO.create(new SubmissionItem(0, subId, m1.getId(), m1.getName(), m1.getUnit(), q1, p1), con);

                if (spec[5] != null) {
                    Material m2 = materials.get((String) spec[5]);
                    double q2 = (Double) spec[6];
                    int p2 = calc.calculatePoints(m2, q2);
                    totalPts += p2;
                    itemDAO.create(new SubmissionItem(0, subId, m2.getId(), m2.getName(), m2.getUnit(), q2, p2), con);
                }

                walletDAO.creditPoints(custId, totalPts, con);
                Wallet w = walletDAO.findByCustomerId(custId, con);
                PointsTransaction tx = new PointsTransaction(
                    0, w.getId(), subId, null, totalPts, TransactionType.EARNED,
                    "Verified drop-off #SUB-" + subId + " at " + stName, verifiedAt
                );
                txDAO.createWithTimestamp(tx, verifiedAt, con);
            }

            // 2. Insert PENDING submissions (no points, no transaction)
            for (Object[] spec : pendingSpecs) {
                int custId = userIds.get(custEmails[(Integer) spec[0]]);
                int stId = stationIds.get(stNames[(Integer) spec[1]]);
                int daysAgo = (Integer) spec[2];
                Timestamp createdAt = new Timestamp(nowMs - daysAgo * dayMs - 1800_000L);

                Submission sub = new Submission();
                sub.setCustomerId(custId);
                sub.setStationId(stId);
                sub.setStatus(SubmissionStatus.PENDING);
                int subId = subDAO.createWithTimestamp(sub, createdAt, null, con);

                Material m1 = materials.get((String) spec[3]);
                double q1 = (Double) spec[4];
                int estPts = calc.calculatePoints(m1, q1);
                itemDAO.create(new SubmissionItem(0, subId, m1.getId(), m1.getName(), m1.getUnit(), q1, estPts), con);
            }

            // 3. Insert REJECTED submissions (no points, no transaction, with reject_reason)
            for (Object[] spec : rejectedSpecs) {
                int custId = userIds.get(custEmails[(Integer) spec[0]]);
                int stId = stationIds.get(stNames[(Integer) spec[1]]);
                int opId = userIds.get(opEmails[(Integer) spec[1]]);
                int daysAgo = (Integer) spec[2];
                Timestamp createdAt = new Timestamp(nowMs - daysAgo * dayMs);

                Submission sub = new Submission();
                sub.setCustomerId(custId);
                sub.setStationId(stId);
                sub.setOperatorId(opId);
                sub.setStatus(SubmissionStatus.REJECTED);
                sub.setRejectReason((String) spec[5]);
                int subId = subDAO.createWithTimestamp(sub, createdAt, null, con);

                Material m1 = materials.get((String) spec[3]);
                double q1 = (Double) spec[4];
                int estPts = calc.calculatePoints(m1, q1);
                itemDAO.create(new SubmissionItem(0, subId, m1.getId(), m1.getName(), m1.getUnit(), q1, estPts), con);
            }

            // 4. Insert 18 Completed Reward Redemptions (debiting real earned wallet balances!)
            // Format: {custIdx, rewardName, daysAgo, voucherCode}
            Object[][] redemptionSpecs = {
                {0, "BigBasket ₹100 Grocery Voucher", 20, "RLP-AARAV-1001"},
                {0, "Blinkit ₹75 Instant Delivery Pass", 5, "RLP-AARAV-1002"},
                {1, "Chaayos ₹100 Chai & Snacks Coupon", 14, "RLP-EMMA-2001"},
                {2, "DMart ₹200 Smart Value Voucher", 25, "RLP-JOHN-3001"},
                {2, "Blinkit ₹75 Instant Delivery Pass", 8, "RLP-JOHN-3002"},
                {3, "Reliance Fresh ₹150 Discount Coupon", 12, "RLP-SARAH-4001"},
                {4, "Organic India ₹150 Wellness Voucher", 22, "RLP-MIKE-5001"},
                {5, "Metro Book Store ₹120 Reading Pass", 19, "RLP-LISA-6001"},
                {6, "Fabindia Eco-Tote & ₹250 Off", 28, "RLP-ANANY-7001"},
                {6, "Cafe Coffee Day ₹125 Beverage Coupon", 2, "RLP-ANANY-7002"},
                {7, "Zomato ₹150 Zero-Packaging Meal Off", 10, "RLP-ROHAN-8001"},
                {8, "BigBasket ₹100 Grocery Voucher", 9, "RLP-SNEHA-9001"},
                {9, "DMart ₹200 Smart Value Voucher", 16, "RLP-KABIR-1011"},
                {10, "Reliance Fresh ₹150 Discount Coupon", 15, "RLP-MEERA-1101"},
                {12, "Chaayos ₹100 Chai & Snacks Coupon", 11, "RLP-DIVYA-1201"},
                {15, "Nature's Basket ₹250 Organic Credit", 6, "RLP-ARJUN-1501"},
                {17, "Nykaa ₹200 Refillable Beauty Voucher", 7, "RLP-NIKHL-1701"},
                {18, "Organic India ₹150 Wellness Voucher", 4, "RLP-TANYA-1801"}
            };

            for (Object[] rSpec : redemptionSpecs) {
                int custId = userIds.get(custEmails[(Integer) rSpec[0]]);
                Reward rew = rewards.get((String) rSpec[1]);
                if (rew == null) continue;
                int daysAgo = (Integer) rSpec[2];
                String code = (String) rSpec[3];
                Timestamp redeemedAt = new Timestamp(nowMs - daysAgo * dayMs);

                Wallet w = walletDAO.findByCustomerId(custId, con);
                if (w != null && w.getBalance() >= rew.getPointsRequired()) {
                    if (walletDAO.debitPoints(custId, rew.getPointsRequired(), con) && rewardDAO.decrementStock(rew.getId(), con)) {
                        RewardRedemption red = new RewardRedemption(0, custId, rew.getId(), rew.getPointsRequired(), code, "COMPLETED", redeemedAt);
                        int redId = redDAO.create(red, redeemedAt, con);
                        PointsTransaction tx = new PointsTransaction(
                            0, w.getId(), null, redId, rew.getPointsRequired(), TransactionType.REDEEMED,
                            "Redeemed: " + rew.getName() + " (" + rew.getPartnerBusiness() + ")", redeemedAt
                        );
                        txDAO.createWithTimestamp(tx, redeemedAt, con);
                    }
                }
            }

            con.commit();
        } catch (Exception e) {
            con.rollback();
            throw e;
        } finally {
            con.setAutoCommit(true);
        }
    }

    private static boolean isSeedApplied(Connection con, String key) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("SELECT 1 FROM seed_history WHERE seed_key = ?")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static void markSeedApplied(Connection con, String key) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("INSERT IGNORE INTO seed_history (seed_key) VALUES (?)")) {
            ps.setString(1, key);
            ps.executeUpdate();
        }
    }

    private static void seedEval2Staff(Connection con, Map<String, Integer> stationIds) throws SQLException {
        String[][] staffSeed = {
            {"Rohan Mehta", "Sorting Supervisor", "GreenMart Central Station", "9876501122", "Morning (08:00 - 14:00)"},
            {"Ananya Das", "Kiosk Technician", "GreenMart Central Station", "9876501123", "Evening (14:00 - 20:00)"},
            {"Karan Kapoor", "Collection Coordinator", "FreshBasket Eastside Station", "9876501124", "Morning (09:00 - 15:00)"},
            {"Neha Verma", "Quality Inspector", "MetroMart Railway Station", "9876501125", "Full Day (08:00 - 17:00)"},
            {"Suresh Pillai", "Logistics Handler", "EcoPoint Recycling Hub", "9876501126", "Evening (13:00 - 21:00)"},
            {"Meera Nair", "Safety & Dispatch Officer", "Riverside Collection Centre", "9876501127", "Morning (07:30 - 14:30)"}
        };
        String sql = "INSERT INTO staff (name, role_title, station_id, phone, shift_info, active) VALUES (?, ?, ?, ?, ?, TRUE)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            for (String[] row : staffSeed) {
                Integer sid = stationIds.get(row[2]);
                if (sid == null && !stationIds.isEmpty()) {
                    sid = stationIds.values().iterator().next();
                }
                if (sid != null) {
                    ps.setString(1, row[0]);
                    ps.setString(2, row[1]);
                    ps.setInt(3, sid);
                    ps.setString(4, row[3]);
                    ps.setString(5, row[4]);
                    ps.executeUpdate();
                }
            }
        }
    }

    public static void printSummary(Connection con) throws SQLException {
        String[] tables = {
            "users", "recycling_stations", "materials", "station_materials",
            "wallets", "submissions", "submission_items", "rewards",
            "reward_redemptions", "points_transactions", "staff", "operator_activity_logs"
        };
        System.out.println("--------------------------------------------------");
        System.out.println("  Database Record Counts:");
        for (String t : tables) {
            try (Statement st = con.createStatement();
                 ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + t)) {
                if (rs.next()) {
                    System.out.printf("  %-22s : %d%n", t, rs.getInt(1));
                }
            }
        }
        System.out.println("--------------------------------------------------");
    }
}
