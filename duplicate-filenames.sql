-- Read-only diagnostics. Do not delete or merge duplicate historical metadata automatically.
USE dpd1;
SELECT 'upstox_log_file' AS source_table,file_name,COUNT(*) AS versions FROM upstox_log_file GROUP BY file_name HAVING COUNT(*)>1
UNION ALL SELECT 'nominee_registry_file',file_name,COUNT(*) FROM nominee_registry_file GROUP BY file_name HAVING COUNT(*)>1
UNION ALL SELECT 'ddpi_registry_file',file_name,COUNT(*) FROM ddpi_registry_file GROUP BY file_name HAVING COUNT(*)>1;
SELECT source_table,file_name,COUNT(*) AS versions FROM file_registry GROUP BY source_table,file_name HAVING COUNT(*)>1;
SELECT reference_no,LOWER(file_name) AS filename,COUNT(*) AS versions FROM file_status GROUP BY reference_no,LOWER(file_name) HAVING COUNT(*)>1;
SELECT f.file_name, f.record_count, COUNT(m.request_id) AS owned_records
FROM upstox_log_file f LEFT JOIN upstox_modification_log m ON m.file_id=f.id
GROUP BY f.id,f.file_name,f.record_count HAVING COUNT(m.request_id)<>f.record_count;
