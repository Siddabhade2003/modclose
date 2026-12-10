-- MySQL 8: remove unused nominee old/new columns from the main BOID table.
-- Requires the installed file-data-remove-registry-ids.sql migration.
-- Stop all importers and backfills; take a backup. Run entire script, stop on error.
-- Keep internal file_data_records columns and all source history unchanged.
USE dpd1;
DROP PROCEDURE IF EXISTS nominee_column_removal_check;
DELIMITER $$
CREATE PROCEDURE nominee_column_removal_check()
READS SQL DATA
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema=DATABASE() AND table_name='file_data'
        AND column_name IN ('boid','ucc','reference_no','dpd1','dpd1_old_value','dpd1_new_value','log','log_old_value','log_new_value','nominee_registry','created_at','updated_at','ucc_by_record')) <> 13
        OR EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='file_data' AND column_name='file_registry_ids') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Unexpected file_data schema; install registry-ID removal first';
    END IF;
    IF (SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema=DATABASE() AND event_object_table='file_data_records' AND trigger_name IN ('boid_detail_ai','boid_detail_au','boid_detail_ad')) <> 3 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Missing BOID detail triggers';
    END IF;
END$$
DELIMITER ;
CALL nominee_column_removal_check();
DROP PROCEDURE nominee_column_removal_check;

-- Keep the original stored procedure parameters for existing callers.
DROP PROCEDURE IF EXISTS boid_put_record;
DROP PROCEDURE IF EXISTS boid_remove_record;
DELIMITER $$
CREATE PROCEDURE boid_put_record(
    IN p_boid VARCHAR(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin, IN p_ucc VARCHAR(64), IN p_record BIGINT UNSIGNED,
    IN p_registry BIGINT UNSIGNED, IN p_ref INT,
    IN p_payload JSON, IN p_old LONGTEXT, IN p_new LONGTEXT,
    IN p_created DATETIME, IN p_updated DATETIME
)
MODIFIES SQL DATA
BEGIN
    DECLARE v_path VARCHAR(64);
    IF p_boid IS NULL OR TRIM(p_boid)='' OR p_ref IS NULL OR p_ref NOT IN (1,2,3) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Invalid BOID or reference number';
    END IF;
    SET v_path=CONCAT('$.', JSON_QUOTE(CAST(p_record AS CHAR)));
    INSERT INTO file_data (boid, ucc_by_record, created_at, updated_at)
    VALUES (p_boid, JSON_OBJECT(), COALESCE(p_created,CURRENT_TIMESTAMP), COALESCE(p_updated,CURRENT_TIMESTAMP))
    ON DUPLICATE KEY UPDATE boid=file_data.boid;
    UPDATE file_data
    SET ucc_by_record=IF(NULLIF(TRIM(p_ucc),'') IS NULL,
            JSON_REMOVE(ucc_by_record,v_path),JSON_SET(ucc_by_record,v_path,p_ucc)),
        `dpd1`=IF(p_ref=1,JSON_SET(COALESCE(`dpd1`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',p_payload)),`dpd1`),
        `dpd1_old_value`=IF(p_ref=1,JSON_SET(COALESCE(`dpd1_old_value`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',CAST(p_old AS JSON))),`dpd1_old_value`),
        `dpd1_new_value`=IF(p_ref=1,JSON_SET(COALESCE(`dpd1_new_value`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',CAST(p_new AS JSON))),`dpd1_new_value`),
        `log`=IF(p_ref=2,JSON_SET(COALESCE(`log`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',p_payload)),`log`),
        `log_old_value`=IF(p_ref=2,JSON_SET(COALESCE(`log_old_value`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',p_old)),`log_old_value`),
        `log_new_value`=IF(p_ref=2,JSON_SET(COALESCE(`log_new_value`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',p_new)),`log_new_value`),
        `nominee_registry`=IF(p_ref=3,JSON_SET(COALESCE(`nominee_registry`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',p_payload)),`nominee_registry`),
        created_at=LEAST(created_at,COALESCE(p_created,created_at)),
        updated_at=GREATEST(updated_at,COALESCE(p_updated,updated_at))
    WHERE boid=p_boid;
    -- Choose one known UCC deterministically; all source UCCs remain in the map.
    UPDATE file_data SET ucc=JSON_UNQUOTE(JSON_EXTRACT(ucc_by_record,
        CONCAT('$.',JSON_QUOTE(JSON_UNQUOTE(JSON_EXTRACT(JSON_KEYS(ucc_by_record),'$[0]')))))),
        updated_at=updated_at
    WHERE boid=p_boid;
END$$

-- Remove the exact historical record if the source synchronization removes it.
-- Other records belonging to the same BOID are untouched.
CREATE PROCEDURE boid_remove_record(IN p_boid VARCHAR(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin, IN p_record BIGINT UNSIGNED)
MODIFIES SQL DATA
BEGIN
    DECLARE v_path VARCHAR(64);
    SET v_path=CONCAT('$.',JSON_QUOTE(CAST(p_record AS CHAR)));
    UPDATE file_data SET
        ucc_by_record=JSON_REMOVE(ucc_by_record,v_path),
        `dpd1`=CASE WHEN JSON_LENGTH(JSON_REMOVE(`dpd1`,v_path))=0 THEN NULL ELSE JSON_REMOVE(`dpd1`,v_path) END,
        `dpd1_old_value`=CASE WHEN JSON_LENGTH(JSON_REMOVE(`dpd1_old_value`,v_path))=0 THEN NULL ELSE JSON_REMOVE(`dpd1_old_value`,v_path) END,
        `dpd1_new_value`=CASE WHEN JSON_LENGTH(JSON_REMOVE(`dpd1_new_value`,v_path))=0 THEN NULL ELSE JSON_REMOVE(`dpd1_new_value`,v_path) END,
        `log`=CASE WHEN JSON_LENGTH(JSON_REMOVE(`log`,v_path))=0 THEN NULL ELSE JSON_REMOVE(`log`,v_path) END,
        `log_old_value`=CASE WHEN JSON_LENGTH(JSON_REMOVE(`log_old_value`,v_path))=0 THEN NULL ELSE JSON_REMOVE(`log_old_value`,v_path) END,
        `log_new_value`=CASE WHEN JSON_LENGTH(JSON_REMOVE(`log_new_value`,v_path))=0 THEN NULL ELSE JSON_REMOVE(`log_new_value`,v_path) END,
        `nominee_registry`=CASE WHEN JSON_LENGTH(JSON_REMOVE(`nominee_registry`,v_path))=0 THEN NULL ELSE JSON_REMOVE(`nominee_registry`,v_path) END,
        updated_at=CURRENT_TIMESTAMP
    WHERE boid=p_boid;
    UPDATE file_data SET ucc=JSON_UNQUOTE(JSON_EXTRACT(ucc_by_record,
        CONCAT('$.',JSON_QUOTE(JSON_UNQUOTE(JSON_EXTRACT(JSON_KEYS(ucc_by_record),'$[0]')))))),
        updated_at=updated_at
    WHERE boid=p_boid;
    DELETE FROM file_data WHERE boid=p_boid AND dpd1 IS NULL AND `log` IS NULL AND nominee_registry IS NULL;
END$$
DELIMITER ;

DROP PROCEDURE IF EXISTS boid_clean_registry_metadata;
DELIMITER $$
CREATE PROCEDURE boid_clean_registry_metadata(IN p_batch_size INT)
MODIFIES SQL DATA
BEGIN
    DECLARE v_last VARCHAR(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT '';
    DECLARE v_end VARCHAR(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;
    DECLARE v_rows BIGINT UNSIGNED DEFAULT 0;
    DECLARE v_batches BIGINT UNSIGNED DEFAULT 0;
    DECLARE v_safe INT DEFAULT 0;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        SET SESSION sql_safe_updates=v_safe;
        RESIGNAL;
    END;
    SET v_safe=@@SESSION.sql_safe_updates;
    IF p_batch_size IS NULL OR p_batch_size<1 OR p_batch_size>5000 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Batch size must be between 1 and 5000';
    END IF;
    SET SESSION sql_safe_updates=0;
    batch_loop: LOOP
        SELECT MAX(boid) INTO v_end FROM (
            SELECT boid FROM file_data WHERE boid>v_last
            ORDER BY boid LIMIT p_batch_size
        ) AS batch_ids;
        IF v_end IS NULL THEN LEAVE batch_loop; END IF;
        START TRANSACTION;
        UPDATE file_data SET
            dpd1=boid_strip_registry_metadata(dpd1),
            dpd1_old_value=boid_strip_registry_metadata(dpd1_old_value),
            dpd1_new_value=boid_strip_registry_metadata(dpd1_new_value),
            `log`=boid_strip_registry_metadata(`log`),
            log_old_value=boid_strip_registry_metadata(log_old_value),
            log_new_value=boid_strip_registry_metadata(log_new_value),
            nominee_registry=boid_strip_registry_metadata(nominee_registry),
            updated_at=updated_at
        WHERE boid>v_last AND boid<=v_end;
        SET v_rows=v_rows+ROW_COUNT();
        COMMIT;
        SET v_last=v_end;
        SET v_batches=v_batches+1;
    END LOOP;
    SET SESSION sql_safe_updates=v_safe;
    SELECT v_batches AS batches_committed,v_rows AS changed_rows;
END$$
DELIMITER ;

-- Drop only the two obsolete columns, after updating their dependent routines.
SET @drop_nominee_columns = CONCAT_WS(', ',
    IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='file_data' AND column_name='nominee_registry_old_value'), 'DROP COLUMN nominee_registry_old_value', NULL),
    IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='file_data' AND column_name='nominee_registry_new_value'), 'DROP COLUMN nominee_registry_new_value', NULL));
SET @drop_nominee_sql = IF(@drop_nominee_columns='', 'SELECT 1 AS already_removed', CONCAT('ALTER TABLE file_data ',@drop_nominee_columns));
PREPARE drop_nominee_stmt FROM @drop_nominee_sql;
EXECUTE drop_nominee_stmt;
DEALLOCATE PREPARE drop_nominee_stmt;

SHOW COLUMNS FROM file_data;
SELECT COUNT(*) AS nominee_boids FROM file_data WHERE nominee_registry IS NOT NULL;
-- Rebuild the application using the updated NomineeRegistryStore.java.
-- Do not rerun older BOID installation/registry removal scripts after this patch.
