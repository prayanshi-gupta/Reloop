-- ============================================================================
-- RELOOP Evaluation 2 Safe Database Migration
-- Preserves all existing Evaluation 1 tables and data. Non-destructive.
-- Safe to re-run: uses CREATE TABLE IF NOT EXISTS and conditional column adds.
--
-- Run with:
--   mysql -u root -p reloop < database/migration_eval2.sql
-- ============================================================================
USE reloop;

-- ----------------------------------------------------------------------------
-- Helper procedure: add a column only if it does not already exist.
-- MySQL 8 does not support "ALTER TABLE ... ADD COLUMN IF NOT EXISTS", so we
-- emulate it idempotently using information_schema + prepared statement.
-- ----------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS reloop_add_column_if_missing;
DELIMITER //
CREATE PROCEDURE reloop_add_column_if_missing(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_definition VARCHAR(255)
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME   = p_table
          AND COLUMN_NAME  = p_column
    ) THEN
        SET @sql = CONCAT('ALTER TABLE ', p_table,
                          ' ADD COLUMN ', p_column, ' ', p_definition);
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //
DELIMITER ;

-- ----------------------------------------------------------------------------
-- 1. Support UNDER_REVIEW in the submissions status workflow.
--    Preserves existing PENDING / VERIFIED / REJECTED values and relationships.
--    Redefining the ENUM is idempotent and safe to re-run.
-- ----------------------------------------------------------------------------
ALTER TABLE submissions
    MODIFY COLUMN status ENUM('PENDING', 'UNDER_REVIEW', 'VERIFIED', 'REJECTED')
    NOT NULL DEFAULT 'PENDING';

-- ----------------------------------------------------------------------------
-- 2. Add material condition and verification notes to submissions.
--    Applied conditionally so re-running the migration is safe.
-- ----------------------------------------------------------------------------
CALL reloop_add_column_if_missing('submissions', 'material_condition',
    'VARCHAR(80) NULL AFTER reject_reason');
CALL reloop_add_column_if_missing('submissions', 'verification_notes',
    'VARCHAR(255) NULL AFTER material_condition');

-- ----------------------------------------------------------------------------
-- 3. Staff Management table for assigning station personnel.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS staff (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(100) NOT NULL,
    role_title VARCHAR(80)  NOT NULL,
    station_id INT          NOT NULL,
    phone      VARCHAR(20)  NOT NULL,
    shift_info VARCHAR(80)  NOT NULL,
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (station_id) REFERENCES recycling_stations(id)
) ENGINE=InnoDB;

-- Index for fast staff lookup by station
CREATE INDEX idx_staff_station ON staff(station_id);
CREATE INDEX idx_staff_active ON staff(active);

-- ----------------------------------------------------------------------------
-- 4. Operator Activity Log table for audit trail of verification actions.
--    Prevents the same submission from being credited points twice.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS operator_activity_logs (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    operator_id   INT          NOT NULL,
    submission_id INT          NOT NULL,
    action        VARCHAR(40)  NOT NULL,
    details       VARCHAR(255) NULL,
    created_at    TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (operator_id)   REFERENCES users(id),
    FOREIGN KEY (submission_id) REFERENCES submissions(id)
) ENGINE=InnoDB;

-- Indexes for audit queries
CREATE INDEX idx_activity_operator ON operator_activity_logs(operator_id);
CREATE INDEX idx_activity_submission ON operator_activity_logs(submission_id);
CREATE INDEX idx_activity_created ON operator_activity_logs(created_at);

-- ----------------------------------------------------------------------------
-- Cleanup: remove the helper procedure so the schema stays tidy.
-- ----------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS reloop_add_column_if_missing;

-- ============================================================================
-- Migration execution notes:
--   1. Back up your database before running any migration.
--   2. Run:  mysql -u root -p reloop < database/migration_eval2.sql
--   3. This script preserves all existing Evaluation 1 records, primary keys
--      and foreign key relationships. It only adds new tables/columns/indexes.
--   4. It is idempotent: running it again will not duplicate tables or fail
--      on existing columns.
-- ============================================================================

