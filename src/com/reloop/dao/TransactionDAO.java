package com.reloop.dao;

import com.reloop.exception.DatabaseException;
import com.reloop.model.PointsTransaction;
import com.reloop.model.TransactionType;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles database logging for points transactions.
 */
public class TransactionDAO {

    public void create(PointsTransaction tx, Connection con) throws SQLException {
        String sql = "INSERT INTO points_transactions (wallet_id, submission_id, redemption_id, points, type, description) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, tx.getWalletId());
            if (tx.getSubmissionId() != null && tx.getSubmissionId() > 0) {
                ps.setInt(2, tx.getSubmissionId());
            } else {
                ps.setNull(2, Types.INTEGER);
            }
            if (tx.getRedemptionId() != null && tx.getRedemptionId() > 0) {
                ps.setInt(3, tx.getRedemptionId());
            } else {
                ps.setNull(3, Types.INTEGER);
            }
            ps.setInt(4, tx.getPoints());
            ps.setString(5, tx.getType().name());
            ps.setString(6, tx.getDescription());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    tx.setId(rs.getInt(1));
                }
            }
        }
    }

    public void createWithTimestamp(PointsTransaction tx, Timestamp createdAt, Connection con) throws SQLException {
        String sql = "INSERT INTO points_transactions (wallet_id, submission_id, redemption_id, points, type, description, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, tx.getWalletId());
            if (tx.getSubmissionId() != null && tx.getSubmissionId() > 0) {
                ps.setInt(2, tx.getSubmissionId());
            } else {
                ps.setNull(2, Types.INTEGER);
            }
            if (tx.getRedemptionId() != null && tx.getRedemptionId() > 0) {
                ps.setInt(3, tx.getRedemptionId());
            } else {
                ps.setNull(3, Types.INTEGER);
            }
            ps.setInt(4, tx.getPoints());
            ps.setString(5, tx.getType().name());
            ps.setString(6, tx.getDescription());
            ps.setTimestamp(7, createdAt);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    tx.setId(rs.getInt(1));
                }
            }
        }
    }

    public List<PointsTransaction> findByWalletId(int walletId) throws DatabaseException {
        List<PointsTransaction> list = new ArrayList<>();
        String sql = "SELECT * FROM points_transactions WHERE wallet_id = ? ORDER BY created_at DESC, id DESC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, walletId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
                return list;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching transactions: " + e.getMessage(), e);
        }
    }

    private PointsTransaction mapRow(ResultSet rs) throws SQLException {
        Integer subId = rs.getObject("submission_id") != null ? rs.getInt("submission_id") : null;
        Integer redId = null;
        String desc = null;
        try {
            redId = rs.getObject("redemption_id") != null ? rs.getInt("redemption_id") : null;
            desc = rs.getString("description");
        } catch (SQLException ignored) {}
        return new PointsTransaction(
            rs.getInt("id"),
            rs.getInt("wallet_id"),
            subId,
            redId,
            rs.getInt("points"),
            TransactionType.fromString(rs.getString("type")),
            desc,
            rs.getTimestamp("created_at")
        );
    }
}
