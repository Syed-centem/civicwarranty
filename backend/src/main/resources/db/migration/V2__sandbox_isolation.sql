-- V2__sandbox_isolation.sql: Strict PRODUCTION vs SANDBOX partitioning across all domain tables

CREATE TABLE sandbox_sessions (
    id VARCHAR(64) PRIMARY KEY,
    target_email VARCHAR(255) NOT NULL,
    current_step INT NOT NULL DEFAULT 1,
    active_role_lens VARCHAR(32) NOT NULL DEFAULT 'CITIZEN',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    expires_at TIMESTAMP(6) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Partition assets
ALTER TABLE assets
    ADD COLUMN workspace_scope VARCHAR(16) NOT NULL DEFAULT 'PRODUCTION',
    ADD COLUMN sandbox_session_id VARCHAR(64) NULL,
    ADD COLUMN scope_key VARCHAR(80) AS (CONCAT(workspace_scope, ':', COALESCE(sandbox_session_id, 'PROD'))) STORED,
    ADD CONSTRAINT chk_assets_scope CHECK (workspace_scope IN ('PRODUCTION', 'SANDBOX')),
    ADD INDEX idx_assets_scope (workspace_scope, sandbox_session_id),
    ADD UNIQUE INDEX uq_assets_scope_code (scope_key, asset_code);

-- Partition ra_bills
ALTER TABLE ra_bills
    ADD COLUMN workspace_scope VARCHAR(16) NOT NULL DEFAULT 'PRODUCTION',
    ADD COLUMN sandbox_session_id VARCHAR(64) NULL,
    ADD CONSTRAINT chk_rabills_scope CHECK (workspace_scope IN ('PRODUCTION', 'SANDBOX')),
    ADD INDEX idx_rabills_scope (workspace_scope, sandbox_session_id);

-- Partition bank_guarantees
ALTER TABLE bank_guarantees
    ADD COLUMN workspace_scope VARCHAR(16) NOT NULL DEFAULT 'PRODUCTION',
    ADD COLUMN sandbox_session_id VARCHAR(64) NULL,
    ADD CONSTRAINT chk_bg_scope CHECK (workspace_scope IN ('PRODUCTION', 'SANDBOX')),
    ADD INDEX idx_bg_scope (workspace_scope, sandbox_session_id);

-- Partition retention_releases
ALTER TABLE retention_releases
    ADD COLUMN workspace_scope VARCHAR(16) NOT NULL DEFAULT 'PRODUCTION',
    ADD COLUMN sandbox_session_id VARCHAR(64) NULL,
    ADD CONSTRAINT chk_rr_scope CHECK (workspace_scope IN ('PRODUCTION', 'SANDBOX')),
    ADD INDEX idx_rr_scope (workspace_scope, sandbox_session_id);

-- Partition dsc_signatures
ALTER TABLE dsc_signatures
    ADD COLUMN workspace_scope VARCHAR(16) NOT NULL DEFAULT 'PRODUCTION',
    ADD COLUMN sandbox_session_id VARCHAR(64) NULL,
    ADD CONSTRAINT chk_dsc_scope CHECK (workspace_scope IN ('PRODUCTION', 'SANDBOX')),
    ADD INDEX idx_dsc_scope (workspace_scope, sandbox_session_id);

-- Partition utility_permits
ALTER TABLE utility_permits
    ADD COLUMN workspace_scope VARCHAR(16) NOT NULL DEFAULT 'PRODUCTION',
    ADD COLUMN sandbox_session_id VARCHAR(64) NULL,
    ADD COLUMN scope_key VARCHAR(80) AS (CONCAT(workspace_scope, ':', COALESCE(sandbox_session_id, 'PROD'))) STORED,
    ADD CONSTRAINT chk_permits_scope CHECK (workspace_scope IN ('PRODUCTION', 'SANDBOX')),
    ADD INDEX idx_permits_scope (workspace_scope, sandbox_session_id),
    ADD UNIQUE INDEX uq_permits_scope_num (scope_key, permit_number);

-- Partition defect_tickets
ALTER TABLE defect_tickets
    ADD COLUMN workspace_scope VARCHAR(16) NOT NULL DEFAULT 'PRODUCTION',
    ADD COLUMN sandbox_session_id VARCHAR(64) NULL,
    ADD COLUMN scope_key VARCHAR(80) AS (CONCAT(workspace_scope, ':', COALESCE(sandbox_session_id, 'PROD'))) STORED,
    ADD CONSTRAINT chk_tickets_scope CHECK (workspace_scope IN ('PRODUCTION', 'SANDBOX')),
    ADD INDEX idx_tickets_scope (workspace_scope, sandbox_session_id),
    ADD UNIQUE INDEX uq_tickets_scope_code (scope_key, ticket_code);

-- Partition defect_confirmations
ALTER TABLE defect_confirmations
    ADD COLUMN workspace_scope VARCHAR(16) NOT NULL DEFAULT 'PRODUCTION',
    ADD COLUMN sandbox_session_id VARCHAR(64) NULL,
    ADD CONSTRAINT chk_dc_scope CHECK (workspace_scope IN ('PRODUCTION', 'SANDBOX')),
    ADD INDEX idx_dc_scope (workspace_scope, sandbox_session_id);

-- Partition expiry_alert_logs
ALTER TABLE expiry_alert_logs
    ADD COLUMN workspace_scope VARCHAR(16) NOT NULL DEFAULT 'PRODUCTION',
    ADD COLUMN sandbox_session_id VARCHAR(64) NULL,
    ADD CONSTRAINT chk_eal_scope CHECK (workspace_scope IN ('PRODUCTION', 'SANDBOX')),
    ADD INDEX idx_eal_scope (workspace_scope, sandbox_session_id),
    ADD UNIQUE INDEX uq_eal_dedup (workspace_scope, target_type, target_id, threshold_days);

-- Partition audit_events with isolated hash-chain sequences
ALTER TABLE audit_events
    ADD COLUMN workspace_scope VARCHAR(16) NOT NULL DEFAULT 'PRODUCTION',
    ADD COLUMN sandbox_session_id VARCHAR(64) NULL,
    ADD COLUMN scope_key VARCHAR(80) AS (CONCAT(workspace_scope, ':', COALESCE(sandbox_session_id, 'PROD'))) STORED,
    ADD CONSTRAINT chk_audit_scope CHECK (workspace_scope IN ('PRODUCTION', 'SANDBOX')),
    ADD INDEX idx_audit_scope (workspace_scope, sandbox_session_id),
    ADD UNIQUE INDEX uq_audit_scope_seq (scope_key, sequence_no);
