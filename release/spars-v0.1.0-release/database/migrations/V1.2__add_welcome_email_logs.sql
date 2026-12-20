-- ============================================================================
-- SPARS Migration V1.2: Add Welcome Email Logs Table
-- ============================================================================
-- This migration script safely adds the welcome_email_logs table to existing
-- SPARS MySQL 8 databases for automatic post-registration email tracking
-- without modifying or dropping any existing tables or data.
--
-- Execution on production host:
--   docker compose exec -T mysql mysql -u spars_app -p$DB_PASSWORD spars_db < database/migrations/V1.2__add_welcome_email_logs.sql
-- ============================================================================

CREATE TABLE IF NOT EXISTS welcome_email_logs (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL UNIQUE,
    recipient_email VARCHAR(190) NOT NULL,
    recipient_name VARCHAR(100) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    last_error VARCHAR(500),
    created_at DATETIME NOT NULL,
    sent_at DATETIME,
    last_attempt_at DATETIME,
    INDEX idx_welcome_email_student (student_id),
    INDEX idx_welcome_email_status (status),
    FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);
