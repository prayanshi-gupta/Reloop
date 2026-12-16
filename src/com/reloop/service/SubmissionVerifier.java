package com.reloop.service;

import com.reloop.dao.*;
import com.reloop.exception.DatabaseException;
import com.reloop.exception.ValidationException;
import com.reloop.model.*;
import com.reloop.util.Result;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;

/**
 * Handles operator verification of recycling submissions.
 * Executes point calculations and ACID wallet updates using JDBC transactions.
 */
public class SubmissionVerifier {

    private final SubmissionDAO submissionDAO = new SubmissionDAO();
    private final SubmissionItemDAO itemDAO = new SubmissionItemDAO();
    private final MaterialDAO materialDAO = new MaterialDAO();
    private final WalletDAO walletDAO = new WalletDAO();
    private final TransactionDAO transactionDAO = new TransactionDAO();
    private final OperatorActivityLogDAO activityDAO = new OperatorActivityLogDAO();
    private final PointsCalculator calculator = new PointsCalculator();
    private final WeightValidator validator = new WeightValidator();

    public int verifySubmission(int submissionId, int operatorId, List<SubmissionItem> verifiedItems)
            throws ValidationException, DatabaseException {
        return verifySubmission(submissionId, operatorId, null, verifiedItems);
    }

    public int verifySubmission(int submissionId, int operatorId, Integer operatorStationId, List<SubmissionItem> verifiedItems)
            throws ValidationException, DatabaseException {

        Submission submission = submissionDAO.findById(submissionId);
        if (submission == null) {
            throw new ValidationException("Submission not found: " + submissionId);
        }
        if (operatorStationId != null && submission.getStationId() != operatorStationId) {
            throw new ValidationException("Unauthorized: Submission #SUB-" + submissionId + " belongs to a different station");
        }
        if (submission.getStatus() != SubmissionStatus.PENDING) {
            throw new ValidationException("Submission has already been processed (Current status: " + submission.getStatus() + ")");
        }
        if (verifiedItems == null || verifiedItems.isEmpty()) {
            throw new ValidationException("At least one verified material item is required");
        }

        int totalPoints = 0;
        for (SubmissionItem item : verifiedItems) {
            Material mat = materialDAO.findById(item.getMaterialId());
            if (mat == null) {
                throw new ValidationException("Material ID " + item.getMaterialId() + " not found");
            }
            validator.validate(mat, item.getQuantity());
            int pts = calculator.calculatePoints(mat, item.getQuantity());
            item.setPointsEarned(pts);
            item.setSubmissionId(submissionId);
            totalPoints += pts;
        }

        try (Connection con = DBConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                itemDAO.deleteBySubmissionId(submissionId, con);
                for (SubmissionItem item : verifiedItems) {
                    itemDAO.create(item, con);
                }

                submissionDAO.updateStatus(submissionId, SubmissionStatus.VERIFIED, operatorId, null, con);
                walletDAO.creditPoints(submission.getCustomerId(), totalPoints, con);

                Wallet wallet = walletDAO.findByCustomerId(submission.getCustomerId(), con);
                if (wallet != null) {
                    PointsTransaction tx = new PointsTransaction(
                        0,
                        wallet.getId(),
                        submissionId,
                        null,
                        totalPoints,
                        TransactionType.EARNED,
                        "Verified drop-off #SUB-" + submissionId + " at " + submission.getStationName(),
                        null
                    );
                    transactionDAO.create(tx, con);
                }

                // Audit trail: record who processed this submission and when.
                activityDAO.create(operatorId, null, submissionId, "VERIFY",
                    "Verified submission #SUB-" + submissionId + ", awarded " + totalPoints + " points", con);

                con.commit();
                return totalPoints;
            } catch (SQLException e) {
                con.rollback();
                throw new DatabaseException("Transaction failed while verifying submission: " + e.getMessage(), e);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Database connection error: " + e.getMessage(), e);
        }
    }

    public void rejectSubmission(int submissionId, int operatorId, String reason)
            throws ValidationException, DatabaseException {
        rejectSubmission(submissionId, operatorId, null, reason);
    }

    public void rejectSubmission(int submissionId, int operatorId, Integer operatorStationId, String reason)
            throws ValidationException, DatabaseException {

        if (reason == null || reason.trim().isEmpty()) {
            throw new ValidationException("A rejection reason must be provided");
        }

        Submission submission = submissionDAO.findById(submissionId);
        if (submission == null) {
            throw new ValidationException("Submission not found: " + submissionId);
        }
        if (operatorStationId != null && submission.getStationId() != operatorStationId) {
            throw new ValidationException("Unauthorized: Submission #SUB-" + submissionId + " belongs to a different station");
        }
        if (submission.getStatus() != SubmissionStatus.PENDING) {
            throw new ValidationException("Submission cannot be rejected because it is already " + submission.getStatus());
        }

        try (Connection con = DBConnection.getConnection()) {
            submissionDAO.updateStatus(submissionId, SubmissionStatus.REJECTED, operatorId, reason.trim(), con);

            // Audit trail: record the rejection.
            activityDAO.create(operatorId, null, submissionId, "REJECT",
                "Rejected submission #SUB-" + submissionId + ". Reason: " + reason.trim(), con);
        } catch (SQLException e) {
            throw new DatabaseException("Failed to reject submission: " + e.getMessage(), e);
        }
    }
}
