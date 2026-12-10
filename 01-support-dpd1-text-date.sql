-- Based on the uploaded MySQL 8.0.46 schema for secmark-modclose.
-- Stop all writers; take and verify a full backup; test on a restored copy first.
-- MySQL trigger DDL is not transactional. If CREATE fails, run the rollback
-- script immediately and keep the application stopped until the trigger is restored.
USE `secmark-modclose`;

DROP TRIGGER IF EXISTS unified_dpd1_registry_ai;
DELIMITER $$
CREATE TRIGGER unified_dpd1_registry_ai
AFTER INSERT ON file_status
FOR EACH ROW
BEGIN
    DECLARE v_suffix VARCHAR(16);
    DECLARE v_year INT;
    DECLARE v_month INT;
    DECLARE v_day INT;
    DECLARE v_day_offset INT;
    DECLARE v_first DATE;
    DECLARE v_date DATE;

    IF NEW.reference_no = 1 THEN
        IF CHAR_LENGTH(NEW.file_name) > 64 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'DPD1 filename exceeds 64 characters';
        END IF;

        IF REGEXP_LIKE(NEW.file_name, '^[0-9]{2}DPD1[A-Za-z0-9]+[.][0-9]{8}$', 'c') THEN
            SET v_suffix = RIGHT(NEW.file_name, 8);
            SET v_day = CAST(LEFT(v_suffix, 2) AS UNSIGNED);
            SET v_month = CAST(SUBSTRING(v_suffix, 3, 2) AS UNSIGNED);
            SET v_year = CAST(RIGHT(v_suffix, 4) AS UNSIGNED);
        ELSEIF REGEXP_LIKE(NEW.file_name, '^[0-9]{2}DPD1[A-Za-z0-9]+ +[0-9]{1,2}[A-Za-z]{3}[0-9]{4}$', 'c') THEN
            SET v_suffix = SUBSTRING_INDEX(NEW.file_name, ' ', -1);
            SET v_day = CAST(LEFT(v_suffix, CHAR_LENGTH(v_suffix) - 7) AS UNSIGNED);
            SET v_month = FIELD(LOWER(SUBSTRING(v_suffix, CHAR_LENGTH(v_suffix) - 6, 3)),
                'jan','feb','mar','apr','may','jun','jul','aug','sep','oct','nov','dec');
            SET v_year = CAST(RIGHT(v_suffix, 4) AS UNSIGNED);
        ELSE
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Invalid DPD1 filename format';
        END IF;

        IF v_year NOT BETWEEN 1000 AND 9999 OR v_month NOT BETWEEN 1 AND 12
           OR v_day NOT BETWEEN 1 AND 31 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Invalid DPD1 filename date';
        END IF;
        -- Construct a valid first of month, then verify the day explicitly.
        SET v_first = STR_TO_DATE(CONCAT(v_year, LPAD(v_month, 2, '0'), '01'), '%Y%m%d');
        IF v_day > DAY(LAST_DAY(v_first)) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Invalid DPD1 calendar date';
        END IF;
        SET v_day_offset = v_day - 1;
        SET v_date = DATE_ADD(v_first, INTERVAL v_day_offset DAY);

        INSERT INTO file_registry (file_name,file_type,file_date,source_table,source_id,created_at)
        VALUES (NEW.file_name,'DPD1',v_date,'dpd1_file',NEW.file_name,NEW.created_at)
        ON DUPLICATE KEY UPDATE id=file_registry.id;
    END IF;
END$$
DELIMITER ;

SHOW CREATE TRIGGER unified_dpd1_registry_ai;
