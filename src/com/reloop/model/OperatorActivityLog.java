package com.reloop.model;

import java.sql.Timestamp;

/**
 * Audit record of an operator action on a submission (verify / reject).
 * Used to track who processed which submission and when, supporting the
 * "no double-processing" requirement for Evaluation 2.
 */
public class OperatorActivityLog {

    private int id;
    private int operatorId;
    private String operatorName;
    private int submissionId;
    private String action; // e.g. "VERIFY", "REJECT"
    private String details;
    private Timestamp createdAt;

    public OperatorActivityLog() {
    }

    public OperatorActivityLog(int id, int operatorId, String operatorName,
                               int submissionId, String action, String details,
                               Timestamp createdAt) {
        this.id = id;
        this.operatorId = operatorId;
        this.operatorName = operatorName;
        this.submissionId = submissionId;
        this.action = action;
        this.details = details;
        this.createdAt = createdAt;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(int operatorId) {
        this.operatorId = operatorId;
    }

    public String getOperatorName() {
        return operatorName;
    }

    public void setOperatorName(String operatorName) {
        this.operatorName = operatorName;
    }

    public int getSubmissionId() {
        return submissionId;
    }

    public void setSubmissionId(int submissionId) {
        this.submissionId = submissionId;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return "OperatorActivityLog{id=" + id + ", operatorId=" + operatorId
            + ", submissionId=" + submissionId + ", action='" + action + "'}";
    }
}
