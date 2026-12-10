USE dpd1;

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
    UNIQUE KEY uq_file_status_reference_name (reference_no, file_name),
    KEY ix_file_status_category_state (reference_no, status),
    KEY ix_file_status_updated (updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
