-- ============================================================
-- GROUP MANAGEMENT SYSTEM - DATABASE SCHEMA
-- ------------------------------------------------------------
-- Run this whole script once, e.g.:
--   mysql -u root -p < schema.sql
-- ============================================================

DROP DATABASE IF EXISTS group_management_db;
CREATE DATABASE group_management_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE group_management_db;

-- ------------------------------------------------------------
-- TABLE: group_master
-- Top of the hierarchy: Group -> Chain -> Brand -> Outlet -> Customer
-- Named group_master (not `group`) because GROUP is a reserved
-- SQL keyword and would require back-ticking everywhere.
-- ------------------------------------------------------------
CREATE TABLE group_master (
    group_id     BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    group_name   VARCHAR(150)      NOT NULL,
    is_active    BOOLEAN           NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMP         NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP         NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT uq_group_name UNIQUE (group_name)
) ENGINE = InnoDB;

-- ------------------------------------------------------------
-- TABLE: chain
-- Each Chain belongs to exactly one Group (FK group_id).
-- Soft delete via is_active - rows are NEVER physically removed.
-- ------------------------------------------------------------
CREATE TABLE chain (
    chain_id      BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    group_id      BIGINT UNSIGNED   NOT NULL,
    company_name  VARCHAR(200)      NOT NULL,
    gstn_no       VARCHAR(15)       NOT NULL,
    is_active     BOOLEAN           NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP         NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP         NOT NULL DEFAULT CURRENT_TIMESTAMP
                                     ON UPDATE CURRENT_TIMESTAMP,

    -- GST numbers are unique system-wide (India GSTIN format: 15 chars)
    CONSTRAINT uq_chain_gstn UNIQUE (gstn_no),

    -- Prevents two active chains in the SAME group from sharing a
    -- company name (duplicate-company-in-same-group rule).
    CONSTRAINT uq_chain_group_company UNIQUE (group_id, company_name),

    -- Basic format guard at the DB layer as a last line of defense
    -- (real format validation also happens in JS + Servlet layers).
    CONSTRAINT chk_gstn_length CHECK (CHAR_LENGTH(gstn_no) = 15),

    CONSTRAINT fk_chain_group
        FOREIGN KEY (group_id) REFERENCES group_master(group_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
) ENGINE = InnoDB;

-- Indexes to speed up dashboard search/filter/sort operations
CREATE INDEX idx_chain_company_name ON chain (company_name);
CREATE INDEX idx_chain_group_id     ON chain (group_id);
CREATE INDEX idx_chain_is_active    ON chain (is_active);
CREATE INDEX idx_chain_gstn_no      ON chain (gstn_no);

-- ------------------------------------------------------------
-- SAMPLE DATA
-- ------------------------------------------------------------
INSERT INTO group_master (group_name, is_active) VALUES
    ('Sunrise Hospitality Group', TRUE),
    ('Golden Spoon Ventures', TRUE),
    ('Coastal Foods Holdings', TRUE);

INSERT INTO chain (group_id, company_name, gstn_no, is_active) VALUES
    (1, 'Sunrise Quick Bites Pvt Ltd',   '27AAAPL1234C1Z5', TRUE),
    (1, 'Sunrise Cafe Chain Pvt Ltd',    '27AAAPL1234C1Z6', TRUE),
    (2, 'Golden Spoon Diners Pvt Ltd',   '29BBBPL5678D2Z1', TRUE),
    (3, 'Coastal Seafood Chain Pvt Ltd', '33CCCPL9012E3Z9', FALSE);
