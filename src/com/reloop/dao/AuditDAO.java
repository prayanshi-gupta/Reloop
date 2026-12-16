package com.reloop.dao;

import com.reloop.exception.DatabaseException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Handles system-wide audit and metric queries for the Admin dashboard and public landing stats.
 */
public class AuditDAO {

    public Map<String, Object> getSystemOverview() throws DatabaseException {
        Map<String, Object> stats = new LinkedHashMap<>();
        String sql = "SELECT " +
                     "(SELECT COUNT(*) FROM users WHERE role = 'CUSTOMER') as total_customers, " +
                     "(SELECT COUNT(*) FROM users WHERE role = 'OPERATOR') as total_operators, " +
                     "(SELECT COUNT(*) FROM users WHERE role = 'ADMIN') as total_admins, " +
                     "(SELECT COUNT(*) FROM recycling_stations) as total_stations, " +
                     "(SELECT COUNT(*) FROM recycling_stations WHERE status = 'ACTIVE') as active_stations, " +
                     "(SELECT COUNT(*) FROM materials WHERE active = TRUE) as total_materials, " +
                     "(SELECT COUNT(*) FROM submissions) as total_submissions, " +
                     "(SELECT COUNT(*) FROM submissions WHERE status = 'VERIFIED') as verified_submissions, " +
                     "(SELECT COUNT(*) FROM submissions WHERE status = 'PENDING') as pending_submissions, " +
                     "(SELECT COUNT(*) FROM submissions WHERE status = 'REJECTED') as rejected_submissions, " +
                     "(SELECT COALESCE(SUM(points), 0) FROM points_transactions WHERE type = 'EARNED') as total_points_distributed, " +
                     "(SELECT COALESCE(SUM(points), 0) FROM points_transactions WHERE type = 'REDEEMED') as total_points_redeemed, " +
                     "(SELECT COUNT(*) FROM reward_redemptions) as total_redemptions, " +
                     "(SELECT COALESCE(SUM(si.quantity), 0) FROM submission_items si JOIN submissions s ON si.submission_id = s.id WHERE s.status = 'VERIFIED') as total_recycled_quantity, " +
                     "(SELECT COALESCE((SELECT m.name FROM submission_items si JOIN submissions s ON si.submission_id = s.id JOIN materials m ON si.material_id = m.id WHERE s.status = 'VERIFIED' GROUP BY m.id, m.name ORDER BY SUM(si.quantity) DESC LIMIT 1), 'None')) as most_recycled_material";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                stats.put("totalCustomers", rs.getInt("total_customers"));
                stats.put("totalOperators", rs.getInt("total_operators"));
                stats.put("totalAdmins", rs.getInt("total_admins"));
                stats.put("totalStations", rs.getInt("total_stations"));
                stats.put("activeStations", rs.getInt("active_stations"));
                stats.put("totalMaterials", rs.getInt("total_materials"));
                stats.put("totalSubmissions", rs.getInt("total_submissions"));
                stats.put("verifiedSubmissions", rs.getInt("verified_submissions"));
                stats.put("pendingSubmissions", rs.getInt("pending_submissions"));
                stats.put("rejectedSubmissions", rs.getInt("rejected_submissions"));
                stats.put("totalPointsDistributed", rs.getInt("total_points_distributed"));
                stats.put("totalPointsRedeemed", rs.getInt("total_points_redeemed"));
                stats.put("totalRedemptions", rs.getInt("total_redemptions"));
                stats.put("totalRecycledQuantity", rs.getDouble("total_recycled_quantity"));
                stats.put("mostRecycledMaterial", rs.getString("most_recycled_material"));
            }
            return stats;
        } catch (SQLException e) {
            throw new DatabaseException("Error calculating system overview metrics: " + e.getMessage(), e);
        }
    }
}
