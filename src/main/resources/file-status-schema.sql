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
