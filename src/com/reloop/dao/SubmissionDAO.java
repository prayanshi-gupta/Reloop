package com.reloop.dao;

import com.reloop.exception.DatabaseException;
import com.reloop.model.Submission;
import com.reloop.model.SubmissionStatus;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles database operations for recycling submissions.
 * Supports participating in managed transactions via passing existing Connection.
 */
public class SubmissionDAO {

    public int create(Submission sub, Connection con) throws SQLException {
        String sql = "INSERT INTO submissions (customer_id, station_id, status) VALUES (?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, sub.getCustomerId());
            ps.setInt(2, sub.getStationId());
            ps.setString(3, sub.getStatus().name());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    int id = rs.getInt(1);
                    sub.setId(id);
                    return id;
                }
            }
            throw new SQLException("Creating submission failed, no generated key.");
        }
    }

    public int createWithTimestamp(Submission sub, Timestamp createdAt, Timestamp verifiedAt, Connection con) throws SQLException {
        String sql = "INSERT INTO submissions (customer_id, station_id, operator_id, status, reject_reason, created_at, verified_at) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, sub.getCustomerId());
            ps.setInt(2, sub.getStationId());
            if (sub.getOperatorId() != null && sub.getOperatorId() > 0) {
                ps.setInt(3, sub.getOperatorId());
            } else {
                ps.setNull(3, Types.INTEGER);
            }
            ps.setString(4, sub.getStatus().name());
            ps.setString(5, sub.getRejectReason());
            ps.setTimestamp(6, createdAt);
            if (verifiedAt != null) {
                ps.setTimestamp(7, verifiedAt);
            } else {
                ps.setNull(7, Types.TIMESTAMP);
            }
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    int id = rs.getInt(1);
                    sub.setId(id);
                    return id;
                }
            }
            throw new SQLException("Creating submission failed, no generated key.");
        }
    }

    public Submission findById(int id) throws DatabaseException {
        String sql = "SELECT s.*, u.name as customer_name, st.name as station_name, op.name as operator_name " +
                     "FROM submissions s " +
                     "JOIN users u ON s.customer_id = u.id " +
                     "JOIN recycling_stations st ON s.station_id = st.id " +
                     "LEFT JOIN users op ON s.operator_id = op.id " +
                     "WHERE s.id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
                return null;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Error finding submission by ID: " + e.getMessage(), e);
        }
    }

    public List<Submission> findPendingByStationId(int stationId) throws DatabaseException {
        List<Submission> list = new ArrayList<>();
        String sql = "SELECT s.*, u.name as customer_name, st.name as station_name, NULL as operator_name " +
                     "FROM submissions s " +
                     "JOIN users u ON s.customer_id = u.id " +
                     "JOIN recycling_stations st ON s.station_id = st.id " +
                     "WHERE s.station_id = ? AND s.status = 'PENDING' " +
                     "ORDER BY s.created_at DESC, s.id DESC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, stationId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
                return list;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching pending submissions: " + e.getMessage(), e);
        }
    }

    public List<Submission> findHistoryByStationId(int stationId, int limit) throws DatabaseException {
        List<Submission> list = new ArrayList<>();
        String sql = "SELECT s.*, u.name as customer_name, st.name as station_name, op.name as operator_name " +
                     "FROM submissions s " +
                     "JOIN users u ON s.customer_id = u.id " +
                     "JOIN recycling_stations st ON s.station_id = st.id " +
                     "LEFT JOIN users op ON s.operator_id = op.id " +
                     "WHERE s.station_id = ? AND s.status IN ('VERIFIED', 'REJECTED') " +
                     "ORDER BY COALESCE(s.verified_at, s.created_at) DESC, s.id DESC " +
                     "LIMIT ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, stationId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
                return list;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching station verification history: " + e.getMessage(), e);
        }
    }

    public Map<String, Object> getStationStats(int stationId) throws DatabaseException {
        Map<String, Object> stats = new LinkedHashMap<>();
        String sql = "SELECT " +
                     "(SELECT COUNT(*) FROM submissions WHERE station_id = ? AND status = 'PENDING') as pending_count, " +
                     "(SELECT COUNT(*) FROM submissions WHERE station_id = ? AND status = 'VERIFIED') as verified_count, " +
                     "(SELECT COUNT(*) FROM submissions WHERE station_id = ? AND status = 'REJECTED') as rejected_count, " +
                     "(SELECT COUNT(*) FROM submissions WHERE station_id = ? AND DATE(created_at) = CURDATE()) as today_submissions, " +
                     "(SELECT COALESCE(SUM(si.quantity), 0) FROM submission_items si JOIN submissions s ON si.submission_id = s.id WHERE s.station_id = ? AND s.status = 'VERIFIED') as total_verified_qty, " +
                     "(SELECT COALESCE(SUM(si.points_earned), 0) FROM submission_items si JOIN submissions s ON si.submission_id = s.id WHERE s.station_id = ? AND s.status = 'VERIFIED') as total_points";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 1; i <= 6; i++) ps.setInt(i, stationId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    stats.put("pendingCount", rs.getInt("pending_count"));
                    stats.put("verifiedCount", rs.getInt("verified_count"));
                    stats.put("rejectedCount", rs.getInt("rejected_count"));
                    stats.put("todaySubmissions", rs.getInt("today_submissions"));
                    stats.put("totalVerifiedQuantity", rs.getDouble("total_verified_qty"));
                    stats.put("totalPointsAwarded", rs.getInt("total_points"));
                }
            }
            return stats;
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching station stats: " + e.getMessage(), e);
        }
    }

    public List<Submission> findByCustomerId(int customerId) throws DatabaseException {
        List<Submission> list = new ArrayList<>();
        String sql = "SELECT s.*, u.name as customer_name, st.name as station_name, op.name as operator_name " +
                     "FROM submissions s " +
                     "JOIN users u ON s.customer_id = u.id " +
                     "JOIN recycling_stations st ON s.station_id = st.id " +
                     "LEFT JOIN users op ON s.operator_id = op.id " +
                     "WHERE s.customer_id = ? " +
                     "ORDER BY s.created_at DESC, s.id DESC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
                return list;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching customer submissions: " + e.getMessage(), e);
        }
    }

    public List<Submission> findRecentAll(int limit) throws DatabaseException {
        List<Submission> list = new ArrayList<>();
        String sql = "SELECT s.*, u.name as customer_name, st.name as station_name, op.name as operator_name " +
                     "FROM submissions s " +
                     "JOIN users u ON s.customer_id = u.id " +
                     "JOIN recycling_stations st ON s.station_id = st.id " +
                     "LEFT JOIN users op ON s.operator_id = op.id " +
                     "ORDER BY s.created_at DESC, s.id DESC " +
                     "LIMIT ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
                return list;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching recent submissions: " + e.getMessage(), e);
        }
    }

    public List<Map<String, Object>> getDailyCollectionTrend(int days) throws DatabaseException {
        List<Map<String, Object>> list = new ArrayList<>();
        String sql = "SELECT DATE(s.created_at) as day_date, " +
                     "COUNT(DISTINCT s.id) as sub_count, " +
                     "COALESCE(SUM(CASE WHEN s.status = 'VERIFIED' THEN si.quantity ELSE 0 END), 0) as total_qty, " +
                     "COALESCE(SUM(CASE WHEN s.status = 'VERIFIED' THEN si.points_earned ELSE 0 END), 0) as total_pts " +
                     "FROM submissions s " +
                     "LEFT JOIN submission_items si ON s.id = si.submission_id " +
                     "WHERE s.created_at >= DATE_SUB(CURDATE(), INTERVAL ? DAY) " +
                     "GROUP BY DATE(s.created_at) " +
                     "ORDER BY day_date ASC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, days);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("date", rs.getDate("day_date").toString());
                    row.put("submissions", rs.getInt("sub_count"));
                    row.put("quantity", rs.getDouble("total_qty"));
                    row.put("points", rs.getInt("total_pts"));
                    list.add(row);
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching collection trend: " + e.getMessage(), e);
        }
    }

    public void updateStatus(int submissionId, SubmissionStatus status, Integer operatorId, String rejectReason, Connection con) throws SQLException {
        String sql = "UPDATE submissions SET status = ?, operator_id = ?, reject_reason = ?, " +
                     "verified_at = (CASE WHEN ? = 'VERIFIED' THEN CURRENT_TIMESTAMP ELSE NULL END) " +
                     "WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, status.name());
            if (operatorId != null && operatorId > 0) {
                ps.setInt(2, operatorId);
            } else {
                ps.setNull(2, Types.INTEGER);
            }
            ps.setString(3, rejectReason);
            ps.setString(4, status.name());
            ps.setInt(5, submissionId);
            ps.executeUpdate();
        }
    }

    private Submission mapRow(ResultSet rs) throws SQLException {
        Submission sub = new Submission(
            rs.getInt("id"),
            rs.getInt("customer_id"),
            rs.getInt("station_id"),
            rs.getObject("operator_id") != null ? rs.getInt("operator_id") : null,
            SubmissionStatus.fromString(rs.getString("status")),
            rs.getString("reject_reason"),
            rs.getTimestamp("created_at"),
            rs.getTimestamp("verified_at")
        );
        sub.setCustomerName(rs.getString("customer_name"));
        sub.setStationName(rs.getString("station_name"));
        sub.setOperatorName(rs.getString("operator_name"));
        return sub;
    }
}
