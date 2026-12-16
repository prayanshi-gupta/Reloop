package com.reloop.dao;

import com.reloop.exception.DatabaseException;
import com.reloop.model.RecyclingStation;
import com.reloop.model.StationSummary;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles database operations for recycling stations and aggregated summaries.
 */
public class StationDAO {

    public List<RecyclingStation> findAll() throws DatabaseException {
        List<RecyclingStation> list = new ArrayList<>();
        String sql = "SELECT * FROM recycling_stations ORDER BY id ASC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching recycling stations: " + e.getMessage(), e);
        }
    }

    public RecyclingStation findById(int id) throws DatabaseException {
        String sql = "SELECT * FROM recycling_stations WHERE id = ?";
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
            throw new DatabaseException("Error finding station by ID: " + e.getMessage(), e);
        }
    }

    public RecyclingStation findByName(String name) throws DatabaseException {
        String sql = "SELECT * FROM recycling_stations WHERE name = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
                return null;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Error finding station by name: " + e.getMessage(), e);
        }
    }

    public void updateStatus(int id, String status) throws DatabaseException {
        String sql = "UPDATE recycling_stations SET status = ? WHERE id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Error updating station status: " + e.getMessage(), e);
        }
    }

    public List<StationSummary> getStationSummaries() throws DatabaseException {
        List<StationSummary> list = new ArrayList<>();
        String sql = "SELECT s.id, s.name, s.area, s.status, " +
                     "COALESCE((SELECT GROUP_CONCAT(op.name SEPARATOR ', ') FROM users op WHERE op.station_id = s.id AND op.role = 'OPERATOR'), 'Unassigned') as operator_name, " +
                     "COUNT(sub.id) as total_sub, " +
                     "COALESCE(SUM(CASE WHEN sub.status = 'VERIFIED' THEN 1 ELSE 0 END), 0) as verified_sub, " +
                     "COALESCE(SUM(CASE WHEN sub.status = 'PENDING' THEN 1 ELSE 0 END), 0) as pending_sub, " +
                     "COALESCE(SUM(CASE WHEN sub.status = 'REJECTED' THEN 1 ELSE 0 END), 0) as rejected_sub, " +
                     "COALESCE(SUM(CASE WHEN sub.status = 'VERIFIED' THEN ( " +
                     "    SELECT COALESCE(SUM(si.quantity), 0) FROM submission_items si WHERE si.submission_id = sub.id " +
                     ") ELSE 0 END), 0) as total_qty, " +
                     "COALESCE(SUM(CASE WHEN sub.status = 'VERIFIED' THEN ( " +
                     "    SELECT COALESCE(SUM(si.points_earned), 0) FROM submission_items si WHERE si.submission_id = sub.id " +
                     ") ELSE 0 END), 0) as total_pts " +
                     "FROM recycling_stations s " +
                     "LEFT JOIN submissions sub ON s.id = sub.station_id " +
                     "GROUP BY s.id, s.name, s.area, s.status " +
                     "ORDER BY total_pts DESC, s.id ASC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                StationSummary ss = new StationSummary(
                    rs.getInt("id"),
                    rs.getString("name"),
                    rs.getString("area"),
                    rs.getInt("total_sub"),
                    rs.getInt("verified_sub"),
                    rs.getInt("total_pts")
                );
                ss.setStatus(rs.getString("status"));
                ss.setOperatorName(rs.getString("operator_name"));
                ss.setPendingSubmissions(rs.getInt("pending_sub"));
                ss.setRejectedSubmissions(rs.getInt("rejected_sub"));
                ss.setTotalQuantity(rs.getDouble("total_qty"));
                list.add(ss);
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching station summaries: " + e.getMessage(), e);
        }
    }

    private RecyclingStation mapRow(ResultSet rs) throws SQLException {
        String status = "ACTIVE";
        try {
            status = rs.getString("status");
        } catch (SQLException ignored) {}
        return new RecyclingStation(
            rs.getInt("id"),
            rs.getString("name"),
            rs.getString("address"),
            rs.getString("area"),
            rs.getTime("open_time"),
            rs.getTime("close_time"),
            status
        );
    }
}
