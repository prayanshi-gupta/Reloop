package com.reloop.service;

import com.reloop.dao.*;
import com.reloop.exception.DatabaseException;
import com.reloop.exception.ValidationException;
import com.reloop.model.*;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;

/**
 * Manages partner rewards catalog and atomic reward redemption transactions.
 */
public class RewardService {

    private final RewardDAO rewardDAO = new RewardDAO();
    private final RedemptionDAO redemptionDAO = new RedemptionDAO();
    private final WalletDAO walletDAO = new WalletDAO();
    private final TransactionDAO transactionDAO = new TransactionDAO();
    private static final SecureRandom RANDOM = new SecureRandom();

    public List<Reward> getActiveRewards() throws DatabaseException {
        return rewardDAO.findAllActive();
    }

    public List<Reward> getAllRewards() throws DatabaseException {
        return rewardDAO.findAll();
    }

    public List<RewardRedemption> getCustomerRedemptions(int customerId) throws DatabaseException {
        return redemptionDAO.findByCustomerId(customerId);
    }

    public List<RewardRedemption> getRecentRedemptions(int limit) throws DatabaseException {
        return redemptionDAO.findRecentAll(limit);
    }

    public RewardRedemption redeemReward(int customerId, int rewardId) throws ValidationException, DatabaseException {
        Reward reward = rewardDAO.findById(rewardId);
        if (reward == null) {
            throw new ValidationException("Selected reward not found");
        }
        if (!reward.isActive()) {
            throw new ValidationException("This reward is no longer active");
        }
        if (reward.getStock() <= 0) {
            throw new ValidationException("This reward is currently out of stock");
        }

        try (Connection con = DBConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                Wallet wallet = walletDAO.findByCustomerId(customerId, con);
                if (wallet == null || wallet.getBalance() < reward.getPointsRequired()) {
                    int current = wallet != null ? wallet.getBalance() : 0;
                    throw new ValidationException("Insufficient wallet balance (" + current + " pts). Needed: " + reward.getPointsRequired() + " pts.");
                }

                boolean debited = walletDAO.debitPoints(customerId, reward.getPointsRequired(), con);
                if (!debited) {
                    throw new ValidationException("Insufficient wallet balance for redemption");
                }

                boolean stockUpdated = rewardDAO.decrementStock(rewardId, con);
                if (!stockUpdated) {
                    throw new ValidationException("Reward is out of stock");
                }

                String voucherCode = generateVoucherCode();
                Timestamp now = new Timestamp(System.currentTimeMillis());
                RewardRedemption redemption = new RewardRedemption(
                    0,
                    customerId,
                    rewardId,
                    reward.getPointsRequired(),
                    voucherCode,
                    "COMPLETED",
                    now
                );
                redemption.setRewardName(reward.getName());
                redemption.setPartnerBusiness(reward.getPartnerBusiness());
                redemption.setDiscountValue(reward.getDiscountValue());

                int redId = redemptionDAO.create(redemption, now, con);
                redemption.setId(redId);

                PointsTransaction tx = new PointsTransaction(
                    0,
                    wallet.getId(),
                    null,
                    redId,
                    reward.getPointsRequired(),
                    TransactionType.REDEEMED,
                    "Redeemed: " + reward.getName() + " (" + reward.getPartnerBusiness() + ")",
                    now
                );
                transactionDAO.create(tx, con);

                con.commit();
                return redemption;
            } catch (ValidationException ve) {
                con.rollback();
                throw ve;
            } catch (SQLException e) {
                con.rollback();
                throw new DatabaseException("Transaction failed during reward redemption: " + e.getMessage(), e);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Database connection error: " + e.getMessage(), e);
        }
    }

    private String generateVoucherCode() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        StringBuilder sb = new StringBuilder("RLP-");
        for (int i = 0; i < 4; i++) sb.append(chars.charAt(RANDOM.nextInt(chars.length())));
        sb.append("-");
        for (int i = 0; i < 4; i++) sb.append(chars.charAt(RANDOM.nextInt(chars.length())));
        return sb.toString();
    }
}
