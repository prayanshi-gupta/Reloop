package com.reloop.dao;

import com.reloop.exception.DatabaseException;
import com.reloop.model.RewardRedemption;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles database operations for customer reward redemptions.
 */
public class RedemptionDAO {

    public int create(RewardRedemption red, Timestamp redeemedAt, Connection con) throws SQLException {
        String sql = "INSERT INTO reward_redemptions (customer_id, reward_id, points_spent, voucher_code, status, redeemed_at) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, red.getCustomerId());
            ps.setInt(2, red.getRewardId());
            ps.setInt(3, red.getPointsSpent());
            ps.setString(4, red.getVoucherCode());
            ps.setString(5, red.getStatus() != null ? red.getStatus() : "COMPLETED");
            ps.setTimestamp(6, redeemedAt != null ? redeemedAt : new Timestamp(System.currentTimeMillis()));
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    int id = rs.getInt(1);
                    red.setId(id);
                    return id;
                }
            }
            throw new SQLException("Creating redemption failed, no generated key.");
        }
    }

    public List<RewardRedemption> findByCustomerId(int customerId) throws DatabaseException {
        List<RewardRedemption> list = new ArrayList<>();
        String sql = "SELECT rr.*, u.name as customer_name, r.name as reward_name, r.partner_business, r.discount_value " +
                     "FROM reward_redemptions rr " +
                     "JOIN users u ON rr.customer_id = u.id " +
                     "JOIN rewards r ON rr.reward_id = r.id " +
                     "WHERE rr.customer_id = ? " +
                     "ORDER BY rr.redeemed_at DESC, rr.id DESC";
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
            throw new DatabaseException("Error fetching customer redemptions: " + e.getMessage(), e);
        }
    }

    public List<RewardRedemption> findRecentAll(int limit) throws DatabaseException {
        List<RewardRedemption> list = new ArrayList<>();
        String sql = "SELECT rr.*, u.name as customer_name, r.name as reward_name, r.partner_business, r.discount_value " +
                     "FROM reward_redemptions rr " +
                     "JOIN users u ON rr.customer_id = u.id " +
                     "JOIN rewards r ON rr.reward_id = r.id " +
                     "ORDER BY rr.redeemed_at DESC, rr.id DESC " +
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
            throw new DatabaseException("Error fetching recent redemptions: " + e.getMessage(), e);
        }
    }

    private RewardRedemption mapRow(ResultSet rs) throws SQLException {
        RewardRedemption red = new RewardRedemption(
            rs.getInt("id"),
            rs.getInt("customer_id"),
            rs.getInt("reward_id"),
            rs.getInt("points_spent"),
            rs.getString("voucher_code"),
            rs.getString("status"),
            rs.getTimestamp("redeemed_at")
        );
        red.setCustomerName(rs.getString("customer_name"));
        red.setRewardName(rs.getString("reward_name"));
        red.setPartnerBusiness(rs.getString("partner_business"));
        red.setDiscountValue(rs.getString("discount_value"));
        return red;
    }
}
