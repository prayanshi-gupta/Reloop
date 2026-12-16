package com.reloop.handler;

import com.reloop.dao.AuditDAO;
import com.reloop.exception.DatabaseException;
import com.reloop.service.SessionManager;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Handles /api/public/stats for displaying live non-sensitive platform impact numbers on index.html.
 */
public class PublicStatsHandler extends BaseHttpHandler {

    private final AuditDAO auditDAO = new AuditDAO();

    public PublicStatsHandler(SessionManager sessionManager) {
        super(sessionManager);
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (handleCorsPreflight(exchange)) return;

        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method not allowed");
            return;
        }

        try {
            Map<String, Object> overview = auditDAO.getSystemOverview();
            Map<String, Object> pub = new LinkedHashMap<>();
            int customers = ((Number) overview.getOrDefault("totalCustomers", 0)).intValue();
            int operators = ((Number) overview.getOrDefault("totalOperators", 0)).intValue();
            pub.put("totalRecycledQuantity", overview.getOrDefault("totalRecycledQuantity", 0));
            pub.put("activeUsers", customers + operators);
            pub.put("totalStations", overview.getOrDefault("totalStations", 0));
            pub.put("totalPointsDistributed", overview.getOrDefault("totalPointsDistributed", 0));
            pub.put("totalSubmissions", overview.getOrDefault("totalSubmissions", 0));
            sendSuccess(exchange, pub);
        } catch (DatabaseException e) {
            sendError(exchange, 500, "Database error: " + e.getMessage());
        }
    }
}
