USE dpd1;
-- Change these values to the file being tested. Run BEFORE and AFTER replacement.
SET @ref=4;
SET @filename='DDPI_81801.xls';
SELECT id,file_name,reference_no,ingest_order,status,total_records,processed_records,checkpoint_offset,next_batch,attempts,retry_count,content_sha256,created_at,updated_at,last_error
FROM file_status WHERE reference_no=@ref AND file_name=@filename;
SELECT r.id AS registry_id,r.file_name,r.total_records,COUNT(d.id) AS saved_records,COUNT(DISTINCT d.boid) AS unique_boids
FROM file_registry r LEFT JOIN file_data_records d ON d.file_registry_id=r.id
WHERE r.reference_no=@ref AND r.file_name=@filename GROUP BY r.id,r.file_name,r.total_records;
SELECT d.boid,d.source_record_key,d.dpd1,d.`log`,d.nominee_registry,d.ddpi_registry
FROM file_data_records d JOIN file_registry r ON r.id=d.file_registry_id
WHERE r.reference_no=@ref AND r.file_name=@filename ORDER BY d.source_record_key LIMIT 50;
SELECT boid,COUNT(*) AS duplicate_count FROM file_data GROUP BY boid HAVING COUNT(*)>1;
SELECT reference_no,file_name,COUNT(*) AS duplicate_count FROM file_status GROUP BY reference_no,file_name HAVING COUNT(*)>1;
