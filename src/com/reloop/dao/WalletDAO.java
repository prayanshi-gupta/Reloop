package com.reloop.dao;

import com.reloop.exception.DatabaseException;
import com.reloop.model.Wallet;

import java.sql.*;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Handles database operations for customer wallets.
 * Supports ACID transactions for balance updates.
 */
public class WalletDAO {

    public void create(int customerId, Connection con) throws SQLException {
        String sql = "INSERT IGNORE INTO wallets (customer_id, balance) VALUES (?, 0)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            ps.executeUpdate();
        }
    }

    public Wallet findByCustomerId(int customerId) throws DatabaseException {
        try (Connection con = DBConnection.getConnection()) {
            return findByCustomerId(customerId, con);
        } catch (SQLException e) {
            throw new DatabaseException("Error finding wallet for customer " + customerId + ": " + e.getMessage(), e);
        }
    }

    public Wallet findByCustomerId(int customerId, Connection con) throws SQLException {
        String sql = "SELECT * FROM wallets WHERE customer_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Wallet(
                        rs.getInt("id"),
                        rs.getInt("customer_id"),
                        rs.getInt("balance")
                    );
                }
                return null;
            }
        }
    }

    public void creditPoints(int customerId, int points, Connection con) throws SQLException {
        String sql = "UPDATE wallets SET balance = balance + ? WHERE customer_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, points);
            ps.setInt(2, customerId);
            int rows = ps.executeUpdate();
            if (rows == 0) {
                create(customerId, con);
                ps.setInt(1, points);
                ps.setInt(2, customerId);
                ps.executeUpdate();
            }
        }
    }

    public boolean debitPoints(int customerId, int points, Connection con) throws SQLException {
        String sql = "UPDATE wallets SET balance = balance - ? WHERE customer_id = ? AND balance >= ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, points);
            ps.setInt(2, customerId);
            ps.setInt(3, points);
            return ps.executeUpdate() > 0;
        }
    }

    public Map<String, Object> getWalletSummary(int customerId) throws DatabaseException {
        Map<String, Object> summary = new LinkedHashMap<>();
        String sql = "SELECT w.id as wallet_id, w.customer_id, w.balance, " +
                     "COALESCE((SELECT SUM(points) FROM points_transactions WHERE wallet_id = w.id AND type = 'EARNED'), 0) as total_earned, " +
                     "COALESCE((SELECT SUM(points) FROM points_transactions WHERE wallet_id = w.id AND type = 'REDEEMED'), 0) as total_redeemed " +
                     "FROM wallets w WHERE w.customer_id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    summary.put("walletId", rs.getInt("wallet_id"));
                    summary.put("customerId", rs.getInt("customer_id"));
                    summary.put("balance", rs.getInt("balance"));
                    summary.put("totalEarned", rs.getInt("total_earned"));
                    summary.put("totalRedeemed", rs.getInt("total_redeemed"));
                } else {
                    summary.put("walletId", 0);
                    summary.put("customerId", customerId);
                    summary.put("balance", 0);
                    summary.put("totalEarned", 0);
                    summary.put("totalRedeemed", 0);
                }
            }
            return summary;
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching wallet summary: " + e.getMessage(), e);
        }
    }
}
