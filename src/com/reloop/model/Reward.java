package com.reloop.model;

import java.sql.Timestamp;

/**
 * Represents a partner business reward or discount coupon redeemable with points.
 */
public class Reward {
    private int id;
    private String name;
    private String partnerBusiness;
    private String description;
    private String category;
    private int pointsRequired;
    private String discountValue;
    private int stock;
    private boolean active;
    private Timestamp createdAt;

    public Reward() {
    }

    public Reward(int id, String name, String partnerBusiness, String description, String category,
                  int pointsRequired, String discountValue, int stock, boolean active, Timestamp createdAt) {
        this.id = id;
        this.name = name;
        this.partnerBusiness = partnerBusiness;
        this.description = description;
        this.category = category;
        this.pointsRequired = pointsRequired;
        this.discountValue = discountValue;
        this.stock = stock;
        this.active = active;
        this.createdAt = createdAt;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPartnerBusiness() { return partnerBusiness; }
    public void setPartnerBusiness(String partnerBusiness) { this.partnerBusiness = partnerBusiness; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public int getPointsRequired() { return pointsRequired; }
    public void setPointsRequired(int pointsRequired) { this.pointsRequired = pointsRequired; }

    public String getDiscountValue() { return discountValue; }
    public void setDiscountValue(String discountValue) { this.discountValue = discountValue; }

    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }
}
