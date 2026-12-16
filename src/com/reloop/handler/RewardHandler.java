package com.reloop.handler;

import com.reloop.exception.DatabaseException;
import com.reloop.exception.ValidationException;
import com.reloop.model.Reward;
import com.reloop.model.RewardRedemption;
import com.reloop.model.Role;
import com.reloop.model.UserSession;
import com.reloop.service.RewardService;
import com.reloop.service.SessionManager;
import com.reloop.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Handles /api/rewards endpoints: list rewards, view customer redemptions, redeem reward points.
 */
public class RewardHandler extends BaseHttpHandler {

    private final RewardService rewardService = new RewardService();

    public RewardHandler(SessionManager sessionManager) {
        super(sessionManager);
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (handleCorsPreflight(exchange)) return;

        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        try {
            if ("GET".equalsIgnoreCase(method) && (path.equals("/api/rewards") || path.equals("/api/rewards/"))) {
                List<Reward> rewards = rewardService.getActiveRewards();
                sendSuccess(exchange, rewards);
                return;
            }

            UserSession session = authenticate(exchange);
            if (session == null) {
                sendError(exchange, 401, "Authentication required for rewards");
                return;
            }

            if ("GET".equalsIgnoreCase(method) && path.endsWith("/redemptions")) {
                List<RewardRedemption> list = (session.getRole() == Role.ADMIN)
                    ? rewardService.getRecentRedemptions(50)
                    : rewardService.getCustomerRedemptions(session.getUserId());
                sendSuccess(exchange, list);
            } else if ("POST".equalsIgnoreCase(method) && path.endsWith("/redeem")) {
                if (session.getRole() != Role.CUSTOMER) {
                    sendError(exchange, 403, "Only customers can redeem reward points");
                    return;
                }
                String body = readRequestBody(exchange);
                Map<String, Object> req = JsonUtil.parseJsonObject(body);
                int rewardId = req.get("rewardId") instanceof Number ? ((Number) req.get("rewardId")).intValue() : 0;
                RewardRedemption redemption = rewardService.redeemReward(session.getUserId(), rewardId);
                sendSuccess(exchange, redemption);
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
