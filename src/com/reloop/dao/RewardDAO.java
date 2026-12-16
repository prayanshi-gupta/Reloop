package com.reloop.dao;

import com.reloop.exception.DatabaseException;
import com.reloop.model.Reward;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles database operations for partner business rewards and discount coupons.
 */
public class RewardDAO {

    public List<Reward> findAllActive() throws DatabaseException {
        List<Reward> list = new ArrayList<>();
        String sql = "SELECT * FROM rewards WHERE active = TRUE ORDER BY points_required ASC, id ASC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching active rewards: " + e.getMessage(), e);
        }
    }

    public List<Reward> findAll() throws DatabaseException {
        List<Reward> list = new ArrayList<>();
        String sql = "SELECT * FROM rewards ORDER BY id ASC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching rewards: " + e.getMessage(), e);
        }
    }

    public Reward findById(int id) throws DatabaseException {
        String sql = "SELECT * FROM rewards WHERE id = ?";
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
            throw new DatabaseException("Error finding reward: " + e.getMessage(), e);
        }
    }

    public int create(Reward reward) throws DatabaseException {
        try (Connection con = DBConnection.getConnection()) {
            return create(reward, con);
        } catch (SQLException e) {
            throw new DatabaseException("Error creating reward: " + e.getMessage(), e);
        }
    }

    public int create(Reward reward, Connection con) throws SQLException {
        String sql = "INSERT INTO rewards (name, partner_business, description, category, points_required, discount_value, stock, active) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, reward.getName());
            ps.setString(2, reward.getPartnerBusiness());
            ps.setString(3, reward.getDescription());
            ps.setString(4, reward.getCategory());
            ps.setInt(5, reward.getPointsRequired());
            ps.setString(6, reward.getDiscountValue());
            ps.setInt(7, reward.getStock());
            ps.setBoolean(8, reward.isActive());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    int id = rs.getInt(1);
                    reward.setId(id);
                    return id;
                }
            }
            throw new SQLException("Creating reward failed, no generated key.");
        }
    }

    public boolean decrementStock(int rewardId, Connection con) throws SQLException {
        String sql = "UPDATE rewards SET stock = stock - 1 WHERE id = ? AND active = TRUE AND stock > 0";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, rewardId);
            return ps.executeUpdate() > 0;
        }
    }

    public void update(int id, int pointsRequired, int stock, boolean active) throws DatabaseException {
        String sql = "UPDATE rewards SET points_required = ?, stock = ?, active = ? WHERE id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, pointsRequired);
            ps.setInt(2, stock);
            ps.setBoolean(3, active);
            ps.setInt(4, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Error updating reward: " + e.getMessage(), e);
        }
    }

    private Reward mapRow(ResultSet rs) throws SQLException {
        return new Reward(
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
    }
}
