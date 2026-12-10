USE `secmark-modclose`;
-- Must return zero rows after retirement.
SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE()
  AND table_name IN ('upstox_log_file','upstox_modification_log');
-- source_table is a legacy logical source label, not a foreign key or physical table dependency.
SELECT r.id AS registry_id,r.file_name,r.total_records AS registry_records,
       (SELECT COUNT(*) FROM file_data_records d WHERE d.file_registry_id=r.id) AS saved_records,
       s.status,s.total_records,s.processed_records,s.checkpoint_offset,s.next_batch,s.attempts,s.last_error
FROM file_registry r LEFT JOIN file_status s ON s.reference_no=2
  AND s.file_name=CONVERT(r.file_name USING utf8mb4) COLLATE utf8mb4_bin
WHERE r.source_table='upstox_log_file' ORDER BY r.id;
SELECT COUNT(*) AS upstox_records,COUNT(DISTINCT d.boid) AS unique_boids
FROM file_data_records d JOIN file_registry r ON r.id=d.file_registry_id
WHERE r.source_table='upstox_log_file';
-- Derive the removed source-table fields from existing payload and filename, without changing JSON.
SELECT r.file_name,d.boid,d.ucc,d.source_record_key AS request_id,
       CASE WHEN LOWER(r.file_name) LIKE '%mobile%' THEN 'MOBILE'
            WHEN LOWER(r.file_name) LIKE '%email%' THEN 'EMAIL'
            WHEN LOWER(r.file_name) LIKE '%bank%' THEN 'BANK'
            WHEN LOWER(r.file_name) LIKE '%address%' THEN 'ADDRESS'
            WHEN LOWER(r.file_name) LIKE '%nomin%' THEN 'NOMINATION'
            WHEN LOWER(r.file_name) LIKE '%income%' THEN 'INCOME'
            WHEN LOWER(r.file_name) LIKE '%occupation%' THEN 'OCCUPATION'
            ELSE 'UNKNOWN' END AS modtype,
       TIMESTAMPADD(SECOND,CAST(JSON_UNQUOTE(JSON_EXTRACT(d.`log`,'$.receivedDate')) AS UNSIGNED) DIV 1000,
           CAST('1970-01-01 05:30:00' AS DATETIME)) AS received_date_ist,
       d.`log`,d.log_old_value,d.log_new_value,d.created_at,d.updated_at
FROM file_data_records d JOIN file_registry r ON r.id=d.file_registry_id
WHERE r.source_table='upstox_log_file' ORDER BY d.id LIMIT 20;
