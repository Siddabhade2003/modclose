USE `secmark-modclose`;
-- Read-only checks for the two example filenames; adjust names for actual imports.
SELECT s.id,s.file_name,s.status,s.total_records,s.processed_records,s.last_error,
       r.id AS registry_id,r.file_date,
       (SELECT COUNT(*) FROM dpd1_account a WHERE a.file_name=s.dpd1_file_name) AS account_records
FROM file_status s
LEFT JOIN file_registry r ON r.source_table='dpd1_file' AND r.source_id=s.file_name
WHERE s.reference_no=1 AND s.file_name IN ('08DPD1UX.01092026','08DPD1UX 1Sep2026');

SELECT file_name,file_date,COUNT(*) AS account_records
FROM dpd1_account
WHERE file_name IN ('08DPD1UX.01092026','08DPD1UX 1Sep2026')
GROUP BY file_name,file_date;

-- Existing shared BOID contributions remain separate per filename.
SELECT r.file_name,r.file_date,COUNT(d.id) AS detail_records
FROM file_registry r LEFT JOIN file_data_records d ON d.file_registry_id=r.id
WHERE r.reference_no=1 AND r.file_name IN ('08DPD1UX.01092026','08DPD1UX 1Sep2026')
GROUP BY r.id,r.file_name,r.file_date;
