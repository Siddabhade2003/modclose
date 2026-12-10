-- MySQL 8.0. Stop all writers and back up schema/data/triggers/routines/events first.
-- Dry run only. Run with an account able to inspect all database dependencies.
USE `secmark-modclose`;
DROP PROCEDURE IF EXISTS modclose_retire_registries;
DELIMITER $$
CREATE PROCEDURE modclose_retire_registries(IN p_drop INT)
BEGIN
    DECLARE v_files BIGINT DEFAULT 0;
    DECLARE v_records BIGINT DEFAULT 0;
    IF p_drop IS NULL OR p_drop NOT IN (0,1) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Use 0 to check or 1 to retire after backup';
    END IF;
    IF (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
        AND table_name IN ('nominee_registry_file','ddpi_registry_file','file_registry','file_status','file_data_records','file_data') AND engine='InnoDB')<>6 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Expected six InnoDB registry and common tables';
    END IF;
    IF (SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema=DATABASE() AND event_object_table='file_data_records'
        AND trigger_name IN ('file_data_registry_bi','file_data_registry_bu','boid_detail_ai','boid_detail_au','boid_detail_ad'))<>5
       OR (SELECT COUNT(*) FROM information_schema.routines WHERE routine_schema=DATABASE() AND routine_type='PROCEDURE'
          AND routine_name IN ('boid_put_record','boid_remove_record'))<>2 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Required common triggers or routines missing';
    END IF;
    IF EXISTS(SELECT 1 FROM information_schema.key_column_usage WHERE referenced_table_schema=DATABASE()
        AND referenced_table_name IN ('nominee_registry_file','ddpi_registry_file')) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Foreign key references legacy registry tables';
    END IF;
    -- Conservative check: even logical-label matches need manual review if found.
    IF EXISTS(SELECT 1 FROM information_schema.triggers WHERE trigger_schema=DATABASE()
          AND (event_object_table IN ('nominee_registry_file','ddpi_registry_file') OR LOWER(action_statement) REGEXP 'nominee_registry_file|ddpi_registry_file'))
       OR EXISTS(SELECT 1 FROM information_schema.routines WHERE routine_schema=DATABASE() AND routine_name<>'modclose_retire_registries'
          AND (routine_definition IS NULL OR LOWER(routine_definition) REGEXP 'nominee_registry_file|ddpi_registry_file'))
       OR EXISTS(SELECT 1 FROM information_schema.views WHERE table_schema=DATABASE() AND LOWER(view_definition) REGEXP 'nominee_registry_file|ddpi_registry_file')
       OR EXISTS(SELECT 1 FROM information_schema.events WHERE event_schema=DATABASE() AND LOWER(event_definition) REGEXP 'nominee_registry_file|ddpi_registry_file') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Database object references legacy tables or routine definition is inaccessible; inspect';
    END IF;
    IF EXISTS(SELECT 1 FROM file_registry WHERE reference_no IN (3,4) GROUP BY reference_no,LOWER(file_name) HAVING COUNT(*)>1)
       OR EXISTS(SELECT 1 FROM file_registry WHERE (reference_no=3 AND source_table<>'nominee_registry_file') OR (reference_no=4 AND source_table<>'ddpi_registry_file')) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Conflicting registry names or source labels';
    END IF;
    -- Check every old metadata row against its exact existing canonical identity and count.
    IF EXISTS(SELECT 1 FROM nominee_registry_file n LEFT JOIN file_registry r
        ON r.source_table='nominee_registry_file' AND r.source_id=CONVERT(n.id USING utf8mb4) COLLATE utf8mb4_bin
        WHERE r.id IS NULL OR r.reference_no<>3 OR NOT (BINARY r.file_name <=> BINARY n.file_name) OR NOT (r.total_records <=> n.record_count))
       OR EXISTS(SELECT 1 FROM ddpi_registry_file n LEFT JOIN file_registry r
        ON r.source_table='ddpi_registry_file' AND r.source_id=CONVERT(n.id USING utf8mb4) COLLATE utf8mb4_bin
        WHERE r.id IS NULL OR r.reference_no<>4 OR NOT (BINARY r.file_name <=> BINARY n.file_name) OR NOT (r.total_records <=> n.record_count)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Legacy metadata does not match canonical registry; reconcile before deletion';
    END IF;
    IF EXISTS(SELECT 1 FROM file_registry r LEFT JOIN nominee_registry_file n ON r.source_id=CONVERT(n.id USING utf8mb4) COLLATE utf8mb4_bin
        WHERE r.source_table='nominee_registry_file' AND n.id IS NULL)
       OR EXISTS(SELECT 1 FROM file_registry r LEFT JOIN ddpi_registry_file n ON r.source_id=CONVERT(n.id USING utf8mb4) COLLATE utf8mb4_bin
        WHERE r.source_table='ddpi_registry_file' AND n.id IS NULL) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Canonical registry has unmapped legacy metadata; inspect before retiring';
    END IF;
    IF EXISTS(SELECT 1 FROM file_registry r LEFT JOIN file_status s ON s.reference_no=r.reference_no
        AND s.file_name=CONVERT(r.file_name USING utf8mb4) COLLATE utf8mb4_bin
        WHERE r.reference_no IN (3,4) AND (s.id IS NULL OR s.status NOT IN ('IMPORTED','COMPLETED')
        OR NOT (s.total_records <=> r.total_records) OR NOT (s.processed_records <=> r.total_records))) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Registry status/count incomplete or missing; finish imports before deletion';
    END IF;
    IF EXISTS(SELECT 1 FROM file_registry r WHERE r.reference_no IN (3,4)
        AND NOT (r.total_records <=> (SELECT COUNT(*) FROM file_data_records d WHERE d.file_registry_id=r.id))) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Registry detail count differs from declared count';
    END IF;
    -- Check exact JSON contribution in consolidated storage, not just row counts.
    IF EXISTS(SELECT 1 FROM file_data_records d JOIN file_registry r ON r.id=d.file_registry_id
        LEFT JOIN file_data b ON b.boid=d.boid
        WHERE r.reference_no IN (3,4) AND (b.boid IS NULL OR d.reference_no<>r.reference_no
          OR (r.reference_no=3 AND (d.nominee_registry IS NULL OR NOT (JSON_EXTRACT(b.nominee_registry,CONCAT('$.',JSON_QUOTE(CAST(d.id AS CHAR)))) <=> JSON_OBJECT('value',d.nominee_registry))))
          OR (r.reference_no=4 AND (d.ddpi_registry IS NULL OR NOT (JSON_EXTRACT(b.ddpi_registry,CONCAT('$.',JSON_QUOTE(CAST(d.id AS CHAR)))) <=> JSON_OBJECT('value',d.ddpi_registry)))))) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Missing or different consolidated BOID JSON contribution';
    END IF;
    SELECT COUNT(*),COALESCE(SUM(total_records),0) INTO v_files,v_records FROM file_registry WHERE reference_no IN (3,4);
    IF p_drop=1 THEN
        DROP TABLE nominee_registry_file, ddpi_registry_file;
    END IF;
    SELECT IF(p_drop=1,'RETIRED','VERIFIED') AS result,v_files AS files_verified,v_records AS records_verified;
END$$
DELIMITER ;
CALL modclose_retire_registries(0);
