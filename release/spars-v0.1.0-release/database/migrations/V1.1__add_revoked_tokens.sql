-- ============================================================================
-- SPARS Migration V1.1: Add Persistent JWT Revocation Table
-- ============================================================================
-- This migration script safely adds the revoked_tokens table to existing
-- SPARS MySQL 8 databases without modifying or dropping any existing tables/data.
--
-- Execution on production host:
--   docker compose exec -T mysql mysql -u spars_app -p$DB_PASSWORD spars_db < database/migrations/V1.1__add_revoked_tokens.sql
-- ============================================================================

CREATE TABLE IF NOT EXISTS revoked_tokens (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at DATETIME NOT NULL,
    revoked_at DATETIME NOT NULL,
    reason VARCHAR(100),
    INDEX idx_revoked_token_hash (token_hash),
    INDEX idx_revoked_token_expires_at (expires_at)
);
