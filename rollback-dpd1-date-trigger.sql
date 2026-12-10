-- Restores the original trigger from the uploaded schema.
-- Stop writers first. Revert the Java patch too before using the original importer.
USE `secmark-modclose`;
DROP TRIGGER IF EXISTS unified_dpd1_registry_ai;
DELIMITER $$
CREATE TRIGGER unified_dpd1_registry_ai AFTER INSERT ON file_status FOR EACH ROW
BEGIN
    IF NEW.reference_no=1 THEN
        INSERT INTO file_registry (file_name,file_type,file_date,source_table,source_id,created_at)
        VALUES (NEW.file_name,'DPD1',STR_TO_DATE(RIGHT(NEW.file_name,8),'%d%m%Y'),'dpd1_file',NEW.file_name,NEW.created_at)
        ON DUPLICATE KEY UPDATE id=file_registry.id;
    END IF;
END$$
DELIMITER ;
SHOW CREATE TRIGGER unified_dpd1_registry_ai;
