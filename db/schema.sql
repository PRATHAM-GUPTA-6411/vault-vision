-- Vault Vision database schema (MySQL 8.0.16+)
-- The app also creates this automatically on startup; this file documents it
-- and lets you set it up by hand: mysql -u root -p < db/schema.sql

CREATE DATABASE IF NOT EXISTS vault_vision;
USE vault_vision;

CREATE TABLE IF NOT EXISTS accounts (
    acno            BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    -- Personal details, AES-256-GCM encrypted (Base64)
    name_enc        TEXT          NOT NULL,
    address_enc     TEXT          NOT NULL,
    phone_enc       TEXT          NOT NULL,
    email_enc       TEXT          NOT NULL,
    aadhaar_enc     TEXT          NOT NULL,
    -- HMAC-SHA256 blind indexes: enforce one account per phone/email/Aadhaar
    phone_idx       CHAR(64)      NOT NULL,
    email_idx       CHAR(64)      NOT NULL,
    aadhaar_idx     CHAR(64)      NOT NULL,
    -- PIN is hashed (PBKDF2), never stored or decryptable
    pin_hash        VARCHAR(64)   NOT NULL,
    pin_salt        VARCHAR(32)   NOT NULL,
    status          VARCHAR(10)   NOT NULL DEFAULT 'ACTIVE',
    balance         DECIMAL(15,2) NOT NULL,
    failed_attempts INT           NOT NULL DEFAULT 0,
    locked_until    BIGINT        NOT NULL DEFAULT 0,   -- epoch millis; 0 = not locked
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_accounts_phone   UNIQUE (phone_idx),
    CONSTRAINT uq_accounts_email   UNIQUE (email_idx),
    CONSTRAINT uq_accounts_aadhaar UNIQUE (aadhaar_idx),
    CONSTRAINT chk_accounts_balance CHECK (balance >= 0)
) AUTO_INCREMENT = 100001;
