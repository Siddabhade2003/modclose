USE dpd1;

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
