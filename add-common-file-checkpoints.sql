-- Requires the unified-file-status-dpd1-patch migration to be completed.
-- Stop all importer processes and take a database backup. Run ONCE.
USE dpd1;

ALTER TABLE file_status
    ADD COLUMN processed_records BIGINT UNSIGNED NULL,
    ADD COLUMN content_sha256 CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD KEY ix_file_status_content (reference_no, content_sha256);

-- Preserve existing DPD1 ordering. Historical files without order receive
-- distinct numbers in existing status ID order, not invented arrival times.
SET @highest_order = (SELECT COALESCE(MAX(ingest_order),0) FROM file_status);
UPDATE file_status
SET ingest_order = @highest_order + id,
    updated_at = updated_at
WHERE ingest_order IS NULL AND id > 0;

-- Historical successful non-DPD1 files have known accepted record counts,
-- but there is no actual batch history. next_batch=0 and hash=NULL indicate this.
UPDATE file_status
SET checkpoint_offset = total_records,
    processed_records = total_records,
    updated_at = updated_at
WHERE reference_no IN (2,3,4) AND status IN ('IMPORTED','COMPLETED')
  AND total_records IS NOT NULL AND content_sha256 IS NULL AND id > 0;

UPDATE file_status
SET processed_records = total_records, updated_at = updated_at
WHERE reference_no = 1 AND status IN ('IMPORTED','COMPLETED')
  AND total_records IS NOT NULL AND id > 0;

-- New files use file_status.id as the globally unique ingest order.
-- Preserve any existing AUTO_INCREMENT reservation and skip historical orders.
SET @new_auto_id = (SELECT GREATEST(
  COALESCE(MAX(id),0)+1, COALESCE(MAX(ingest_order),0)+1,
  COALESCE((SELECT AUTO_INCREMENT FROM information_schema.TABLES
     WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='file_status'),1))
  FROM file_status);
SET @ddl = CONCAT('ALTER TABLE file_status AUTO_INCREMENT=', @new_auto_id);
PREPARE checkpoint_ddl FROM @ddl;
EXECUTE checkpoint_ddl;
DEALLOCATE PREPARE checkpoint_ddl;

SELECT reference_no,COUNT(*) AS files,
       SUM(ingest_order IS NULL) AS missing_ingest_order
FROM file_status GROUP BY reference_no ORDER BY reference_no;
