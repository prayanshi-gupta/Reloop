package com.reloop.dao;

import com.reloop.exception.DatabaseException;
import com.reloop.model.Staff;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles database operations for station staff members.
 * All queries use PreparedStatement to prevent SQL injection.
 */
public class StaffDAO {

    public List<Staff> findAll() throws DatabaseException {
        List<Staff> list = new ArrayList<>();
        String sql = "SELECT s.*, st.name as station_name " +
                     "FROM staff s " +
                     "LEFT JOIN recycling_stations st ON s.station_id = st.id " +
                     "ORDER BY s.id ASC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching staff: " + e.getMessage(), e);
        }
    }

    public List<Staff> findByStationId(int stationId) throws DatabaseException {
        List<Staff> list = new ArrayList<>();
        String sql = "SELECT s.*, st.name as station_name " +
                     "FROM staff s " +
                     "LEFT JOIN recycling_stations st ON s.station_id = st.id " +
                     "WHERE s.station_id = ? " +
                     "ORDER BY s.id ASC";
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
            throw new DatabaseException("Error fetching staff for station: " + e.getMessage(), e);
        }
    }

    public Staff findById(int id) throws DatabaseException {
        String sql = "SELECT s.*, st.name as station_name " +
                     "FROM staff s " +
                     "LEFT JOIN recycling_stations st ON s.station_id = st.id " +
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
            throw new DatabaseException("Error finding staff: " + e.getMessage(), e);
        }
    }

    public int create(Staff staff) throws DatabaseException {
        String sql = "INSERT INTO staff (name, role_title, station_id, phone, shift_info, active) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, staff.getName());
            ps.setString(2, staff.getRoleTitle());
            ps.setInt(3, staff.getStationId());
            ps.setString(4, staff.getPhone());
            ps.setString(5, staff.getShiftInfo());
            ps.setBoolean(6, staff.isActive());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    int id = rs.getInt(1);
                    staff.setId(id);
                    return id;
                }
            }
            throw new DatabaseException("Failed to create staff, no ID obtained.");
        } catch (SQLException e) {
            throw new DatabaseException("Error creating staff: " + e.getMessage(), e);
        }
    }

    public void update(int id, String name, String roleTitle, int stationId,
                       String phone, String shiftInfo, boolean active) throws DatabaseException {
        String sql = "UPDATE staff SET name = ?, role_title = ?, station_id = ?, " +
                     "phone = ?, shift_info = ?, active = ? WHERE id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, roleTitle);
            ps.setInt(3, stationId);
            ps.setString(4, phone);
            ps.setString(5, shiftInfo);
            ps.setBoolean(6, active);
            ps.setInt(7, id);
            int rows = ps.executeUpdate();
            if (rows == 0) {
                throw new DatabaseException("Staff not found: " + id);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Error updating staff: " + e.getMessage(), e);
        }
    }

    public void delete(int id) throws DatabaseException {
        String sql = "DELETE FROM staff WHERE id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            int rows = ps.executeUpdate();
            if (rows == 0) {
                throw new DatabaseException("Staff not found: " + id);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Error deleting staff: " + e.getMessage(), e);
        }
    }

    private Staff mapRow(ResultSet rs) throws SQLException {
        Staff staff = new Staff(
            rs.getInt("id"),
            rs.getString("name"),
            rs.getString("role_title"),
            rs.getInt("station_id"),
            rs.getString("phone"),
            rs.getString("shift_info"),
            rs.getBoolean("active"),
            rs.getTimestamp("created_at")
        );
        staff.setStationName(rs.getString("station_name"));
        return staff;
    }
}
