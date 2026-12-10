-- Run before retirement if dry-run verification fails. Read-only.
USE `secmark-modclose`;
SELECT TRIGGER_NAME,EVENT_OBJECT_TABLE,ACTION_STATEMENT FROM information_schema.triggers WHERE trigger_schema=DATABASE() AND (event_object_table IN ('nominee_registry_file','ddpi_registry_file') OR LOWER(action_statement) REGEXP 'nominee_registry_file|ddpi_registry_file');
SELECT routine_name,routine_type,routine_definition FROM information_schema.routines WHERE routine_schema=DATABASE() AND routine_name<>'modclose_retire_registries' AND (routine_definition IS NULL OR LOWER(routine_definition) REGEXP 'nominee_registry_file|ddpi_registry_file');
SELECT table_schema,table_name,constraint_name,referenced_table_name FROM information_schema.key_column_usage WHERE referenced_table_schema=DATABASE() AND referenced_table_name IN ('nominee_registry_file','ddpi_registry_file');
SELECT table_name,view_definition FROM information_schema.views WHERE table_schema=DATABASE() AND LOWER(view_definition) REGEXP 'nominee_registry_file|ddpi_registry_file';
SELECT event_name,event_definition FROM information_schema.events WHERE event_schema=DATABASE() AND LOWER(event_definition) REGEXP 'nominee_registry_file|ddpi_registry_file';
SELECT m.source_tag,m.file_name,m.record_count,r.id AS registry_id,r.file_name AS registry_filename,r.reference_no,r.total_records,s.status,s.processed_records,(SELECT COUNT(*) FROM file_data_records d WHERE d.file_registry_id=r.id) AS saved_records
FROM (SELECT 'nominee_registry_file' AS source_tag,id,file_name,record_count FROM nominee_registry_file UNION ALL SELECT 'ddpi_registry_file',id,file_name,record_count FROM ddpi_registry_file) m
LEFT JOIN file_registry r ON r.source_table=m.source_tag AND r.source_id=CONVERT(m.id USING utf8mb4) COLLATE utf8mb4_bin
LEFT JOIN file_status s ON s.reference_no=r.reference_no AND s.file_name=CONVERT(r.file_name USING utf8mb4) COLLATE utf8mb4_bin ORDER BY m.source_tag,m.file_name;
