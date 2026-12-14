-- V1__init.sql: Core CivicWarranty production schema (MySQL 8.x + Spatial SRID 4326)

CREATE TABLE roles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(32) NOT NULL UNIQUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO roles (name) VALUES
    ('CITIZEN'),
    ('CONTRACTOR'),
    ('ENGINEER'),
    ('AUDITOR');

CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    phone VARCHAR(32) NULL,
    organization VARCHAR(200) NULL,
    role_id BIGINT NOT NULL,
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    approved BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_users_role FOREIGN KEY (role_id) REFERENCES roles(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE email_verification_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token VARCHAR(128) NOT NULL UNIQUE,
    expires_at TIMESTAMP(6) NOT NULL,
    used_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_evt_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE refresh_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    expires_at TIMESTAMP(6) NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_rt_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE contract_templates (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500) NOT NULL,
    standard_dlp_months INT NOT NULL,
    minor_non_road_dlp_months INT NULL,
    minor_cost_threshold_inr DECIMAL(16, 2) NULL,
    structural_dlp_months INT NULL,
    maintenance_schedule_months INT NULL,
    performance_security_buffer_days INT NOT NULL DEFAULT 45,
    customizable_dnp BOOLEAN NOT NULL DEFAULT FALSE,
    default_notice_window_days INT NOT NULL DEFAULT 14,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Seed statutory contract rule templates only
INSERT INTO contract_templates (
    code, name, description, standard_dlp_months, minor_non_road_dlp_months,
    minor_cost_threshold_inr, structural_dlp_months, maintenance_schedule_months,
    performance_security_buffer_days, customizable_dnp, default_notice_window_days
) VALUES
    (
        'CPWD_GCC_2023',
        'CPWD General Conditions of Contract 2023',
        '12-month standard DLP; 6-month DLP for non-road works <= INR 10,00,000; 60-month structural DLP.',
        12, 6, 1000000.00, 60, NULL, 45, FALSE, 14
    ),
    (
        'PMGSY_5YR',
        'PMGSY 5-Year Routine Maintenance & DLP',
        '60-month Defects Liability Period with mandatory routine maintenance schedule and performance security valid 45 days past DLP expiry.',
        60, NULL, NULL, 60, 60, 45, FALSE, 21
    ),
    (
        'EPC_10YR',
        'EPC 10-Year Highway / Structural Obligation',
        '120-month long-term Engineering, Procurement & Construction defect liability and durability obligation.',
        120, NULL, NULL, 120, 120, 60, FALSE, 21
    ),
    (
        'FIDIC_DNP',
        'FIDIC Red/Yellow Book Defects Notification Period',
        'Configurable Defects Notification Period (DNP) tailored to multilateral and urban infrastructure contracts.',
        12, NULL, NULL, NULL, NULL, 45, TRUE, 28
    );

CREATE TABLE department_governance (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    department_code VARCHAR(64) NOT NULL UNIQUE,
    department_name VARCHAR(150) NOT NULL,
    governance_mode VARCHAR(32) NOT NULL DEFAULT 'ENFORCED_LOCK',
    updated_by_user_id BIGINT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT chk_gov_mode CHECK (governance_mode IN ('ADVISORY_ALERT', 'ENFORCED_LOCK'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO department_governance (department_code, department_name, governance_mode) VALUES
    ('PWD_ROADS', 'Public Works - Roads & Bridges', 'ENFORCED_LOCK'),
    ('MUNICIPAL_DRAINS', 'Stormwater Drains & Culverts', 'ENFORCED_LOCK'),
    ('WATER_SUPPLY', 'Urban Water & Sewer Pipelines', 'ADVISORY_ALERT'),
    ('BUILDING_WORKS', 'Civic Public Buildings & Schools', 'ENFORCED_LOCK');

CREATE TABLE assets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    asset_code VARCHAR(64) NOT NULL,
    name VARCHAR(200) NOT NULL,
    asset_type VARCHAR(32) NOT NULL,
    department_code VARCHAR(64) NOT NULL,
    ward_code VARCHAR(64) NOT NULL,
    zone_code VARCHAR(64) NOT NULL,
    contractor_name VARCHAR(200) NOT NULL,
    contractor_reg_no VARCHAR(64) NOT NULL,
    contractor_email VARCHAR(255) NOT NULL,
    contract_template_code VARCHAR(64) NOT NULL,
    sanctioned_cost_inr DECIMAL(16, 2) NOT NULL,
    length_km DECIMAL(10, 3) NOT NULL DEFAULT 0.000,
    geometry GEOMETRY NOT NULL SRID 4326,
    centroid POINT NOT NULL SRID 4326,
    completion_cert_object_key VARCHAR(512) NULL,
    completion_cert_sha256 VARCHAR(64) NULL,
    phased_handover_dates_json JSON NULL,
    certified_completion_date DATE NOT NULL,
    workmanship_dlp_expiry DATE NOT NULL,
    specialist_bonds_json JSON NULL,
    retention_rate_pct DECIMAL(5, 2) NOT NULL DEFAULT 5.00,
    locked_retention_inr DECIMAL(16, 2) NOT NULL DEFAULT 0.00,
    tranche1_released_inr DECIMAL(16, 2) NOT NULL DEFAULT 0.00,
    tranche2_released_inr DECIMAL(16, 2) NOT NULL DEFAULT 0.00,
    retention_status VARCHAR(32) NOT NULL DEFAULT 'LOCKED',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    SPATIAL INDEX idx_assets_geometry (geometry),
    SPATIAL INDEX idx_assets_centroid (centroid),
    CONSTRAINT fk_assets_template FOREIGN KEY (contract_template_code) REFERENCES contract_templates(code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ra_bills (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    asset_id BIGINT NOT NULL,
    bill_number VARCHAR(64) NOT NULL,
    bill_date DATE NOT NULL,
    gross_amount_inr DECIMAL(16, 2) NOT NULL,
    retention_pct DECIMAL(5, 2) NOT NULL,
    retention_deducted_inr DECIMAL(16, 2) NOT NULL,
    gst_deducted_inr DECIMAL(16, 2) NOT NULL DEFAULT 0.00,
    tds_deducted_inr DECIMAL(16, 2) NOT NULL DEFAULT 0.00,
    net_payable_inr DECIMAL(16, 2) NOT NULL,
    tranche_target VARCHAR(16) NOT NULL DEFAULT 'TRANCHE_1',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_rabill_asset FOREIGN KEY (asset_id) REFERENCES assets(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE bank_guarantees (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    asset_id BIGINT NOT NULL,
    instrument_number VARCHAR(64) NOT NULL,
    issuing_bank VARCHAR(150) NOT NULL,
    amount_inr DECIMAL(16, 2) NOT NULL,
    issue_date DATE NOT NULL,
    expiry_date DATE NOT NULL,
    tranche_scope VARCHAR(32) NOT NULL DEFAULT 'PERFORMANCE_DLP',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_bg_asset FOREIGN KEY (asset_id) REFERENCES assets(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE dsc_signatures (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    document_type VARCHAR(64) NOT NULL,
    document_id BIGINT NOT NULL,
    certificate_serial VARCHAR(128) NOT NULL,
    subject_dn VARCHAR(512) NOT NULL,
    payload_sha256 VARCHAR(64) NOT NULL,
    signature_base64 TEXT NOT NULL,
    verified BOOLEAN NOT NULL DEFAULT FALSE,
    signed_by_user_id BIGINT NULL,
    signed_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE retention_releases (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    asset_id BIGINT NOT NULL,
    tranche VARCHAR(16) NOT NULL,
    amount_inr DECIMAL(16, 2) NOT NULL,
    gst_reconciled_inr DECIMAL(16, 2) NOT NULL,
    tds_reconciled_inr DECIMAL(16, 2) NOT NULL,
    gst_certificate_ref VARCHAR(128) NOT NULL,
    tds_certificate_ref VARCHAR(128) NOT NULL,
    final_completion_cert_key VARCHAR(512) NULL,
    dsc_signature_id BIGINT NULL,
    released_by_user_id BIGINT NULL,
    released_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_rr_asset FOREIGN KEY (asset_id) REFERENCES assets(id) ON DELETE CASCADE,
    CONSTRAINT fk_rr_dsc FOREIGN KEY (dsc_signature_id) REFERENCES dsc_signatures(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE utility_permits (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    permit_number VARCHAR(64) NOT NULL,
    agency_name VARCHAR(150) NOT NULL,
    utility_type VARCHAR(32) NOT NULL,
    geometry GEOMETRY NOT NULL SRID 4326,
    valid_from DATE NOT NULL,
    valid_to DATE NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    SPATIAL INDEX idx_utility_permits_geometry (geometry)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE defect_tickets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_code VARCHAR(64) NOT NULL,
    asset_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    language_code VARCHAR(8) NOT NULL DEFAULT 'en',
    location POINT NOT NULL SRID 4326,
    gps_accuracy_meters DOUBLE NULL,
    photo_object_key VARCHAR(512) NULL,
    photo_sha256 VARCHAR(64) NULL,
    client_sha256 VARCHAR(64) NULL,
    reporter_name VARCHAR(150) NULL,
    reporter_contact VARCHAR(255) NULL,
    attribution VARCHAR(32) NOT NULL DEFAULT 'UNCLASSIFIED',
    intersecting_permit_id BIGINT NULL,
    override_reason_code VARCHAR(64) NULL,
    override_notes VARCHAR(500) NULL,
    state VARCHAR(32) NOT NULL DEFAULT 'LOCKED',
    notice_window_days INT NOT NULL DEFAULT 14,
    notice_issued_at TIMESTAMP(6) NULL,
    notice_due_at TIMESTAMP(6) NULL,
    joint_inspection_notes TEXT NULL,
    joint_inspection_at TIMESTAMP(6) NULL,
    repair_photo_object_key VARCHAR(512) NULL,
    repair_photo_sha256 VARCHAR(64) NULL,
    repair_lat DOUBLE NULL,
    repair_lng DOUBLE NULL,
    repair_submitted_at TIMESTAMP(6) NULL,
    rectification_cost_inr DECIMAL(16, 2) NOT NULL DEFAULT 0.00,
    confirmation_count INT NOT NULL DEFAULT 1,
    verified_by_user_id BIGINT NULL,
    verified_at TIMESTAMP(6) NULL,
    dsc_signature_id BIGINT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    SPATIAL INDEX idx_defect_tickets_location (location),
    CONSTRAINT fk_dt_asset FOREIGN KEY (asset_id) REFERENCES assets(id) ON DELETE CASCADE,
    CONSTRAINT fk_dt_permit FOREIGN KEY (intersecting_permit_id) REFERENCES utility_permits(id),
    CONSTRAINT fk_dt_dsc FOREIGN KEY (dsc_signature_id) REFERENCES dsc_signatures(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE defect_confirmations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_id BIGINT NOT NULL,
    location POINT NOT NULL SRID 4326,
    gps_accuracy_meters DOUBLE NULL,
    description TEXT NOT NULL,
    photo_object_key VARCHAR(512) NULL,
    photo_sha256 VARCHAR(64) NULL,
    client_sha256 VARCHAR(64) NULL,
    reporter_name VARCHAR(150) NULL,
    reporter_contact VARCHAR(255) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    SPATIAL INDEX idx_defect_confirmations_location (location),
    CONSTRAINT fk_dc_ticket FOREIGN KEY (ticket_id) REFERENCES defect_tickets(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE expiry_alert_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    target_type VARCHAR(32) NOT NULL,
    target_id BIGINT NOT NULL,
    threshold_days INT NOT NULL,
    recipient_email VARCHAR(255) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    sent_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE audit_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sequence_no BIGINT NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    entity_id VARCHAR(64) NOT NULL,
    action VARCHAR(64) NOT NULL,
    actor_username VARCHAR(255) NOT NULL,
    actor_role VARCHAR(32) NOT NULL,
    payload_json JSON NOT NULL,
    prev_hash VARCHAR(64) NOT NULL,
    event_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
