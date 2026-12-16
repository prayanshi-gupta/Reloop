package com.reloop.handler;

import com.reloop.exception.DatabaseException;
import com.reloop.exception.ValidationException;
import com.reloop.model.Role;
import com.reloop.model.Staff;
import com.reloop.model.UserSession;
import com.reloop.service.SessionManager;
import com.reloop.service.StaffService;
import com.reloop.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.util.Map;

/**
 * Handles /api/staff endpoints: list staff, view staff by station,
 * create, update and delete staff members (admin only).
 */
public class StaffHandler extends BaseHttpHandler {

    private final StaffService staffService = new StaffService();

    public StaffHandler(SessionManager sessionManager) {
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
            if ("GET".equalsIgnoreCase(method) && path.equals("/api/staff")) {
                String query = exchange.getRequestURI().getQuery();
                int stationId = com.reloop.util.StringParseUtil.getIntQueryParam(query, "stationId", 0);
                if (stationId > 0) {
                    sendSuccess(exchange, staffService.getStaffByStation(stationId));
                } else {
                    sendSuccess(exchange, staffService.getAllStaff());
                }
                return;
            }

            if ("GET".equalsIgnoreCase(method) && path.startsWith("/api/staff/")) {
                int id = parseId(path, "/api/staff/");
                sendSuccess(exchange, staffService.getStaffById(id));
                return;
            }

            if ("POST".equalsIgnoreCase(method) && path.equals("/api/staff/create")) {
                Map<String, Object> req = JsonUtil.parseJsonObject(readRequestBody(exchange));
                com.reloop.model.Staff staff = new com.reloop.model.Staff();
                staff.setName((String) req.get("name"));
                staff.setRoleTitle((String) req.get("roleTitle"));
                staff.setStationId(req.get("stationId") instanceof Number
                    ? ((Number) req.get("stationId")).intValue() : 0);
                staff.setPhone((String) req.get("phone"));
                staff.setShiftInfo((String) req.get("shiftInfo"));
                Staff created = staffService.createStaff(staff);
                sendSuccess(exchange, created);
                return;
            }

            if ("POST".equalsIgnoreCase(method) && path.startsWith("/api/staff/update/")) {
                int id = parseId(path, "/api/staff/update/");
                Map<String, Object> req = JsonUtil.parseJsonObject(readRequestBody(exchange));
                String name = (String) req.get("name");
                String roleTitle = (String) req.get("roleTitle");
                int stationId = req.get("stationId") instanceof Number
                    ? ((Number) req.get("stationId")).intValue() : 0;
                String phone = (String) req.get("phone");
                String shiftInfo = (String) req.get("shiftInfo");
                boolean active = req.get("active") instanceof Boolean
                    && (Boolean) req.get("active");
                staffService.updateStaff(id, name, roleTitle, stationId, phone, shiftInfo, active);
                sendSuccess(exchange, Map.of("id", id, "updated", true));
                return;
            }

            if ("POST".equalsIgnoreCase(method) && path.startsWith("/api/staff/delete/")) {
                int id = parseId(path, "/api/staff/delete/");
                staffService.deleteStaff(id);
                sendSuccess(exchange, Map.of("id", id, "deleted", true));
                return;
            }

            sendError(exchange, 404, "Endpoint not found: " + path);
        } catch (ValidationException e) {
            sendError(exchange, 400, e.getMessage());
        } catch (DatabaseException e) {
            sendError(exchange, 500, "Database error: " + e.getMessage());
        } catch (Exception e) {
            sendError(exchange, 500, "Internal error: " + e.getMessage());
        }
    }

    private int parseId(String path, String prefix) {
        int lastSlash = path.lastIndexOf('/');
        if (lastSlash < 0 || lastSlash >= path.length() - 1) {
            return 0;
        }
        String idPart = path.substring(lastSlash + 1);
        try {
            return Integer.parseInt(idPart.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
