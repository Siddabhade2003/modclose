-- ModClose: validate legacy Upstox data against canonical storage before table retirement.
-- Run while ALL application instances and other database writers are stopped.
-- This script installs a temporary verification procedure and performs a dry run.
-- No source tables or records are deleted by the dry run.
USE `secmark-modclose`;
DROP PROCEDURE IF EXISTS modclose_retire_upstox;
DELIMITER $$
CREATE PROCEDURE modclose_retire_upstox(IN p_drop INT)
BEGIN
    DECLARE v_files BIGINT DEFAULT 0;
    DECLARE v_records BIGINT DEFAULT 0;
    IF p_drop IS NULL OR p_drop NOT IN (0,1) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Use 0 to check, 1 to retire after backup';
    END IF;
    IF (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
            AND table_name IN ('upstox_log_file','upstox_modification_log') AND table_type='BASE TABLE')<>2 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Expected both legacy Upstox tables; inspect schema before proceeding';
    END IF;
    IF (SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema=DATABASE()
            AND event_object_table='file_data_records' AND trigger_name IN
            ('file_data_registry_bi','file_data_registry_bu','boid_detail_ai','boid_detail_au','boid_detail_ad'))<>5
        OR (SELECT COUNT(*) FROM information_schema.routines WHERE routine_schema=DATABASE() AND
            ((routine_type='FUNCTION' AND routine_name IN ('upstox_extract_value','boid_log_value_json')) OR
             (routine_type='PROCEDURE' AND routine_name IN ('boid_put_record','boid_remove_record'))))<>4 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Required common triggers or routines missing';
    END IF;
    -- No external FK may point to either retired table. The existing child -> parent FK is allowed.
    IF EXISTS(SELECT 1 FROM information_schema.key_column_usage
            WHERE referenced_table_schema=DATABASE()
            AND referenced_table_name IN ('upstox_log_file','upstox_modification_log')
            AND NOT (table_schema=DATABASE() AND table_name='upstox_modification_log'
                     AND referenced_table_name='upstox_log_file')) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='External foreign key references an Upstox table';
    END IF;
    IF EXISTS(SELECT 1 FROM information_schema.triggers WHERE trigger_schema=DATABASE()
          AND event_object_table NOT IN ('upstox_log_file','upstox_modification_log')
          AND LOWER(action_statement) REGEXP 'upstox_log_file|upstox_modification_log')
       OR EXISTS(SELECT 1 FROM information_schema.routines WHERE routine_schema=DATABASE()
          AND routine_name<>'modclose_retire_upstox'
          AND LOWER(routine_definition) REGEXP 'upstox_log_file|upstox_modification_log')
       OR EXISTS(SELECT 1 FROM information_schema.views WHERE table_schema=DATABASE()
          AND LOWER(view_definition) REGEXP 'upstox_log_file|upstox_modification_log')
       OR EXISTS(SELECT 1 FROM information_schema.events WHERE event_schema=DATABASE()
          AND LOWER(event_definition) REGEXP 'upstox_log_file|upstox_modification_log') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Another database object references the legacy Upstox tables; review it';
    END IF;
    IF EXISTS(SELECT 1 FROM file_registry WHERE reference_no=2
            GROUP BY LOWER(file_name) HAVING COUNT(*)>1) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Duplicate or conflicting shared log filenames in registry';
    END IF;
    IF EXISTS(SELECT 1 FROM upstox_log_file u JOIN dpd1_log_file f
          ON LOWER(CONVERT(f.file_name USING utf8mb4)) COLLATE utf8mb4_0900_ai_ci=LOWER(u.file_name)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Fyers and Upstox filenames conflict';
    END IF;
    -- Verify existing one-to-one registry mappings and both directions of completeness.
    IF EXISTS(SELECT 1 FROM upstox_log_file u LEFT JOIN file_registry r
            ON r.source_table='upstox_log_file' AND r.source_id=CONVERT(u.id USING utf8mb4) COLLATE utf8mb4_bin
            WHERE r.id IS NULL OR r.reference_no<>2 OR NOT (BINARY r.file_name <=> BINARY u.file_name)
               OR NOT (r.total_records <=> u.record_count))
       OR EXISTS(SELECT 1 FROM file_registry r LEFT JOIN upstox_log_file u
            ON r.source_id=CONVERT(u.id USING utf8mb4) COLLATE utf8mb4_bin
            WHERE r.source_table='upstox_log_file' AND u.id IS NULL) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Registry identity or count differs from legacy Upstox metadata';
    END IF;
    IF EXISTS(SELECT 1 FROM upstox_log_file u LEFT JOIN file_status s
          ON s.reference_no=2 AND s.file_name=CONVERT(u.file_name USING utf8mb4) COLLATE utf8mb4_bin
          WHERE s.id IS NULL OR s.status NOT IN ('COMPLETED','IMPORTED')) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Upstox status missing or incomplete; finish/reconcile imports first';
    END IF;
    IF EXISTS(SELECT 1 FROM upstox_log_file u JOIN file_registry r
            ON r.source_table='upstox_log_file' AND r.source_id=CONVERT(u.id USING utf8mb4) COLLATE utf8mb4_bin
            WHERE u.record_count<>(SELECT COUNT(*) FROM upstox_modification_log m WHERE m.file_id=u.id)
               OR u.record_count<>(SELECT COUNT(*) FROM file_data_records d WHERE d.file_registry_id=r.id)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Source and common detail record counts differ';
    END IF;
    -- All request IDs, BOIDs, UCCs, JSON payloads and extracted values must already match.
    -- Equal per-file counts + one-to-one key match establishes no extra/missing detail records.
    IF EXISTS(SELECT 1 FROM upstox_modification_log m
            JOIN file_registry r ON r.source_table='upstox_log_file' AND r.source_id=CONVERT(m.file_id USING utf8mb4) COLLATE utf8mb4_bin
            LEFT JOIN file_data_records d ON d.file_registry_id=r.id AND d.source_record_key=m.request_id
            WHERE d.id IS NULL OR d.reference_no<>2
               OR NOT (BINARY d.boid <=> BINARY m.boid) OR NOT (BINARY d.ucc <=> BINARY m.ucc)
               OR NOT (d.`log` <=> m.data)
               OR NOT (BINARY d.log_old_value <=> BINARY m.old_value)
               OR NOT (BINARY d.log_new_value <=> BINARY m.new_value)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Upstox request ID, BOID, UCC, JSON or old/new values differ';
    END IF;
    -- Check the actual consolidated JSON contribution under its record ID, including null values.
    IF EXISTS(SELECT 1 FROM file_data_records d JOIN file_registry r ON r.id=d.file_registry_id
            LEFT JOIN file_data f ON f.boid=d.boid
            WHERE r.source_table='upstox_log_file' AND (
                f.boid IS NULL
                OR NOT (JSON_EXTRACT(f.`log`,CONCAT('$.',JSON_QUOTE(CAST(d.id AS CHAR)))) <=> JSON_OBJECT('value',d.`log`))
                OR NOT (JSON_EXTRACT(f.log_old_value,CONCAT('$.',JSON_QUOTE(CAST(d.id AS CHAR)))) <=> JSON_OBJECT('value',CAST(boid_log_value_json(d.log_old_value) AS JSON)))
                OR NOT (JSON_EXTRACT(f.log_new_value,CONCAT('$.',JSON_QUOTE(CAST(d.id AS CHAR)))) <=> JSON_OBJECT('value',CAST(boid_log_value_json(d.log_new_value) AS JSON)))
                OR NOT (JSON_UNQUOTE(JSON_EXTRACT(f.ucc_by_record,CONCAT('$.',JSON_QUOTE(CAST(d.id AS CHAR))))) <=> d.ucc)
            )) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='A consolidated BOID contribution differs; repair before retiring tables';
    END IF;
    -- modtype is derived from filename in the supplied schema. Do not lose a custom override.
    IF EXISTS(SELECT 1 FROM upstox_modification_log m JOIN upstox_log_file u ON u.id=m.file_id
          WHERE m.modtype IS NOT NULL AND NOT (BINARY m.modtype <=> BINARY (CASE
            WHEN LOWER(u.file_name) LIKE '%mobile%' THEN 'MOBILE'
            WHEN LOWER(u.file_name) LIKE '%email%' THEN 'EMAIL'
            WHEN LOWER(u.file_name) LIKE '%bank%' THEN 'BANK'
            WHEN LOWER(u.file_name) LIKE '%address%' THEN 'ADDRESS'
            WHEN LOWER(u.file_name) LIKE '%nomin%' THEN 'NOMINATION'
            WHEN LOWER(u.file_name) LIKE '%income%' THEN 'INCOME'
            WHEN LOWER(u.file_name) LIKE '%occupation%' THEN 'OCCUPATION'
            ELSE 'UNKNOWN' END))) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Custom legacy modtype differs from filename-derived value';
    END IF;
    SELECT COUNT(*) INTO v_files FROM upstox_log_file;
    SELECT COUNT(*) INTO v_records FROM upstox_modification_log;
    SELECT u.file_name,r.id AS registry_id,u.record_count AS legacy_records,
           (SELECT COUNT(*) FROM file_data_records d WHERE d.file_registry_id=r.id) AS common_records
    FROM upstox_log_file u JOIN file_registry r ON r.source_table='upstox_log_file'
      AND r.source_id=CONVERT(u.id USING utf8mb4) COLLATE utf8mb4_bin ORDER BY u.file_name;
    IF p_drop=1 THEN
        -- MySQL 8 InnoDB atomic DDL; child listed before parent. Never disable FK checks.
        -- Triggers attached to these tables are automatically dropped. All common tables remain.
        DROP TABLE upstox_modification_log, upstox_log_file;
        SELECT 'RETIRED' AS result,v_files AS files_verified,v_records AS records_verified;
    ELSE
        SELECT 'PASS - no source tables dropped' AS result,v_files AS files_verified,v_records AS records_verified;
    END IF;
END$$
DELIMITER ;
CALL modclose_retire_upstox(0);
