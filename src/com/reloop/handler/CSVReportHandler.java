package com.reloop.handler;

import com.reloop.model.Role;
import com.reloop.model.UserSession;
import com.reloop.service.CSVReportService;
import com.reloop.service.SessionManager;
import com.reloop.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Handles /api/reports endpoints: trigger background CSV report generation
 * (submissions, leaderboard, redemptions, monthly statistics). Admin only.
 */
public class CSVReportHandler extends BaseHttpHandler {

    private final CSVReportService reportService = new CSVReportService();

    public CSVReportHandler(SessionManager sessionManager) {
        super(sessionManager);
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (handleCorsPreflight(exchange)) {
            return;
        }

        UserSession session = authenticate(exchange);
        if (session == null || session.getRole() != Role.ADMIN) {
            sendError(exchange, 403, "Administrator privilege required");
            return;
        }

        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        try {
            if ("POST".equalsIgnoreCase(method) && path.equals("/api/reports/generate")) {
                String body = readRequestBody(exchange);
                Map<String, Object> req = com.reloop.util.JsonUtil.parseJsonObject(body);
                String typeParam = req.get("type") != null ? req.get("type").toString() : "";
                CSVReportService.ReportType type;
                try {
                    type = CSVReportService.ReportType.valueOf(typeParam.toUpperCase());
                } catch (IllegalArgumentException e) {
                    sendError(exchange, 400,
                            "Invalid report type. Use: submissions, leaderboard, redemptions, monthly_statistics");
                    return;
                }

                // Generate in the background; respond immediately.
                reportService.generateAsync(type, result -> {
                    if (result.isSuccess()) {
                        System.out.println("[REPORT] " + result.getMessage());
                    } else {
                        System.err.println("[REPORT ERROR] " + result.getMessage());
                    }
                });

                sendSuccess(exchange, Map.of(
                        "status", "started",
                        "type", type.name(),
                        "message", "Report generation started in the background."));
                return;
            }

            if ("GET".equalsIgnoreCase(method) && path.equals("/api/reports/types")) {
                List<String> types = new ArrayList<>();
                for (CSVReportService.ReportType t : CSVReportService.ReportType.values()) {
                    types.add(t.name().toLowerCase());
                }
                sendSuccess(exchange, Map.of("availableTypes", types));
                return;
            }

            sendError(exchange, 404, "Endpoint not found: " + path);
        } catch (IOException e) {
            sendError(exchange, 500, "I/O error: " + e.getMessage());
        } catch (Exception e) {
            sendError(exchange, 500, "Internal error: " + e.getMessage());
        }
    }
}
