CREATE TABLE IF NOT EXISTS file_status (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    file_name VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    reference_no TINYINT UNSIGNED NOT NULL,
    file_size BIGINT UNSIGNED NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'READY',
    total_records BIGINT UNSIGNED NULL,
    attempts BIGINT UNSIGNED NULL DEFAULT 0,
    retry_count BIGINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN attempts IS NULL THEN NULL
             WHEN attempts = 0 THEN 0 ELSE attempts - 1 END
    ) STORED,
    last_error VARCHAR(1000) NULL,
    created_at TIMESTAMP(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(0) NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    ingest_order BIGINT NULL,
    checkpoint_offset BIGINT NOT NULL DEFAULT 0,
    next_batch BIGINT NOT NULL DEFAULT 0,
    owner_token CHAR(36) NULL,
    processed_records BIGINT UNSIGNED NULL,
    content_sha256 CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
    dpd1_file_name CHAR(64) CHARACTER SET ascii COLLATE ascii_general_ci
        GENERATED ALWAYS AS (CASE WHEN reference_no=1 THEN file_name ELSE NULL END) STORED,
    UNIQUE KEY uq_file_status_dpd1_name (dpd1_file_name),
    UNIQUE KEY uq_file_status_ingest_order (ingest_order),
    UNIQUE KEY uq_file_status_reference_name (reference_no, file_name),
    KEY ix_file_status_category_state (reference_no, status),
    KEY ix_file_status_updated (updated_at),
    KEY ix_file_status_content (reference_no, content_sha256)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS dpd1_batch (
                                          file_name CHAR(64) CHARACTER SET ascii NOT NULL,
    batch_no BIGINT NOT NULL,
    end_offset BIGINT NOT NULL,
    PRIMARY KEY (file_name, batch_no),
    FOREIGN KEY (file_name)
    REFERENCES file_status(dpd1_file_name)
    ) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS dpd1_account (
                                            id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
                                            boid CHAR(16) CHARACTER SET ascii NOT NULL,
    file_name CHAR(64) CHARACTER SET ascii NOT NULL,
    data JSON NOT NULL,
    file_date LONGTEXT NULL,
    created_at TIMESTAMP(0) NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(0) NOT NULL
    DEFAULT CURRENT_TIMESTAMP
    ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_dpd1_account_boid_file (boid, file_name),
    FOREIGN KEY (file_name)
    REFERENCES file_status(dpd1_file_name)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS dpd1_account_file (
                                                 account_id BIGINT UNSIGNED NOT NULL,
                                                 file_name CHAR(64) CHARACTER SET ascii NOT NULL,
    PRIMARY KEY (account_id, file_name),
    FOREIGN KEY (account_id)
    REFERENCES dpd1_account(id),
    FOREIGN KEY (file_name)
    REFERENCES file_status(dpd1_file_name)
    ) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS dpd1_reject (
                                           file_name CHAR(64) CHARACTER SET ascii NOT NULL,
    record_offset BIGINT NOT NULL,
    reason VARCHAR(1000) NOT NULL,
    raw_record MEDIUMTEXT NOT NULL,
    PRIMARY KEY (file_name, record_offset),
    FOREIGN KEY (file_name)
    REFERENCES file_status(dpd1_file_name)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS dpd1_batch_failure (
                                                  file_name CHAR(64) CHARACTER SET ascii NOT NULL,
    batch_no BIGINT NOT NULL,
    start_offset BIGINT NOT NULL,
    end_offset BIGINT NOT NULL,
    error_type VARCHAR(255) NOT NULL,
    PRIMARY KEY (file_name, batch_no),
    FOREIGN KEY (file_name)
    REFERENCES file_status(dpd1_file_name)
    ) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS dpd1_log_file (
    file_name CHAR(64) CHARACTER SET ascii PRIMARY KEY,
    file_size BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'READY',
    attempts INT NOT NULL DEFAULT 0,
    retry_count INT
        GENERATED ALWAYS AS (GREATEST(attempts - 1, 0)) STORED,
    rows_imported BIGINT NOT NULL DEFAULT 0,
    owner_token CHAR(36),
    last_error VARCHAR(1000),
    created_at TIMESTAMP(0) NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(0) NOT NULL
        DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS dpd1_audit_log (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    file_name CHAR(64) CHARACTER SET ascii NOT NULL,
    record_number BIGINT NOT NULL,
    client_id VARCHAR(64),
    boid CHAR(16) CHARACTER SET ascii NOT NULL,
    pan VARCHAR(20),
    section VARCHAR(100),
    change_type VARCHAR(40) NOT NULL,
    field_name VARCHAR(100) NOT NULL,
    log_created_at DATETIME(6) NULL,
    log_completed_at DATETIME(6) NULL,
    old_value MEDIUMTEXT,
    new_value MEDIUMTEXT,
    created_at TIMESTAMP(0) NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(0) NOT NULL
        DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_dpd1_audit_file_record (file_name, record_number),
    KEY ix_dpd1_audit_boid (boid),
    KEY ix_dpd1_audit_change_type (change_type),
    KEY ix_dpd1_log_completed_at (log_completed_at),
    FOREIGN KEY (file_name)
        REFERENCES dpd1_log_file(file_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Additive PDF storage; no changes to current DPD1/log/registry data.
CREATE TABLE IF NOT EXISTS pdf_parser_result (
    file_name VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL PRIMARY KEY,
    content_sha256 CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    boid VARCHAR(32) NULL,
    ucc VARCHAR(64) NULL,
    template_name VARCHAR(100) NOT NULL,
    form_type VARCHAR(150) NULL,
    modification_type VARCHAR(150) NULL,
    pdf JSON NOT NULL,
    pdf_old_value JSON NOT NULL,
    pdf_new_value JSON NOT NULL,
    created_at TIMESTAMP(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(0) NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY ix_pdf_boid (boid), KEY ix_pdf_ucc (ucc)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
