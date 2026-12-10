-- Run once as a database administrator with all importers stopped.
-- Back up the database first. Select the same schema used by the application.
USE dpd1;

CREATE TABLE IF NOT EXISTS file_registry (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    file_name VARCHAR(255) NOT NULL,
    file_type VARCHAR(50) NOT NULL,
    file_date DATE NULL,
    source_table VARCHAR(64) CHARACTER SET ascii NOT NULL INVISIBLE,
    source_id VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL INVISIBLE,
    created_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_registry_source (source_table, source_id),
    KEY ix_registry_type_date (file_type, file_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Upgrade an existing registry in place; preserve reference IDs and rows.
DROP TRIGGER IF EXISTS registry_dpd1_file_ai;
DROP TRIGGER IF EXISTS registry_dpd1_log_file_ai;
DROP TRIGGER IF EXISTS registry_upstox_log_file_ai;

SET @registry_ddl = IF(EXISTS(
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'file_registry'
      AND column_name = 'client'
), 'ALTER TABLE file_registry DROP COLUMN client', 'DO 0');
PREPARE registry_stmt FROM @registry_ddl;
EXECUTE registry_stmt;
DEALLOCATE PREPARE registry_stmt;

SET @registry_ddl = IF(EXISTS(
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'file_registry'
      AND column_name = 'modtype'
), 'ALTER TABLE file_registry DROP COLUMN modtype', 'DO 0');
PREPARE registry_stmt FROM @registry_ddl;
EXECUTE registry_stmt;
DEALLOCATE PREPARE registry_stmt;

ALTER TABLE file_registry
    ALTER COLUMN source_table SET INVISIBLE,
    ALTER COLUMN source_id SET INVISIBLE;

-- Upstox may not yet have been enabled on a fresh deployment.
CREATE TABLE IF NOT EXISTS upstox_log_file (
 id CHAR(64) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
 file_name VARCHAR(255) NOT NULL,
 record_count INT NOT NULL,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS upstox_modification_log (
 request_id VARCHAR(255) COLLATE utf8mb4_bin PRIMARY KEY,
 boid VARCHAR(32) NOT NULL,
 ucc VARCHAR(64) NOT NULL,
 data JSON NOT NULL,
 file_id CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 INDEX idx_boid (boid), INDEX idx_ucc (ucc),
 FOREIGN KEY (file_id) REFERENCES upstox_log_file(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;


-- Backfill and register future dpd1_file rows. Existing reference IDs stay unchanged.
INSERT INTO file_registry (file_name,file_type,file_date,source_table,source_id,created_at)
SELECT f.file_name,'DPD1',CASE WHEN f.file_name REGEXP '[.][0-9]{8}$' THEN STR_TO_DATE(RIGHT(f.file_name,8),'%d%m%Y') ELSE NULL END,'dpd1_file',f.file_name,f.created_at FROM dpd1_file AS f
ON DUPLICATE KEY UPDATE id = file_registry.id;

DROP TRIGGER IF EXISTS registry_dpd1_file_ai;
CREATE TRIGGER registry_dpd1_file_ai AFTER INSERT ON dpd1_file
FOR EACH ROW
INSERT INTO file_registry (file_name,file_type,file_date,source_table,source_id,created_at)
VALUES (NEW.file_name,'DPD1',CASE WHEN NEW.file_name REGEXP '[.][0-9]{8}$' THEN STR_TO_DATE(RIGHT(NEW.file_name,8),'%d%m%Y') ELSE NULL END,'dpd1_file',NEW.file_name,NEW.created_at)
ON DUPLICATE KEY UPDATE id = file_registry.id;

-- Backfill and register future dpd1_log_file rows. Existing reference IDs stay unchanged.
INSERT INTO file_registry (file_name,file_type,file_date,source_table,source_id,created_at)
SELECT f.file_name,'LOG',NULL,'dpd1_log_file',f.file_name,f.created_at FROM dpd1_log_file AS f
ON DUPLICATE KEY UPDATE id = file_registry.id;

DROP TRIGGER IF EXISTS registry_dpd1_log_file_ai;
CREATE TRIGGER registry_dpd1_log_file_ai AFTER INSERT ON dpd1_log_file
FOR EACH ROW
INSERT INTO file_registry (file_name,file_type,file_date,source_table,source_id,created_at)
VALUES (NEW.file_name,'LOG',NULL,'dpd1_log_file',NEW.file_name,NEW.created_at)
ON DUPLICATE KEY UPDATE id = file_registry.id;

-- Backfill and register future upstox_log_file rows. Existing reference IDs stay unchanged.
INSERT INTO file_registry (file_name,file_type,file_date,source_table,source_id,created_at)
SELECT f.file_name,'LOG',NULL,'upstox_log_file',f.id,f.created_at FROM upstox_log_file AS f
ON DUPLICATE KEY UPDATE id = file_registry.id;

DROP TRIGGER IF EXISTS registry_upstox_log_file_ai;
CREATE TRIGGER registry_upstox_log_file_ai AFTER INSERT ON upstox_log_file
FOR EACH ROW
INSERT INTO file_registry (file_name,file_type,file_date,source_table,source_id,created_at)
VALUES (NEW.file_name,'LOG',NULL,'upstox_log_file',NEW.id,NEW.created_at)
ON DUPLICATE KEY UPDATE id = file_registry.id;

-- Readable centralized report: use registration date when business date is unknown.
SELECT id AS reference_no, file_name, file_type,
       COALESCE(file_date, DATE(created_at)) AS display_date, created_at
FROM file_registry ORDER BY id DESC;
