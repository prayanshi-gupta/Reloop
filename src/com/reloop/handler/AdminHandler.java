package com.reloop.handler;

import com.reloop.exception.DatabaseException;
import com.reloop.exception.ValidationException;
import com.reloop.model.Material;
import com.reloop.model.Reward;
import com.reloop.model.Role;
import com.reloop.model.UserSession;
import com.reloop.service.AdminService;
import com.reloop.service.SessionManager;
import com.reloop.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Handles /api/admin endpoints: overview, trends, user status, materials, stations, and rewards management.
 */
public class AdminHandler extends BaseHttpHandler {

    private final AdminService adminService = new AdminService();

    public AdminHandler(SessionManager sessionManager) {
        super(sessionManager);
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (handleCorsPreflight(exchange)) return;

        UserSession session = authenticate(exchange);
        if (session == null || session.getRole() != Role.ADMIN) {
            sendError(exchange, 403, "Administrator privilege required");
            return;
        }

        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        try {
            if ("GET".equalsIgnoreCase(method) && path.endsWith("/leaderboard")) {
                List<Map<String, Object>> leaderboard = adminService.getTopCustomersByPoints(50);
                sendSuccess(exchange, leaderboard);
            } else if ("GET".equalsIgnoreCase(method) && path.endsWith("/overview")) {
                sendSuccess(exchange, adminService.getAdminDashboardData());
            } else if ("GET".equalsIgnoreCase(method) && path.endsWith("/trend")) {
                String query = exchange.getRequestURI().getQuery();
                int days = com.reloop.util.StringParseUtil.getIntQueryParam(query, "days", 30);
                sendSuccess(exchange, adminService.getCollectionTrend(days));
            } else if ("POST".equalsIgnoreCase(method) && path.endsWith("/users/toggle-status")) {
                Map<String, Object> req = JsonUtil.parseJsonObject(readRequestBody(exchange));
                int userId = req.get("userId") instanceof Number ? ((Number) req.get("userId")).intValue() : 0;
                boolean active = req.get("active") instanceof Boolean ? (Boolean) req.get("active") : true;
                adminService.toggleUserStatus(userId, active);
                sendSuccess(exchange, Map.of("userId", userId, "active", active));
            } else if ("POST".equalsIgnoreCase(method) && path.endsWith("/materials/update")) {
                Map<String, Object> req = JsonUtil.parseJsonObject(readRequestBody(exchange));
                int id = req.get("id") instanceof Number ? ((Number) req.get("id")).intValue() : 0;
                int pts = req.get("pointsPerUnit") instanceof Number ? ((Number) req.get("pointsPerUnit")).intValue() : 0;
                boolean active = req.get("active") instanceof Boolean ? (Boolean) req.get("active") : true;
                adminService.updateMaterial(id, pts, active);
                sendSuccess(exchange, Map.of("id", id, "pointsPerUnit", pts, "active", active));
            } else if ("POST".equalsIgnoreCase(method) && path.endsWith("/materials/create")) {
                Map<String, Object> req = JsonUtil.parseJsonObject(readRequestBody(exchange));
                Material created = adminService.createMaterial(
                    (String) req.get("name"),
                    (String) req.get("description"),
                    (String) req.get("unit"),
                    req.get("pointsPerUnit") instanceof Number ? ((Number) req.get("pointsPerUnit")).intValue() : 0
                );
                sendSuccess(exchange, created);
            } else if ("POST".equalsIgnoreCase(method) && path.endsWith("/stations/status")) {
                Map<String, Object> req = JsonUtil.parseJsonObject(readRequestBody(exchange));
                int stationId = req.get("stationId") instanceof Number ? ((Number) req.get("stationId")).intValue() : 0;
                String status = (String) req.get("status");
                adminService.updateStationStatus(stationId, status);
                sendSuccess(exchange, Map.of("stationId", stationId, "status", status));
            } else if ("POST".equalsIgnoreCase(method) && path.endsWith("/rewards/create")) {
                Map<String, Object> req = JsonUtil.parseJsonObject(readRequestBody(exchange));
                Reward created = adminService.createReward(
                    (String) req.get("name"),
                    (String) req.get("partnerBusiness"),
                    (String) req.get("description"),
                    (String) req.get("category"),
                    req.get("pointsRequired") instanceof Number ? ((Number) req.get("pointsRequired")).intValue() : 0,
                    (String) req.get("discountValue"),
                    req.get("stock") instanceof Number ? ((Number) req.get("stock")).intValue() : 25
                );
                sendSuccess(exchange, created);
            } else if ("POST".equalsIgnoreCase(method) && path.endsWith("/rewards/update")) {
                Map<String, Object> req = JsonUtil.parseJsonObject(readRequestBody(exchange));
                int id = req.get("id") instanceof Number ? ((Number) req.get("id")).intValue() : 0;
                int pts = req.get("pointsRequired") instanceof Number ? ((Number) req.get("pointsRequired")).intValue() : 0;
                int stock = req.get("stock") instanceof Number ? ((Number) req.get("stock")).intValue() : 0;
                boolean active = req.get("active") instanceof Boolean ? (Boolean) req.get("active") : true;
                adminService.updateReward(id, pts, stock, active);
                sendSuccess(exchange, Map.of("id", id, "pointsRequired", pts, "stock", stock, "active", active));
            } else {
                sendError(exchange, 404, "Endpoint not found: " + path);
            }
        } catch (ValidationException e) {
            sendError(exchange, 400, e.getMessage());
        } catch (DatabaseException e) {
            sendError(exchange, 500, "Database error: " + e.getMessage());
        } catch (Exception e) {
            sendError(exchange, 500, "Internal error: " + e.getMessage());
        }
    }
}
