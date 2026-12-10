-- Optional one-time historical import. Run while the importer is stopped.
-- Existing monitor rows are not overwritten; never touches source data.
USE dpd1;

INSERT INTO file_status (file_name, reference_no, file_size, status,
    total_records, attempts, last_error, created_at, updated_at)
SELECT f.file_name, 1, f.file_size,
    CASE WHEN f.status IN ('RUNNING','FAILED') THEN 'RETRY' ELSE f.status END,
    CASE WHEN f.status='COMPLETED' THEN COALESCE(a.total_records,0) ELSE NULL END,
    f.attempts,
    CASE WHEN f.status='RUNNING' THEN 'INTERRUPTED'
         ELSE SUBSTRING_INDEX(f.last_error, ':', 1) END,
    COALESCE(f.created_at,CURRENT_TIMESTAMP), f.updated_at
FROM dpd1_file f
LEFT JOIN (SELECT file_name,COUNT(*) AS total_records FROM dpd1_account GROUP BY file_name) a
    ON a.file_name=f.file_name
ON DUPLICATE KEY UPDATE id=file_status.id;

INSERT INTO file_status (file_name, reference_no, file_size, status,
    total_records, attempts, last_error, created_at, updated_at)
SELECT f.file_name, 2, f.file_size,
    CASE WHEN f.status IN ('RUNNING','FAILED') THEN 'RETRY' ELSE f.status END,
    CASE WHEN f.status='COMPLETED' THEN f.rows_imported ELSE NULL END,
    f.attempts,
    CASE WHEN f.status='RUNNING' THEN 'INTERRUPTED'
         ELSE SUBSTRING_INDEX(f.last_error, ':', 1) END,
    COALESCE(f.created_at,CURRENT_TIMESTAMP), f.updated_at
FROM dpd1_log_file f
ON DUPLICATE KEY UPDATE id=file_status.id;

-- Historical registry entries prove database import, not physical archive success.
-- Use the latest registry entry for each category/original filename.
INSERT INTO file_status (file_name, reference_no, status, total_records,
    attempts, created_at, updated_at)
SELECT x.file_name, x.reference_no, 'IMPORTED', x.total_records,
    NULL, COALESCE(x.created_at,CURRENT_TIMESTAMP),
    COALESCE(x.updated_at,x.created_at,CURRENT_TIMESTAMP)
FROM (
    SELECT r.file_name,r.reference_no,r.total_records,r.created_at,r.updated_at,
        ROW_NUMBER() OVER (PARTITION BY r.reference_no, BINARY r.file_name
                           ORDER BY r.created_at DESC,r.id DESC) AS rn
    FROM file_registry r
    WHERE (r.reference_no=2 AND r.source_table='upstox_log_file')
       OR r.reference_no IN (3,4)
) x WHERE x.rn=1
ON DUPLICATE KEY UPDATE id=file_status.id;

SELECT reference_no,status,COUNT(*) AS total_files
FROM file_status GROUP BY reference_no,status ORDER BY reference_no,status;
