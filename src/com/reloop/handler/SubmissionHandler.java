package com.reloop.handler;

import com.reloop.dao.StationDAO;
import com.reloop.dao.OperatorActivityLogDAO;
import com.reloop.exception.DatabaseException;
import com.reloop.exception.ValidationException;
import com.reloop.model.*;
import com.reloop.model.OperatorActivityLog;
import com.reloop.service.RecyclingService;
import com.reloop.service.SessionManager;
import com.reloop.service.SubmissionVerifier;
import com.reloop.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles /api/submissions endpoints: create, customer history, pending queue, station history, verify, reject.
 */
public class SubmissionHandler extends BaseHttpHandler {

    private final RecyclingService recyclingService = new RecyclingService();
    private final SubmissionVerifier submissionVerifier = new SubmissionVerifier();
    private final StationDAO stationDAO = new StationDAO();

    public SubmissionHandler(SessionManager sessionManager) {
        super(sessionManager);
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (handleCorsPreflight(exchange)) return;

        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        UserSession session = authenticate(exchange);
        if (session == null) {
            sendError(exchange, 401, "Authentication required to access submissions");
            return;
        }

        try {
            if ("POST".equalsIgnoreCase(method) && path.endsWith("/create")) {
                handleCreate(exchange, session);
            } else if ("GET".equalsIgnoreCase(method) && path.endsWith("/customer")) {
                handleCustomerHistory(exchange, session);
            } else if ("GET".equalsIgnoreCase(method) && path.endsWith("/pending")) {
                handlePending(exchange, session);
            } else if ("GET".equalsIgnoreCase(method) && path.endsWith("/station-history")) {
                handleStationHistory(exchange, session);
            } else if ("GET".equalsIgnoreCase(method) && path.endsWith("/operator-activity")) {
                handleOperatorActivity(exchange, session);
            } else if ("POST".equalsIgnoreCase(method) && path.endsWith("/verify")) {
                handleVerify(exchange, session);
            } else if ("POST".equalsIgnoreCase(method) && path.endsWith("/reject")) {
                handleReject(exchange, session);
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

    private void handleCreate(HttpExchange exchange, UserSession session) throws IOException, ValidationException, DatabaseException {
        if (session.getRole() != Role.CUSTOMER) {
            sendError(exchange, 403, "Only customers can submit recycling items");
            return;
        }

        String body = readRequestBody(exchange);
        Map<String, Object> req = JsonUtil.parseJsonObject(body);

        int stationId = req.get("stationId") instanceof Number ? ((Number) req.get("stationId")).intValue() : 0;
        List<?> rawItems = (List<?>) req.get("items");

        List<SubmissionItem> items = parseItems(rawItems);
        Submission created = recyclingService.createSubmission(session.getUserId(), stationId, items);
        sendSuccess(exchange, created);
    }

    private void handleCustomerHistory(HttpExchange exchange, UserSession session) throws IOException, DatabaseException {
        List<Submission> list = recyclingService.getCustomerSubmissions(session.getUserId());
        sendSuccess(exchange, list);
    }

    private void handlePending(HttpExchange exchange, UserSession session) throws IOException, DatabaseException {
        if (session.getRole() != Role.OPERATOR && session.getRole() != Role.ADMIN) {
            sendError(exchange, 403, "Only operators and admins can view the pending queue");
            return;
        }

        int stationId = resolveStationId(exchange, session);
        if (stationId <= 0) {
            sendError(exchange, 400, "Operator is not assigned to a valid station");
            return;
        }

        List<Submission> pending = recyclingService.getPendingSubmissionsForStation(stationId);
        sendSuccess(exchange, pending);
    }

    private void handleStationHistory(HttpExchange exchange, UserSession session) throws IOException, DatabaseException {
        if (session.getRole() != Role.OPERATOR && session.getRole() != Role.ADMIN) {
            sendError(exchange, 403, "Only operators and admins can view station verification history");
            return;
        }

        int stationId = resolveStationId(exchange, session);
        if (stationId <= 0) {
            sendError(exchange, 400, "Operator is not assigned to a valid station");
            return;
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("station", stationDAO.findById(stationId));
        resp.put("stats", recyclingService.getStationStats(stationId));
        resp.put("history", recyclingService.getStationVerificationHistory(stationId, 50));
        sendSuccess(exchange, resp);
    }

    private void handleOperatorActivity(HttpExchange exchange, UserSession session) throws IOException, DatabaseException {
        if (session.getRole() != Role.OPERATOR && session.getRole() != Role.ADMIN) {
            sendError(exchange, 403, "Only operators and admins can view activity logs");
            return;
        }

        List<OperatorActivityLog> logs = new OperatorActivityLogDAO().findRecent(100);
        // Filter by operator if not admin
        if (session.getRole() == Role.OPERATOR) {
            List<OperatorActivityLog> filtered = new ArrayList<>();
            for (OperatorActivityLog log : logs) {
                if (log.getOperatorId() == session.getUserId()) {
                    filtered.add(log);
                }
            }
            logs = filtered;
        }
        sendSuccess(exchange, logs);
    }

    private void handleVerify(HttpExchange exchange, UserSession session) throws IOException, ValidationException, DatabaseException {
        if (session.getRole() != Role.OPERATOR && session.getRole() != Role.ADMIN) {
            sendError(exchange, 403, "Only operators can verify submissions");
            return;
        }

        String body = readRequestBody(exchange);
        Map<String, Object> req = JsonUtil.parseJsonObject(body);

        int submissionId = req.get("submissionId") instanceof Number ? ((Number) req.get("submissionId")).intValue() : 0;
        List<SubmissionItem> items = parseItems((List<?>) req.get("items"));

        Integer stationGuard = session.getRole() == Role.OPERATOR ? session.getStationId() : null;
        int awardedPoints = submissionVerifier.verifySubmission(submissionId, session.getUserId(), stationGuard, items);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("submissionId", submissionId);
        resp.put("status", "VERIFIED");
        resp.put("pointsAwarded", awardedPoints);
        sendSuccess(exchange, resp);
    }

    private void handleReject(HttpExchange exchange, UserSession session) throws IOException, ValidationException, DatabaseException {
        if (session.getRole() != Role.OPERATOR && session.getRole() != Role.ADMIN) {
            sendError(exchange, 403, "Only operators can reject submissions");
            return;
        }

        String body = readRequestBody(exchange);
        Map<String, Object> req = JsonUtil.parseJsonObject(body);

        int submissionId = req.get("submissionId") instanceof Number ? ((Number) req.get("submissionId")).intValue() : 0;
        String reason = (String) req.get("reason");

        Integer stationGuard = session.getRole() == Role.OPERATOR ? session.getStationId() : null;
        submissionVerifier.rejectSubmission(submissionId, session.getUserId(), stationGuard, reason);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("submissionId", submissionId);
        resp.put("status", "REJECTED");
        resp.put("reason", reason);
        sendSuccess(exchange, resp);
    }

    private int resolveStationId(HttpExchange exchange, UserSession session) {
        int stationId = session.getStationId() != null ? session.getStationId() : 0;
        // Only ADMIN may override stationId via query param; operators are strictly bound to their assigned station
        if (session.getRole() == Role.ADMIN) {
            String query = exchange.getRequestURI().getQuery();
            stationId = com.reloop.util.StringParseUtil.getIntQueryParam(query, "stationId", stationId);
        }
        return stationId;
    }

    private List<SubmissionItem> parseItems(List<?> rawItems) {
        List<SubmissionItem> items = new ArrayList<>();
        if (rawItems != null) {
            for (Object obj : rawItems) {
                if (obj instanceof Map) {
                    Map<?, ?> itemMap = (Map<?, ?>) obj;
                    int matId = itemMap.get("materialId") instanceof Number ? ((Number) itemMap.get("materialId")).intValue() : 0;
                    double qty = itemMap.get("quantity") instanceof Number ? ((Number) itemMap.get("quantity")).doubleValue() : 0.0;
                    SubmissionItem it = new SubmissionItem();
                    it.setMaterialId(matId);
                    it.setQuantity(qty);
                    items.add(it);
                }
            }
        }
        return items;
    }
}
