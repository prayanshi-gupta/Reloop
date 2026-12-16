package com.reloop.service;

import com.reloop.dao.*;
import com.reloop.exception.DatabaseException;
import com.reloop.model.*;
import com.reloop.util.Result;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Generates CSV reports for administrators.
 *
 * <p>Report generation runs in the background using an {@link ExecutorService}
 * so the HTTP handler returns immediately while the file is written on a
 * pooled thread. CSV fields are escaped character-by-character (no regular
 * expressions are used anywhere).
 */
public class CSVReportService {

    private static final Path REPORTS_DIR = Paths.get("reports");
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2);

    public enum ReportType {
        SUBMISSIONS, LEADERBOARD, REDEMPTIONS, MONTHLY_STATISTICS
    }

    @FunctionalInterface
    public interface ReportCallback {
        void onCompleted(Result<String> result);
    }

    /**
     * Submits report generation to a background thread pool and invokes the
     * callback when finished. Returns immediately.
     */
    public void generateAsync(ReportType type, ReportCallback callback) {
        EXECUTOR.submit(() -> {
            try {
                String path = generate(type);
                if (callback != null) {
                    callback.onCompleted(Result.success("Report generated: " + path, path));
                }
            } catch (Exception e) {
                if (callback != null) {
                    callback.onCompleted(Result.error(
                            "Report generation failed: " + e.getMessage()));
                }
            }
        });
    }

    /**
     * Generates the requested report synchronously and returns the absolute
     * file path of the written CSV file.
     */
    public String generate(ReportType type) throws IOException, DatabaseException {
        Files.createDirectories(REPORTS_DIR);
        String timestamp = LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String fileName = "reloop_" + type.name().toLowerCase() + "_" + timestamp + ".csv";
        Path file = REPORTS_DIR.resolve(fileName);
        try (BufferedWriter writer = Files.newBufferedWriter(file)) {
            switch (type) {
                case SUBMISSIONS:
                    writeSubmissionsReport(writer);
                    break;
                case LEADERBOARD:
                    writeLeaderboardReport(writer);
                    break;
                case REDEMPTIONS:
                    writeRedemptionsReport(writer);
                    break;
                case MONTHLY_STATISTICS:
                    writeMonthlyStatisticsReport(writer);
                    break;
                default:
                    throw new IllegalArgumentException("Unknown report type: " + type);
            }
        }
        return file.toAbsolutePath().toString();
    }
    // ------------------------------------------------------------------------
    // Report writers
    // ------------------------------------------------------------------------

    private void writeSubmissionsReport(BufferedWriter w) throws IOException, DatabaseException {
        w.write("Submission ID,Customer,Station,Operator,Status,Quantity,Points,Created At");
        w.newLine();
        List<Submission> submissions = new SubmissionDAO().findRecentAll(500);
        for (Submission s : submissions) {
            List<SubmissionItem> items = s.getItems();
            if (items == null || items.isEmpty()) {
                items = new SubmissionItemDAO().findBySubmissionId(s.getId());
            }
            double qty = 0;
            int points = 0;
            for (SubmissionItem it : items) {
                qty += it.getQuantity();
                points += it.getPointsEarned();
            }
            w.write(String.valueOf(s.getId()));
            w.write(",");
            w.write(escapeCsvField(s.getCustomerName() != null ? s.getCustomerName() : ""));
            w.write(",");
            w.write(escapeCsvField(s.getStationName() != null ? s.getStationName() : ""));
            w.write(",");
            w.write(escapeCsvField(s.getOperatorName() != null ? s.getOperatorName() : ""));
            w.write(",");
            w.write(escapeCsvField(s.getStatus() != null ? s.getStatus().name() : ""));
            w.write(",");
            w.write(String.format("%.2f", qty));
            w.write(",");
            w.write(String.valueOf(points));
            w.write(",");
            w.write(escapeCsvField(s.getCreatedAt() != null ? s.getCreatedAt().toString() : ""));
            w.newLine();
        }
    }

    private void writeLeaderboardReport(BufferedWriter w) throws IOException, DatabaseException {
        w.write("Rank,Customer Name,Email,Points,Total Submissions");
        w.newLine();
        List<Map<String, Object>> leaderboard = new AdminService().getTopCustomersByPoints(50);
        for (Map<String, Object> row : leaderboard) {
            w.write(String.valueOf(row.get("rank")));
            w.write(",");
            w.write(escapeCsvField(String.valueOf(row.get("name"))));
            w.write(",");
            w.write(escapeCsvField(String.valueOf(row.get("email"))));
            w.write(",");
            w.write(String.valueOf(row.get("points")));
            w.write(",");
            w.write(String.valueOf(row.get("totalSubmissions")));
            w.newLine();
        }
    }

    private void writeRedemptionsReport(BufferedWriter w) throws IOException, DatabaseException {
        w.write("Redemption ID,Customer,Reward,Points Spent,Voucher Code,Status,Redeemed At");
        w.newLine();
        List<RewardRedemption> redemptions = new RedemptionDAO().findRecentAll(200);
        for (RewardRedemption r : redemptions) {
            w.write(String.valueOf(r.getId()));
            w.write(",");
            w.write(escapeCsvField(r.getCustomerName() != null ? r.getCustomerName() : ""));
            w.write(",");
            w.write(escapeCsvField(r.getRewardName() != null ? r.getRewardName() : ""));
            w.write(",");
            w.write(String.valueOf(r.getPointsSpent()));
            w.write(",");
            w.write(escapeCsvField(r.getVoucherCode() != null ? r.getVoucherCode() : ""));
            w.write(",");
            w.write(escapeCsvField(r.getStatus() != null ? r.getStatus() : ""));
            w.write(",");
            w.write(escapeCsvField(r.getRedeemedAt() != null ? r.getRedeemedAt().toString() : ""));
            w.newLine();
        }
    }

    private void writeMonthlyStatisticsReport(BufferedWriter w) throws IOException, DatabaseException {
        w.write("Month,Total Verified Quantity");
        w.newLine();
        Map<String, Double> monthly = new AdminService().getMonthlyRecyclingStatistics();
        for (Map.Entry<String, Double> entry : monthly.entrySet()) {
            w.write(escapeCsvField(entry.getKey()));
            w.write(",");
            w.write(String.format("%.2f", entry.getValue()));
            w.newLine();
        }
    }

    // ------------------------------------------------------------------------
    // CSV escaping (character-by-character, zero regex)
    // ------------------------------------------------------------------------

    private static String escapeCsvField(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuotes = false;
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch == ',' || ch == '"' || ch == '\n' || ch == '\r') {
                needsQuotes = true;
                break;
            }
        }
        if (!needsQuotes) {
            return value;
        }
        StringBuilder sb = new StringBuilder();
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch == '"') {
                sb.append("\"\"");
            } else {
                sb.append(ch);
            }
        }
        sb.append('"');
        return sb.toString();
    }
}

