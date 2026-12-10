-- MySQL 8.x. Stop ALL importer instances. Back up schema, data, routines, triggers.
-- Requires the completed common-file-checkpoints and unified file_status migrations.
-- Run on a disposable database copy first. Execute with stop-on-error.
-- No records are deleted. Primary key changes and unique indexes are DDL (implicit commits).
USE dpd1;
DROP PROCEDURE IF EXISTS migrate_same_filename_v1;
DELIMITER $$
CREATE PROCEDURE migrate_same_filename_v1()
BEGIN
    DECLARE current_pk VARCHAR(255);
    IF (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE()
        AND table_name='file_status' AND column_name IN ('reference_no','file_name','ingest_order','checkpoint_offset','next_batch','processed_records','content_sha256','owner_token'))<>8 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Apply unified status and checkpoint migrations first';
    END IF;
    IF (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
        AND table_name IN ('file_registry','file_data_records','file_data','dpd1_log_file','upstox_log_file','upstox_modification_log','nominee_registry_file','ddpi_registry_file') AND engine='InnoDB')<>8 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Expected eight existing InnoDB source/BOID tables';
    END IF;
    IF (SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema=DATABASE()
        AND event_object_table='file_data_records' AND trigger_name IN ('file_data_registry_bi','file_data_registry_bu','boid_detail_ai','boid_detail_au','boid_detail_ad'))<>5
       OR (SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema=DATABASE()
        AND event_object_table='file_status' AND trigger_name IN ('unified_dpd1_registry_ai','unified_dpd1_data_au'))<>2
       OR (SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema=DATABASE()
        AND event_object_table='dpd1_log_file' AND trigger_name IN ('registry_dpd1_log_file_ai','file_data_fyers_au'))<>2
       OR (SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema=DATABASE()
        AND event_object_table='upstox_modification_log' AND trigger_name IN ('file_data_upstox_ai','file_data_upstox_au'))<>2 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Expected BOID synchronization triggers not found; inspect before migration';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.routines WHERE routine_schema=DATABASE() AND routine_name='boid_remove_record' AND routine_definition LIKE '%ddpi_registry%') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='BOID deletion routine must support DDPI contributions';
    END IF;
    IF EXISTS(SELECT 1 FROM upstox_log_file GROUP BY file_name HAVING COUNT(*)>1)
       OR EXISTS(SELECT 1 FROM nominee_registry_file GROUP BY file_name HAVING COUNT(*)>1)
       OR EXISTS(SELECT 1 FROM ddpi_registry_file GROUP BY file_name HAVING COUNT(*)>1)
       OR EXISTS(SELECT 1 FROM file_registry GROUP BY source_table,file_name HAVING COUNT(*)>1) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Duplicate historical filenames: inspect duplicate-filenames.sql; no automatic merge';
    END IF;
    IF EXISTS(SELECT 1 FROM dpd1_log_file f JOIN upstox_log_file u ON CONVERT(f.file_name USING utf8mb4) COLLATE utf8mb4_bin=CONVERT(u.file_name USING utf8mb4) COLLATE utf8mb4_bin) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Same filename belongs to Fyers and Upstox; resolve archive ownership first';
    END IF;
    IF EXISTS(SELECT 1 FROM file_status GROUP BY reference_no,LOWER(file_name) HAVING COUNT(*)>1) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Case-only filename variants in file_status; resolve before Windows archive replacement';
    END IF;
    SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index) INTO current_pk
    FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='upstox_modification_log' AND index_name='PRIMARY';
    IF current_pk IS NULL OR current_pk NOT IN ('request_id','file_id,request_id') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Unexpected Upstox primary key';
    END IF;
    IF EXISTS(SELECT 1 FROM information_schema.key_column_usage WHERE referenced_table_schema=DATABASE() AND referenced_table_name='upstox_modification_log') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='External foreign keys reference Upstox requests; review before changing key';
    END IF;
    IF EXISTS(SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='upstox_modification_log' AND non_unique=0 AND index_name<>'PRIMARY' GROUP BY index_name HAVING GROUP_CONCAT(column_name ORDER BY seq_in_index)='request_id') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Unexpected unique request_id index; review before changing key';
    END IF;
    -- New source IDs remain CHAR(64), but only file_status.content_sha256 denotes current content.
    -- Existing source metadata IDs and file_registry IDs are retained.
    IF current_pk='request_id' THEN
        ALTER TABLE upstox_modification_log DROP PRIMARY KEY, ADD PRIMARY KEY(file_id,request_id);
    END IF;
    IF NOT EXISTS(SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='upstox_modification_log' AND column_name='request_id' AND seq_in_index=1) THEN
        ALTER TABLE upstox_modification_log ADD KEY ix_upstox_request_id(request_id);
    END IF;
    IF NOT EXISTS(SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='upstox_log_file' AND non_unique=0 GROUP BY index_name HAVING GROUP_CONCAT(column_name ORDER BY seq_in_index)='file_name') THEN
        ALTER TABLE upstox_log_file ADD UNIQUE KEY uq_upstox_file_name(file_name);
    END IF;
    IF NOT EXISTS(SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='nominee_registry_file' AND non_unique=0 GROUP BY index_name HAVING GROUP_CONCAT(column_name ORDER BY seq_in_index)='file_name') THEN
        ALTER TABLE nominee_registry_file ADD UNIQUE KEY uq_nominee_file_name(file_name);
    END IF;
    IF NOT EXISTS(SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='ddpi_registry_file' AND non_unique=0 GROUP BY index_name HAVING GROUP_CONCAT(column_name ORDER BY seq_in_index)='file_name') THEN
        ALTER TABLE ddpi_registry_file ADD UNIQUE KEY uq_ddpi_file_name(file_name);
    END IF;
END$$
DELIMITER ;
CALL migrate_same_filename_v1();
DROP PROCEDURE migrate_same_filename_v1;
-- Review these files before submitting corrected Upstox versions. Old global request_id
-- deduplication could have skipped records belonging to multiple source files.
SELECT f.file_name, f.record_count AS declared_records, COUNT(m.request_id) AS owned_records
FROM upstox_log_file f LEFT JOIN upstox_modification_log m ON m.file_id=f.id
GROUP BY f.id,f.file_name,f.record_count HAVING COUNT(m.request_id)<>f.record_count;
SHOW INDEX FROM upstox_modification_log WHERE Key_name='PRIMARY';
