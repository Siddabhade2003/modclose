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
