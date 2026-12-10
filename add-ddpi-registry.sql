-- MySQL 8. Stop all importers and take a database backup. Execute whole script, stop on error.
-- Intended for the current one-row-per-BOID schema after nominee old/new removal in file_data.
USE dpd1;
DROP PROCEDURE IF EXISTS ddpi_schema_check;
DELIMITER $$
CREATE PROCEDURE ddpi_schema_check()
READS SQL DATA
BEGIN
 IF (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='file_data' AND column_name IN ('boid','ucc','reference_no','dpd1','dpd1_old_value','dpd1_new_value','log','log_old_value','log_new_value','nominee_registry','created_at','updated_at','ucc_by_record')) <> 13
 OR EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='file_data' AND column_name IN ('file_registry_ids','nominee_registry_old_value','nominee_registry_new_value')) THEN
 SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Unexpected file_data schema; requires current BOID table'; END IF;
 IF (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='file_data_records' AND column_name IN ('id','file_registry_id','reference_no','boid','ucc','source_record_key','dpd1','dpd1_old_value','dpd1_new_value','log','log_old_value','log_new_value','nominee_registry','created_at','updated_at')) <> 15 THEN
 SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Unexpected file_data_records schema'; END IF;
 IF (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name IN ('file_registry','file_data') AND column_name='reference_no' AND extra LIKE '%STORED GENERATED%') <> 2 THEN
 SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Expected generated reference_no in both tables'; END IF;
 IF (SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema=DATABASE() AND event_object_table='file_data_records' AND trigger_name IN ('file_data_registry_bi','file_data_registry_bu','boid_detail_ai','boid_detail_au','boid_detail_ad')) <> 5 THEN
 SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Missing current BOID synchronization triggers'; END IF;
 IF EXISTS (SELECT 1 FROM file_registry WHERE reference_no NOT IN (0,1,2,3,4)) THEN
 SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Unexpected existing reference mapping'; END IF;
END$$
DELIMITER ;
CALL ddpi_schema_check();
DROP PROCEDURE ddpi_schema_check;
CREATE TABLE IF NOT EXISTS ddpi_registry_file (
 id CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL PRIMARY KEY,
 file_name VARCHAR(255) NOT NULL,
 record_count INT UNSIGNED NOT NULL,
 created_at TIMESTAMP(0) NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
-- Idempotent column additions, allowing retry after a partial migration.
SET @q=IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='file_data_records' AND column_name='ddpi_registry'),'SELECT 1','ALTER TABLE file_data_records ADD COLUMN ddpi_registry JSON NULL AFTER nominee_registry');
PREPARE stmt FROM @q; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @q=IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='file_data' AND column_name='ddpi_registry'),'SELECT 1','ALTER TABLE file_data ADD COLUMN ddpi_registry JSON NULL AFTER nominee_registry');
PREPARE stmt FROM @q; EXECUTE stmt; DEALLOCATE PREPARE stmt;
ALTER TABLE file_registry MODIFY COLUMN reference_no INT GENERATED ALWAYS AS (CASE file_type WHEN 'DPD1' THEN 1 WHEN 'LOG' THEN 2 WHEN 'NOMINEE_REGISTRY' THEN 3 WHEN 'DDPI_REGISTRY' THEN 4 ELSE 0 END) STORED;
ALTER TABLE file_data MODIFY COLUMN reference_no VARCHAR(7) GENERATED ALWAYS AS (CONCAT_WS(',',IF(dpd1 IS NOT NULL,'1',NULL),IF(`log` IS NOT NULL,'2',NULL),IF(nominee_registry IS NOT NULL,'3',NULL),IF(ddpi_registry IS NOT NULL,'4',NULL))) STORED;
DROP TRIGGER IF EXISTS file_data_registry_bi;
DROP TRIGGER IF EXISTS file_data_registry_bu;
DROP TRIGGER IF EXISTS boid_detail_ai;
DROP TRIGGER IF EXISTS boid_detail_au;
DROP TRIGGER IF EXISTS boid_detail_ad;
DROP PROCEDURE IF EXISTS boid_put_record;
DROP PROCEDURE IF EXISTS boid_remove_record;
DROP FUNCTION IF EXISTS boid_log_value_json;
DELIMITER $$
CREATE FUNCTION boid_log_value_json(p_value LONGTEXT)
RETURNS LONGTEXT CHARACTER SET utf8mb4 DETERMINISTIC NO SQL
BEGIN
    IF p_value IS NULL THEN RETURN NULL; END IF;
    IF JSON_VALID(p_value) THEN
        IF JSON_TYPE(CAST(p_value AS JSON)) IN ('OBJECT','ARRAY') THEN
            RETURN p_value;
        END IF;
    END IF;
    RETURN JSON_QUOTE(p_value);
END$$
CREATE PROCEDURE boid_put_record(
    IN p_boid VARCHAR(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin, IN p_ucc VARCHAR(64), IN p_record BIGINT UNSIGNED,
    IN p_registry BIGINT UNSIGNED, IN p_ref INT,
    IN p_payload JSON, IN p_old LONGTEXT, IN p_new LONGTEXT,
    IN p_created DATETIME, IN p_updated DATETIME
)
MODIFIES SQL DATA
BEGIN
    DECLARE v_path VARCHAR(64);
    IF p_boid IS NULL OR TRIM(p_boid)='' OR p_ref IS NULL OR p_ref NOT IN (1,2,3,4) THEN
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
            JSON_OBJECT('value',CAST(boid_log_value_json(p_old) AS JSON))),`log_old_value`),
        `log_new_value`=IF(p_ref=2,JSON_SET(COALESCE(`log_new_value`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',CAST(boid_log_value_json(p_new) AS JSON))),`log_new_value`),
        `nominee_registry`=IF(p_ref=3,JSON_SET(COALESCE(`nominee_registry`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',p_payload)),`nominee_registry`),
        `ddpi_registry`=IF(p_ref=4,JSON_SET(COALESCE(`ddpi_registry`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',p_payload)),`ddpi_registry`),
        created_at=LEAST(created_at,COALESCE(p_created,created_at)),
        updated_at=GREATEST(updated_at,COALESCE(p_updated,updated_at))
    WHERE boid=p_boid;
    -- Choose one known UCC deterministically; all source UCCs remain in the map.
    UPDATE file_data SET ucc=JSON_UNQUOTE(JSON_EXTRACT(ucc_by_record,
        CONCAT('$.',JSON_QUOTE(JSON_UNQUOTE(JSON_EXTRACT(JSON_KEYS(ucc_by_record),'$[0]')))))),
        updated_at=updated_at
    WHERE boid=p_boid;
END$$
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
        `ddpi_registry`=CASE WHEN JSON_LENGTH(JSON_REMOVE(`ddpi_registry`,v_path))=0 THEN NULL ELSE JSON_REMOVE(`ddpi_registry`,v_path) END,
        updated_at=CURRENT_TIMESTAMP
    WHERE boid=p_boid;
    UPDATE file_data SET ucc=JSON_UNQUOTE(JSON_EXTRACT(ucc_by_record,
        CONCAT('$.',JSON_QUOTE(JSON_UNQUOTE(JSON_EXTRACT(JSON_KEYS(ucc_by_record),'$[0]')))))),
        updated_at=updated_at
    WHERE boid=p_boid;
    DELETE FROM file_data WHERE boid=p_boid AND dpd1 IS NULL AND `log` IS NULL AND nominee_registry IS NULL AND ddpi_registry IS NULL;
END$$
CREATE TRIGGER file_data_registry_bi BEFORE INSERT ON file_data_records
FOR EACH ROW
BEGIN
    DECLARE v_ref INT DEFAULT NULL;
    SELECT reference_no INTO v_ref FROM file_registry WHERE id=NEW.file_registry_id;
    IF v_ref IS NULL OR v_ref NOT IN (1,2,3,4) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Unmapped file registry reference';
    END IF;
    SET NEW.reference_no=v_ref;
END$$
CREATE TRIGGER file_data_registry_bu BEFORE UPDATE ON file_data_records
FOR EACH ROW
BEGIN
    DECLARE v_ref INT DEFAULT NULL;
    SELECT reference_no INTO v_ref FROM file_registry WHERE id=NEW.file_registry_id;
    IF v_ref IS NULL OR v_ref NOT IN (1,2,3,4) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Unmapped file registry reference';
    END IF;
    SET NEW.reference_no=v_ref;
END$$

CREATE TRIGGER boid_detail_ai AFTER INSERT ON file_data_records
FOR EACH ROW
BEGIN
    CALL boid_put_record(NEW.boid,NEW.ucc,NEW.id,NEW.file_registry_id,NEW.reference_no,
        CASE NEW.reference_no WHEN 1 THEN NEW.dpd1 WHEN 2 THEN NEW.`log` WHEN 3 THEN NEW.nominee_registry WHEN 4 THEN NEW.ddpi_registry END,
        CASE NEW.reference_no WHEN 1 THEN NEW.dpd1_old_value WHEN 2 THEN NEW.log_old_value END,
        CASE NEW.reference_no WHEN 1 THEN NEW.dpd1_new_value WHEN 2 THEN NEW.log_new_value END,
        NEW.created_at,NEW.updated_at);
END$$
CREATE TRIGGER boid_detail_au AFTER UPDATE ON file_data_records
FOR EACH ROW
BEGIN
    IF NOT (OLD.boid <=> NEW.boid AND OLD.reference_no <=> NEW.reference_no AND OLD.id <=> NEW.id) THEN
        CALL boid_remove_record(OLD.boid,OLD.id);
    END IF;
    CALL boid_put_record(NEW.boid,NEW.ucc,NEW.id,NEW.file_registry_id,NEW.reference_no,
        CASE NEW.reference_no WHEN 1 THEN NEW.dpd1 WHEN 2 THEN NEW.`log` WHEN 3 THEN NEW.nominee_registry WHEN 4 THEN NEW.ddpi_registry END,
        CASE NEW.reference_no WHEN 1 THEN NEW.dpd1_old_value WHEN 2 THEN NEW.log_old_value END,
        CASE NEW.reference_no WHEN 1 THEN NEW.dpd1_new_value WHEN 2 THEN NEW.log_new_value END,
        NEW.created_at,NEW.updated_at);
END$$
CREATE TRIGGER boid_detail_ad AFTER DELETE ON file_data_records
FOR EACH ROW
BEGIN
    CALL boid_remove_record(OLD.boid,OLD.id);
END$$


DELIMITER ;
SHOW COLUMNS FROM file_data;
SHOW COLUMNS FROM file_data_records;
