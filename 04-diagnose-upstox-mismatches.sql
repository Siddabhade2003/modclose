-- Read-only diagnostics for the preflight while legacy tables still exist.
USE `secmark-modclose`;
SELECT u.file_name,u.record_count AS legacy_count,r.id AS registry_id,r.total_records AS registry_count,
    (SELECT COUNT(*) FROM upstox_modification_log m WHERE m.file_id=u.id) AS actual_source_count,
    (SELECT COUNT(*) FROM file_data_records d WHERE d.file_registry_id=r.id) AS actual_detail_count,
    s.status,s.last_error
FROM upstox_log_file u LEFT JOIN file_registry r ON r.source_table='upstox_log_file'
  AND r.source_id=CONVERT(u.id USING utf8mb4) COLLATE utf8mb4_bin
LEFT JOIN file_status s ON s.reference_no=2 AND s.file_name=CONVERT(u.file_name USING utf8mb4) COLLATE utf8mb4_bin;
SELECT r.file_name,COUNT(*) AS mismatched_rows
FROM upstox_modification_log m JOIN file_registry r ON r.source_table='upstox_log_file'
  AND r.source_id=CONVERT(m.file_id USING utf8mb4) COLLATE utf8mb4_bin
LEFT JOIN file_data_records d ON d.file_registry_id=r.id AND d.source_record_key=m.request_id
WHERE d.id IS NULL OR d.reference_no<>2 OR NOT(BINARY d.boid <=> BINARY m.boid)
  OR NOT(BINARY d.ucc <=> BINARY m.ucc) OR NOT(d.`log` <=> m.data)
  OR NOT(BINARY d.log_old_value <=> BINARY m.old_value) OR NOT(BINARY d.log_new_value <=> BINARY m.new_value)
GROUP BY r.id,r.file_name;
SELECT r.file_name,COUNT(*) AS mismatched_consolidated_rows
FROM file_data_records d JOIN file_registry r ON r.id=d.file_registry_id
LEFT JOIN file_data f ON f.boid=d.boid
WHERE r.source_table='upstox_log_file' AND (f.boid IS NULL
  OR NOT(JSON_EXTRACT(f.`log`,CONCAT('$.',JSON_QUOTE(CAST(d.id AS CHAR)))) <=> JSON_OBJECT('value',d.`log`))
  OR NOT(JSON_EXTRACT(f.log_old_value,CONCAT('$.',JSON_QUOTE(CAST(d.id AS CHAR)))) <=> JSON_OBJECT('value',CAST(boid_log_value_json(d.log_old_value) AS JSON)))
  OR NOT(JSON_EXTRACT(f.log_new_value,CONCAT('$.',JSON_QUOTE(CAST(d.id AS CHAR)))) <=> JSON_OBJECT('value',CAST(boid_log_value_json(d.log_new_value) AS JSON)))
  OR NOT(JSON_UNQUOTE(JSON_EXTRACT(f.ucc_by_record,CONCAT('$.',JSON_QUOTE(CAST(d.id AS CHAR))))) <=> d.ucc))
GROUP BY r.id,r.file_name;
