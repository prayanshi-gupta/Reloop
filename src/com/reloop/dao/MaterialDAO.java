package com.reloop.dao;

import com.reloop.exception.DatabaseException;
import com.reloop.model.Material;
import com.reloop.model.MaterialUnit;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles database operations for recyclable materials.
 */
public class MaterialDAO {

    public List<Material> findAllActive() throws DatabaseException {
        List<Material> list = new ArrayList<>();
        String sql = "SELECT * FROM materials WHERE active = TRUE ORDER BY name ASC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching active materials: " + e.getMessage(), e);
        }
    }

    public List<Material> findAll() throws DatabaseException {
        List<Material> list = new ArrayList<>();
        String sql = "SELECT * FROM materials ORDER BY id ASC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseException("Error fetching all materials: " + e.getMessage(), e);
        }
    }

    public Material findById(int id) throws DatabaseException {
        String sql = "SELECT * FROM materials WHERE id = ?";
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
            throw new DatabaseException("Error finding material by ID: " + e.getMessage(), e);
        }
    }

    public List<Material> findByStationId(int stationId) throws DatabaseException {
        List<Material> list = new ArrayList<>();
        String sql = "SELECT m.* FROM materials m " +
                     "INNER JOIN station_materials sm ON m.id = sm.material_id " +
                     "WHERE sm.station_id = ? AND m.active = TRUE " +
                     "ORDER BY m.name ASC";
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
            throw new DatabaseException("Error fetching station materials: " + e.getMessage(), e);
        }
    }

    public int create(Material material) throws DatabaseException {
        String sql = "INSERT INTO materials (name, description, unit, points_per_unit, active) VALUES (?, ?, ?, ?, ?)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, material.getName().trim());
            ps.setString(2, material.getDescription());
            ps.setString(3, material.getUnit().name());
            ps.setInt(4, material.getPointsPerUnit());
            ps.setBoolean(5, material.isActive());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    int id = rs.getInt(1);
                    material.setId(id);
                    return id;
                }
            }
            throw new DatabaseException("Failed to create material");
        } catch (SQLException e) {
            throw new DatabaseException("Error creating material: " + e.getMessage(), e);
        }
    }

    public void update(int id, int pointsPerUnit, boolean active) throws DatabaseException {
        String sql = "UPDATE materials SET points_per_unit = ?, active = ? WHERE id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, pointsPerUnit);
            ps.setBoolean(2, active);
            ps.setInt(3, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Error updating material: " + e.getMessage(), e);
        }
    }

    private Material mapRow(ResultSet rs) throws SQLException {
        String desc = null;
        try {
            desc = rs.getString("description");
        } catch (SQLException ignored) {}
        return new Material(
            rs.getInt("id"),
            rs.getString("name"),
            desc,
            MaterialUnit.fromString(rs.getString("unit")),
            rs.getInt("points_per_unit"),
            rs.getBoolean("active")
        );
    }
}
