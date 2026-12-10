USE dpd1;
SELECT file_name, reference_no, ingest_order, status, file_size,
       CASE WHEN reference_no=1 THEN 'BYTES' ELSE 'RECORDS' END AS checkpoint_unit,
       checkpoint_offset, next_batch, processed_records, total_records,
       attempts, retry_count, last_error, updated_at
FROM file_status ORDER BY ingest_order;

-- Should return zero rows once migration is complete.
SELECT ingest_order, COUNT(*) AS duplicates
FROM file_status GROUP BY ingest_order
HAVING ingest_order IS NULL OR COUNT(*)>1;

-- Should return zero rows for new checkpoint-enabled imports.
SELECT file_name,reference_no,status,checkpoint_offset,processed_records,total_records
FROM file_status WHERE reference_no IN (2,3,4) AND content_sha256 IS NOT NULL
AND (processed_records IS NULL OR checkpoint_offset<>processed_records
     OR processed_records>total_records
     OR (status IN ('COMPLETED','IMPORTED') AND processed_records<>total_records));

-- Check incomplete files (including data committed but archive not confirmed).
SELECT file_name,reference_no,status,checkpoint_offset,next_batch,last_error
FROM file_status WHERE status NOT IN ('COMPLETED') ORDER BY ingest_order;
