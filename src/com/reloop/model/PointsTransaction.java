package com.reloop.model;

import java.sql.Timestamp;

/**
 * Immutable audit record of a points transaction (EARNED or REDEEMED).
 */
public class PointsTransaction {
    private int id;
    private int walletId;
    private Integer submissionId;
    private Integer redemptionId;
    private int points;
    private TransactionType type;
    private String description;
    private Timestamp createdAt;

    public PointsTransaction() {
    }

    public PointsTransaction(int id, int walletId, Integer submissionId, int points, TransactionType type, Timestamp createdAt) {
        this.id = id;
        this.walletId = walletId;
        this.submissionId = submissionId;
        this.points = points;
        this.type = type;
        this.createdAt = createdAt;
    }

    public PointsTransaction(int id, int walletId, Integer submissionId, Integer redemptionId, int points, TransactionType type, String description, Timestamp createdAt) {
        this.id = id;
        this.walletId = walletId;
        this.submissionId = submissionId;
        this.redemptionId = redemptionId;
        this.points = points;
        this.type = type;
        this.description = description;
        this.createdAt = createdAt;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getWalletId() {
        return walletId;
    }

    public void setWalletId(int walletId) {
        this.walletId = walletId;
    }

    public Integer getSubmissionId() {
        return submissionId;
    }

    public void setSubmissionId(Integer submissionId) {
        this.submissionId = submissionId;
    }

    public Integer getRedemptionId() {
        return redemptionId;
    }

    public void setRedemptionId(Integer redemptionId) {
        this.redemptionId = redemptionId;
    }

    public int getPoints() {
        return points;
    }

    public void setPoints(int points) {
        this.points = points;
    }

    public TransactionType getType() {
        return type;
    }

    public void setType(TransactionType type) {
        this.type = type;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }
}
