-- Run on the existing dpd1 database after installing the previous BOID migrations.
-- Stop importers and back up before applying. No existing tables are altered.
USE dpd1;
CREATE TABLE IF NOT EXISTS nominee_registry_file (
    id CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL PRIMARY KEY,
    file_name VARCHAR(255) NOT NULL,
    record_count INT UNSIGNED NOT NULL,
    created_at TIMESTAMP(0) NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
-- Java registers the file in file_registry within the same transaction.
-- Existing file_data_records triggers consolidate each nominee into file_data.
-- No additional trigger or view is needed.
