package com.reloop.model;

import java.sql.Timestamp;

/**
 * Represents a station staff member (kiosk personnel) who works at a
 * recycling station. Distinct from a platform {@link Operator} user account.
 */
public class Staff {

    private int id;
    private String name;
    private String roleTitle;
    private int stationId;
    private String stationName;
    private String phone;
    private String shiftInfo;
    private boolean active;
    private Timestamp createdAt;

    public Staff() {
    }

    public Staff(int id, String name, String roleTitle, int stationId,
                 String phone, String shiftInfo, boolean active, Timestamp createdAt) {
        this.id = id;
        this.name = name;
        this.roleTitle = roleTitle;
        this.stationId = stationId;
        this.phone = phone;
        this.shiftInfo = shiftInfo;
        this.active = active;
        this.createdAt = createdAt;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRoleTitle() {
        return roleTitle;
    }

    public void setRoleTitle(String roleTitle) {
        this.roleTitle = roleTitle;
    }

    public int getStationId() {
        return stationId;
    }

    public void setStationId(int stationId) {
        this.stationId = stationId;
    }

    public String getStationName() {
        return stationName;
    }

    public void setStationName(String stationName) {
        this.stationName = stationName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getShiftInfo() {
        return shiftInfo;
    }

    public void setShiftInfo(String shiftInfo) {
        this.shiftInfo = shiftInfo;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return "Staff{id=" + id + ", name='" + name + "', roleTitle='" + roleTitle
            + "', stationId=" + stationId + ", active=" + active + "}";
    }
}
