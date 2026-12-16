package com.reloop.model;

import java.sql.Timestamp;

/**
 * Represents a customer's reward redemption transaction and issued voucher code.
 */
public class RewardRedemption {
    private int id;
    private int customerId;
    private String customerName;
    private int rewardId;
    private String rewardName;
    private String partnerBusiness;
    private String discountValue;
    private int pointsSpent;
    private String voucherCode;
    private String status;
    private Timestamp redeemedAt;

    public RewardRedemption() {
    }

    public RewardRedemption(int id, int customerId, int rewardId, int pointsSpent, String voucherCode, String status, Timestamp redeemedAt) {
        this.id = id;
        this.customerId = customerId;
        this.rewardId = rewardId;
        this.pointsSpent = pointsSpent;
        this.voucherCode = voucherCode;
        this.status = status;
        this.redeemedAt = redeemedAt;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getCustomerId() { return customerId; }
    public void setCustomerId(int customerId) { this.customerId = customerId; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public int getRewardId() { return rewardId; }
    public void setRewardId(int rewardId) { this.rewardId = rewardId; }

    public String getRewardName() { return rewardName; }
    public void setRewardName(String rewardName) { this.rewardName = rewardName; }

    public String getPartnerBusiness() { return partnerBusiness; }
    public void setPartnerBusiness(String partnerBusiness) { this.partnerBusiness = partnerBusiness; }

    public String getDiscountValue() { return discountValue; }
    public void setDiscountValue(String discountValue) { this.discountValue = discountValue; }

    public int getPointsSpent() { return pointsSpent; }
    public void setPointsSpent(int pointsSpent) { this.pointsSpent = pointsSpent; }

    public String getVoucherCode() { return voucherCode; }
    public void setVoucherCode(String voucherCode) { this.voucherCode = voucherCode; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Timestamp getRedeemedAt() { return redeemedAt; }
    public void setRedeemedAt(Timestamp redeemedAt) { this.redeemedAt = redeemedAt; }
}
