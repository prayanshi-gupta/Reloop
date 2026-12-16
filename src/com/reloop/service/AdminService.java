package com.reloop.service;

import com.reloop.dao.*;
import com.reloop.exception.DatabaseException;
import com.reloop.exception.ValidationException;
import com.reloop.model.*;
import com.reloop.util.Result;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Service providing operational statistics and administrative management for the Admin dashboard.
 */
public class AdminService {

    private final AuditDAO auditDAO = new AuditDAO();
    private final StationDAO stationDAO = new StationDAO();
    private final UserDAO userDAO = new UserDAO();
    private final MaterialDAO materialDAO = new MaterialDAO();
    private final SubmissionDAO submissionDAO = new SubmissionDAO();
    private final SubmissionItemDAO itemDAO = new SubmissionItemDAO();
    private final RewardDAO rewardDAO = new RewardDAO();
    private final RedemptionDAO redemptionDAO = new RedemptionDAO();

    public Map<String, Object> getAdminDashboardData() throws DatabaseException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("metrics", auditDAO.getSystemOverview());
        data.put("stations", stationDAO.getStationSummaries());
        data.put("users", userDAO.findAll());
        data.put("materials", materialDAO.findAll());
        data.put("rewards", rewardDAO.findAll());
        data.put("redemptions", redemptionDAO.findRecentAll(25));
        data.put("trend", submissionDAO.getDailyCollectionTrend(30));

        var recentSubs = submissionDAO.findRecentAll(25);
        for (var s : recentSubs) {
            s.setItems(itemDAO.findBySubmissionId(s.getId()));
            s.calculateTotalPoints();
        }
        data.put("recentSubmissions", recentSubs);
        return data;
    }

    // ------------------------------------------------------------------------
    // Streams / Collections based analytics (Evaluation 2)
    // ------------------------------------------------------------------------

    /**
     * Top customer leaderboard sorted by wallet points (highest first).
     * Demonstrates: Streams, lambda expressions, Comparator, ArrayList.
     */
    public List<Map<String, Object>> getTopCustomersByPoints(int limit) throws DatabaseException {
        List<User> allUsers = userDAO.findAll();
        int safeLimit = Math.max(1, Math.min(limit, 100));
        // HashSet: track unique customer IDs to prevent duplicate entries
        Set<Integer> seenCustomerIds = new HashSet<>();

        List<Map<String, Object>> ranked = allUsers.stream()
            .filter(u -> u instanceof Customer)
            .map(u -> (Customer) u)
            .filter(c -> seenCustomerIds.add(c.getId())) // deduplicate by customer ID
            .sorted(Comparator.comparingInt(Customer::getCurrentPointsBalance).reversed())
            .limit(safeLimit)
            .map(c -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("customerId", c.getId());
                row.put("name", c.getName());
                row.put("email", c.getEmail());
                row.put("points", c.getCurrentPointsBalance());
                row.put("totalSubmissions", c.getTotalSubmissions());
                return row;
            })
            .collect(Collectors.toCollection(ArrayList::new));

        // Assign ranks after sorting
        int rank = 1;
        for (Map<String, Object> row : ranked) {
            row.put("rank", rank++);
        }
        return ranked;
    }

    /**
     * Approved (VERIFIED) submission filtering.
     * Demonstrates: Streams, lambda filtering on collection-backed JDBC data.
     */
    public List<Submission> getVerifiedSubmissions() throws DatabaseException {
        List<Submission> all = submissionDAO.findRecentAll(200);
        return all.stream()
            .filter(s -> s.getStatus() == SubmissionStatus.VERIFIED)
            .collect(Collectors.toCollection(ArrayList::new));
    }

    /**
     * Material-wise grouping of verified recycling quantity.
     * Demonstrates: Streams, groupingBy, HashMap, TreeMap.
     */
    public Map<String, Double> getMaterialQuantityGrouping() throws DatabaseException {
        List<Submission> verified = getVerifiedSubmissions();
        Map<String, Double> grouped = new HashMap<>();
        for (Submission s : verified) {
            List<SubmissionItem> items = s.getItems();
            if (items == null) {
                items = itemDAO.findBySubmissionId(s.getId());
                s.setItems(items);
            }
            for (SubmissionItem it : items) {
                String mat = it.getMaterialName() != null ? it.getMaterialName() : "Unknown";
                grouped.merge(mat, it.getQuantity(), Double::sum);
            }
        }
        // Sort alphabetically using TreeMap (demonstrates TreeMap)
        Map<String, Double> sorted = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        sorted.putAll(grouped);
        return sorted;
    }

    /**
     * Monthly recycling statistics (month -> total verified quantity).
     * Demonstrates: Streams, TreeMap, lambda mapping of dates to month keys.
     */
    public Map<String, Double> getMonthlyRecyclingStatistics() throws DatabaseException {
        List<Submission> verified = getVerifiedSubmissions();
        Map<String, Double> monthly = new TreeMap<>();
        for (Submission s : verified) {
            List<SubmissionItem> items = s.getItems();
            if (items == null) {
                items = itemDAO.findBySubmissionId(s.getId());
                s.setItems(items);
            }
            String month = monthKey(s.getCreatedAt());
            double qty = items.stream().mapToDouble(SubmissionItem::getQuantity).sum();
            monthly.merge(month, qty, Double::sum);
        }
        return monthly;
    }

    /**
     * Total recycled quantity across all verified submissions.
     * Demonstrates: Streams, mapToDouble, sum.
     */
    public double getTotalRecycledQuantity() throws DatabaseException {
        List<Submission> verified = getVerifiedSubmissions();
        return verified.stream()
            .flatMapToDouble(s -> {
                List<SubmissionItem> items = s.getItems();
                if (items == null) {
                    try {
                        items = itemDAO.findBySubmissionId(s.getId());
                        s.setItems(items);
                    } catch (DatabaseException e) {
                        items = new ArrayList<>();
                    }
                }
                return items.stream().mapToDouble(SubmissionItem::getQuantity);
            })
            .sum();
    }

    /**
     * Priority-ordered submission queue: verified submissions with the largest
     * points first, using a PriorityQueue.
     * Demonstrates: PriorityQueue, Comparator.
     */
    public List<Submission> getPrioritySubmissionQueue(int limit) throws DatabaseException {
        List<Submission> verified = getVerifiedSubmissions();
        int safeLimit = Math.max(1, Math.min(limit, 50));
        PriorityQueue<Submission> queue = new PriorityQueue<>(
            Comparator.comparingInt(Submission::getTotalPoints).reversed());
        for (Submission s : verified) {
            queue.offer(s);
        }
        List<Submission> result = new ArrayList<>();
        for (int i = 0; i < safeLimit && !queue.isEmpty(); i++) {
            result.add(queue.poll());
        }
        return result;
    }

    private String monthKey(java.sql.Timestamp ts) {
        if (ts == null) {
            return "Unknown";
        }
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTimeInMillis(ts.getTime());
        int year = cal.get(java.util.Calendar.YEAR);
        int month = cal.get(java.util.Calendar.MONTH) + 1;
        return String.format("%04d-%02d", year, month);
    }

    public List<Map<String, Object>> getCollectionTrend(int days) throws DatabaseException {
        int safeDays = Math.max(7, Math.min(days, 365));
        return submissionDAO.getDailyCollectionTrend(safeDays);
    }

    public void toggleUserStatus(int userId, boolean active) throws DatabaseException, ValidationException {
        if (userDAO.findById(userId) == null) {
            throw new ValidationException("User not found: " + userId);
        }
        userDAO.updateActive(userId, active);
    }

    public void updateMaterial(int id, int pointsPerUnit, boolean active) throws DatabaseException, ValidationException {
        if (pointsPerUnit <= 0) {
            throw new ValidationException("Points per unit must be greater than 0");
        }
        if (materialDAO.findById(id) == null) {
            throw new ValidationException("Material not found: " + id);
        }
        materialDAO.update(id, pointsPerUnit, active);
    }

    public Material createMaterial(String name, String description, String unitStr, int pointsPerUnit)
            throws DatabaseException, ValidationException {
        if (name == null || name.trim().isEmpty()) {
            throw new ValidationException("Material name is required");
        }
        if (pointsPerUnit <= 0) {
            throw new ValidationException("Points per unit must be positive");
        }
        MaterialUnit unit = MaterialUnit.fromString(unitStr);
        if (unit == null) {
            throw new ValidationException("Unit must be KG or PIECE");
        }
        Material m = new Material(0, name.trim(), description, unit, pointsPerUnit, true);
        materialDAO.create(m);
        return m;
    }

    public void updateStationStatus(int stationId, String status) throws DatabaseException, ValidationException {
        if (!"ACTIVE".equals(status) && !"MAINTENANCE".equals(status) && !"INACTIVE".equals(status)) {
            throw new ValidationException("Invalid station status: " + status);
        }
        if (stationDAO.findById(stationId) == null) {
            throw new ValidationException("Station not found: " + stationId);
        }
        stationDAO.updateStatus(stationId, status);
    }

    public Reward createReward(String name, String partner, String desc, String category, int points, String discount, int stock)
            throws DatabaseException, ValidationException {
        if (name == null || name.trim().isEmpty() || partner == null || partner.trim().isEmpty()) {
            throw new ValidationException("Reward name and partner business are required");
        }
        if (points <= 0 || stock < 0) {
            throw new ValidationException("Points must be positive and stock non-negative");
        }
        Reward r = new Reward(0, name.trim(), partner.trim(), desc != null ? desc.trim() : "", category != null ? category : "Voucher", points, discount, stock, true, null);
        rewardDAO.create(r);
        return r;
    }

    public void updateReward(int id, int pointsRequired, int stock, boolean active) throws DatabaseException, ValidationException {
        if (pointsRequired <= 0 || stock < 0) {
            throw new ValidationException("Points must be positive and stock non-negative");
        }
        rewardDAO.update(id, pointsRequired, stock, active);
    }
}
