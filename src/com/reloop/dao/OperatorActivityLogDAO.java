package com.reloop.dao;

import com.reloop.exception.DatabaseException;
import com.reloop.model.OperatorActivityLog;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles database operations for operator activity logs (audit trail).
 * Records which operator verified or rejected which submission and when.
 */
public class OperatorActivityLogDAO {

    public int create(int operatorId, String operatorName, int submissionId,
                      String action, String details, Connection con) throws SQLException {
        String sql = "INSERT INTO operator_activity_logs (operator_id, submission_id, action, details) " +
                     "VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, operatorId);
            ps.setInt(2, submissionId);
            ps.setString(3, action);
            ps.setString(4, details);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
            throw new SQLException("Creating activity log failed, no generated key.");
        }
    }

    public List<OperatorActivityLog> findRecent(int limit) throws DatabaseException {
        List<OperatorActivityLog> list = new ArrayList<>();
        String sql = "SELECT oal.*, u.name as operator_name " +
                     "FROM operator_activity_logs oal " +
                     "JOIN users u ON oal.operator_id = u.id " +
                     "ORDER BY oal.created_at DESC, oal.id DESC " +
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
            throw new DatabaseException("Error fetching activity logs: " + e.getMessage(), e);
        }
    }

    public List<OperatorActivityLog> findBySubmission(int submissionId) throws DatabaseException {
        List<OperatorActivityLog> list = new ArrayList<>();
        String sql = "SELECT oal.*, u.name as operator_name " +
                     "FROM operator_activity_logs oal " +
                     "JOIN users u ON oal.operator_id = u.id " +
                     "WHERE oal.submission_id = ? " +
                     "ORDER BY oal.created_at ASC, oal.id ASC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, submissionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
                return list;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching activity logs for submission: " + e.getMessage(), e);
        }
    }

    private OperatorActivityLog mapRow(ResultSet rs) throws SQLException {
        return new OperatorActivityLog(
            rs.getInt("id"),
            rs.getInt("operator_id"),
            rs.getString("operator_name"),
            rs.getInt("submission_id"),
            rs.getString("action"),
            rs.getString("details"),
            rs.getTimestamp("created_at")
        );
    }
}
