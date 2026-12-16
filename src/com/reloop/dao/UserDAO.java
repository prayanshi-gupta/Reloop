package com.reloop.dao;

import com.reloop.exception.DatabaseException;
import com.reloop.model.*;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles database operations for Users (Customers, Operators, Admins).
 * Uses PreparedStatement to prevent SQL injection.
 * Demonstrates: JDBC CRUD, Polymorphic mapping to Customer/Operator/Admin subclasses.
 */
public class UserDAO {

    public int create(User user) throws DatabaseException {
        try (Connection con = DBConnection.getConnection()) {
            return create(user, con);
        } catch (SQLException e) {
            throw new DatabaseException("Database error creating user: " + e.getMessage(), e);
        }
    }

    public int create(User user, Connection con) throws SQLException {
        String sql = "INSERT INTO users (name, email, password_hash, role, phone, station_id, active) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getName());
            ps.setString(2, user.getEmail().toLowerCase().trim());
            ps.setString(3, user.getPasswordHash());
            ps.setString(4, user.getRole().name());
            ps.setString(5, user.getPhone());
            if (user.getStationId() != null && user.getStationId() > 0) {
                ps.setInt(6, user.getStationId());
            } else {
                ps.setNull(6, Types.INTEGER);
            }
            ps.setBoolean(7, user.isActive());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    int id = rs.getInt(1);
                    user.setId(id);
                    return id;
                }
            }
            throw new SQLException("Creating user failed, no ID obtained.");
        }
    }

    public User findByEmail(String email) throws DatabaseException {
        String sql = "SELECT u.*, s.name as station_name FROM users u " +
                     "LEFT JOIN recycling_stations s ON u.station_id = s.id " +
                     "WHERE LOWER(u.email) = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, email.toLowerCase().trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
                return null;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Error finding user by email: " + e.getMessage(), e);
        }
    }

    public User findById(int id) throws DatabaseException {
        String sql = "SELECT u.*, s.name as station_name FROM users u " +
                     "LEFT JOIN recycling_stations s ON u.station_id = s.id " +
                     "WHERE u.id = ?";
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
            throw new DatabaseException("Error finding user by ID: " + e.getMessage(), e);
        }
    }

    public List<User> findAll() throws DatabaseException {
        List<User> list = new ArrayList<>();
        String sql = "SELECT u.*, s.name as station_name, w.balance as wallet_balance, " +
                     "(SELECT COUNT(*) FROM submissions sub WHERE sub.customer_id = u.id) as total_subs " +
                     "FROM users u " +
                     "LEFT JOIN recycling_stations s ON u.station_id = s.id " +
                     "LEFT JOIN wallets w ON w.customer_id = u.id " +
                     "ORDER BY u.id ASC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                User u = mapRow(rs);
                if (u instanceof Customer) {
                    Customer c = (Customer) u;
                    c.setCurrentPointsBalance(rs.getInt("wallet_balance"));
                    c.setTotalSubmissions(rs.getInt("total_subs"));
                }
                list.add(u);
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching users: " + e.getMessage(), e);
        }
    }

    public void updateActive(int userId, boolean active) throws DatabaseException {
        String sql = "UPDATE users SET active = ? WHERE id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setBoolean(1, active);
            ps.setInt(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Error updating user status: " + e.getMessage(), e);
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String name = rs.getString("name");
        String email = rs.getString("email");
        String passwordHash = rs.getString("password_hash");
        Role role = Role.fromString(rs.getString("role"));
        String phone = rs.getString("phone");
        int stationIdVal = rs.getInt("station_id");
        Integer stationId = rs.wasNull() ? null : stationIdVal;
        Timestamp createdAt = rs.getTimestamp("created_at");
        boolean active = true;
        try {
            active = rs.getBoolean("active");
        } catch (SQLException ignored) {}

        User u;
        if (role == Role.OPERATOR) {
            Operator op = new Operator(id, name, email, passwordHash, phone, stationId, createdAt);
            op.setStationName(rs.getString("station_name"));
            u = op;
        } else if (role == Role.ADMIN) {
            u = new Admin(id, name, email, passwordHash, phone, createdAt);
        } else {
            u = new Customer(id, name, email, passwordHash, phone, createdAt);
        }
        u.setActive(active);
        return u;
    }
}
